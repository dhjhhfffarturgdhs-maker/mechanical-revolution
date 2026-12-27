package dev.mechanicalrevolution.blockentity.rail;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.rail.StationBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.Named;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.entity.TrainEntity;
import dev.mechanicalrevolution.item.ParcelItem;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Waiting time and cargo of a station. */
public class StationBlockEntity extends SyncedBlockEntity implements ServerTicking, Adjustable, Named, Inspectable, SimpleEntityBlock.FillLevel {
	private static final int INTERVAL = 4;
	private static final int ITEMS_PER_MOVE = 16;
	/** After this time without news the train has left. */
	private static final int MEMORY = 5;
	private static final Direction[] NEIGHBOURS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN};

	private int seconds = 10;
	private String name;
	private long lastTrain = Long.MIN_VALUE;
	private @Nullable UUID lastTrainId;

	public StationBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TRAIN_STATION, pos, state);
		name = pos.getX() + " " + pos.getZ();
	}

	/** Name on timetables. A new station is called after its place. */
	@Override
	public String givenName() {
		return name;
	}

	@Override
	public void setGivenName(String wanted) {
		String clean = Timetable.cleanName(wanted);

		if (!clean.isEmpty() && !clean.equals(name)) {
			name = clean;
			sync();
		}
	}

	/** Whether a train would find this station empty. */
	public boolean isFreeFor(TrainEntity train) {
		return level == null || level.getGameTime() - lastTrain >= MEMORY || lastTrain == Long.MIN_VALUE || train.getUUID().equals(lastTrainId);
	}

	public int waitTicks() {
		return 20 * seconds;
	}

	/** A signal keeps trains at the station. */
	public boolean isHolding() {
		return level != null && level.hasNeighborSignal(worldPosition);
	}

	/** Called in every tick in which a train stands above the station. */
	public void serve(ServerLevel level, TrainEntity train) {
		lastTrain = level.getGameTime();
		lastTrainId = train.getUUID();
		StationBlock.Mode mode = getBlockState().getValue(StationBlock.MODE);

		if (mode == StationBlock.Mode.STOP || (level.getGameTime() + worldPosition.asLong()) % INTERVAL != 0) {
			return;
		}

		// Parcels for other places stay on the train.
		Predicate<ItemVariant> wanted = mode == StationBlock.Mode.LOAD ? item -> true : item -> ParcelItem.mayLeaveAt(name, item);

		for (Direction side : NEIGHBOURS) {
			Storage<ItemVariant> store = ItemStorage.SIDED.find(level, worldPosition.relative(side), side.getOpposite());

			if (store == null) {
				continue;
			}

			long left = ITEMS_PER_MOVE;

			for (Storage<ItemVariant> cargo : train.cargo()) {
				left -= mode == StationBlock.Mode.LOAD ? StorageUtil.move(store, cargo, wanted, left, null)
						: StorageUtil.move(cargo, store, wanted, left, null);

				if (left <= 0) {
					break;
				}
			}
		}
	}

	@Override
	public void serverTick(ServerLevel level) {
		boolean present = level.getGameTime() - lastTrain < MEMORY && lastTrain != Long.MIN_VALUE;

		if (present != getBlockState().getValue(StationBlock.LIT)) {
			level.setBlock(worldPosition, getBlockState().setValue(StationBlock.LIT, present), Block.UPDATE_ALL);
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	/** Comparators notice a train. */
	@Override
	public double fillLevel() {
		return getBlockState().getValue(StationBlock.LIT) ? 1 : 0;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("station_name", name);
		lines.accept("station_" + getBlockState().getValue(StationBlock.MODE).getSerializedName(), "");
		lines.accept("seconds", Integer.toString(seconds));
		lines.accept(getBlockState().getValue(StationBlock.LIT) ? "train_here" : "train_away", "");
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return 300;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return seconds;
	}

	@Override
	public void setValue(int value) {
		seconds = value;
		sync();
	}

	@Override
	public String valueName() {
		return "stop_time";
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Seconds", seconds);
		output.putString("Name", name);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		seconds = input.getIntOr("Seconds", 10);
		name = input.getStringOr("Name", name);
	}
}

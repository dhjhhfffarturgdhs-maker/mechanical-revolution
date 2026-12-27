package dev.mechanicalrevolution.blockentity.redstone;

import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;

import dev.mechanicalrevolution.block.redstone.ContentSensorBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.blockentity.power.EnergyStore;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Measures how full the block behind it is: with items, liquids or electricity. */
public class ContentSensorBlockEntity extends SyncedBlockEntity implements ServerTicking, Adjustable, Inspectable {
	private static final int INTERVAL = 4;
	/** There is nothing behind the sensor that could be full or empty. */
	private static final double NOTHING = -1;

	private int threshold = 50;
	private double share = NOTHING;

	public ContentSensorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CONTENT_SENSOR, pos, state);
	}

	@Override
	public void serverTick(ServerLevel level) {
		if ((level.getGameTime() + worldPosition.asLong()) % INTERVAL != 0) {
			return;
		}

		BlockState state = getBlockState();
		Direction front = state.getValue(ContentSensorBlock.FACING);
		double measured = measure(level, worldPosition.relative(front.getOpposite()), front);
		int before = comparatorSignal();
		boolean shownChange = percent(measured) != percent(share);
		share = measured;

		if (comparatorSignal() != before) {
			level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
		}

		boolean lit = measured >= 0 && (100 * measured >= threshold - 1.0e-6) != state.getValue(ContentSensorBlock.INVERTED);

		if (lit != state.getValue(ContentSensorBlock.LIT)) {
			ContentSensorBlock.update(level, worldPosition, state.setValue(ContentSensorBlock.LIT, lit));
		}

		if (shownChange) {
			sync();
		}
	}

	/** Share of the space that is taken, from 0 to 1, or a negative number for blocks without any space. */
	private static double measure(ServerLevel level, BlockPos pos, Direction side) {
		if (level.getBlockEntity(pos) instanceof EnergyStore store) {
			return store.energy() / store.capacity();
		}

		double items = filled(ItemStorage.SIDED.find(level, pos, side));
		return items >= 0 ? items : filled(FluidStorage.SIDED.find(level, pos, side));
	}

	/** The average over all slots, just as comparators count it. */
	private static <T> double filled(@Nullable Storage<T> storage) {
		if (storage == null) {
			return NOTHING;
		}

		double sum = 0;
		int slots = 0;

		for (StorageView<T> view : storage) {
			slots++;
			sum += view.isResourceBlank() || view.getCapacity() <= 0 ? 0 : Math.min(1.0, (double) view.getAmount() / view.getCapacity());
		}

		return slots == 0 ? NOTHING : sum / slots;
	}

	private static int percent(double share) {
		return share < 0 ? -1 : (int) Math.round(100 * share);
	}

	/** 0 for an empty block, 15 for a full one and at least 1 as soon as there is anything in it. */
	public int comparatorSignal() {
		return share <= 0 ? 0 : 1 + (int) Math.floor(14 * share + 1.0e-6);
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return 100;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return threshold;
	}

	@Override
	public void setValue(int value) {
		threshold = value;
		sync();
	}

	@Override
	public String valueName() {
		return "threshold";
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		if (share < 0) {
			lines.accept("content_nothing", "");
		} else {
			lines.accept("content_share", Integer.toString(percent(share)));
		}

		lines.accept(getBlockState().getValue(ContentSensorBlock.INVERTED) ? "content_less" : "content_more", Integer.toString(threshold));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Threshold", threshold);
		output.putDouble("Share", share);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		threshold = input.getIntOr("Threshold", 50);
		share = input.getDoubleOr("Share", NOTHING);
	}
}

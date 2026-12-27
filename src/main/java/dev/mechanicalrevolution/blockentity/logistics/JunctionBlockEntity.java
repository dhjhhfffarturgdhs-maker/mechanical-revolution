package dev.mechanicalrevolution.blockentity.logistics;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.logistics.JunctionBlock;
import dev.mechanicalrevolution.logistics.CargoLine;
import dev.mechanicalrevolution.logistics.CargoLine.Cargo;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Splits, merges or sorts the items that run through it. */
public class JunctionBlockEntity extends ConveyorBlockEntity implements Filtered {
	private static final int PATIENCE = 20;

	private final ItemFilter filter = new ItemFilter(this::setChanged);
	private final Map<Direction, Long> waiting = new EnumMap<>(Direction.class);
	private int next;
	private @Nullable Direction last;

	public JunctionBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.JUNCTION, pos, state);
	}

	@Override
	public ItemFilter filter() {
		return filter;
	}

	private JunctionBlock.Kind kind() {
		return ((JunctionBlock) getBlockState().getBlock()).kind();
	}

	@Override
	protected boolean pass(Level level, Cargo<ItemStack> cargo, double overshoot) {
		if (level.isClientSide()) {
			return false; // Only the server knows whose turn it is.
		}

		Direction front = travel();
		List<Direction> sides = List.of(front.getCounterClockWise(), front.getClockWise());
		boolean passed = switch (kind()) {
			case MERGER -> pass(level, cargo, 0, front);
			case SPLITTER -> passInTurn(level, cargo, List.of(front, sides.get(0), sides.get(1)));
			case SORTER -> filter.test(cargo.load()) ? pass(level, cargo, 0, front) : passInTurn(level, cargo, sides);
		};

		if (passed) {
			markChanged();
		}

		return passed;
	}

	/** Nobody knows yet which way the next item takes. */
	@Override
	protected @Nullable CargoLine<ItemStack> lineAhead(Level level) {
		return null;
	}

	private boolean passInTurn(Level level, Cargo<ItemStack> cargo, List<Direction> outputs) {
		// Things only fall to the ground if there is no other way out.
		boolean isConnected = outputs.stream().anyMatch(direction -> leadsSomewhere(level, direction));

		for (int attempt = 0; attempt < outputs.size(); attempt++) {
			int index = (next + attempt) % outputs.size();

			if (isConnected && !leadsSomewhere(level, outputs.get(index))) {
				continue;
			}

			if (pass(level, cargo, 0, outputs.get(index))) {
				next = (index + 1) % outputs.size();

				if (belt(level, worldPosition.relative(outputs.get(index))) instanceof ConveyorBlockEntity receiver) {
					receiver.markChanged();
				}

				return true;
			}
		}

		return false;
	}

	/** A merger takes items from its three sides in turn as long as several of them have something to offer. */
	@Override
	public boolean receive(ItemStack stack, Direction direction, double overshoot, double side, boolean news) {
		if (kind() == JunctionBlock.Kind.MERGER && level != null && !level.isClientSide()) {
			long now = level.getGameTime();
			boolean othersWait = waiting.entrySet().stream()
					.anyMatch(entry -> entry.getKey() != direction && now - entry.getValue() < PATIENCE);

			if (direction == last && othersWait || !super.receive(stack, direction, overshoot, side, news)) {
				waiting.put(direction, now);
				return false;
			}

			waiting.remove(direction);
			last = direction;
			return true;
		}

		return super.receive(stack, direction, overshoot, side, news);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		filter.save(output);
		output.putInt("Next", next);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		filter.load(input);
		next = input.getIntOr("Next", 0);
	}
}

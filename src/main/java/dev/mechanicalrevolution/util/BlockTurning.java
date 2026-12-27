package dev.mechanicalrevolution.util;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Turns block states, whatever property they use for their direction. */
public final class BlockTurning {
	private BlockTurning() {
	}

	/**
	 * Turns a block by a quarter around an axis, like a screw driven into the clicked face.
	 *
	 * @return the turned state, or the same one when the block cannot be turned that way
	 */
	public static BlockState turn(BlockState state, Direction.Axis around) {
		if (state.hasProperty(BlockStateProperties.AXIS)) {
			Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
			return state.setValue(BlockStateProperties.AXIS, axis == around ? next(axis) : third(axis, around));
		}

		if (state.hasProperty(BlockStateProperties.FACING)) {
			Direction facing = state.getValue(BlockStateProperties.FACING);

			if (facing.getAxis() == around) {
				// Turning around its own axis would change nothing visible, so tip it over instead.
				return state.setValue(BlockStateProperties.FACING, facing.getClockWise(next(around)));
			}

			return state.setValue(BlockStateProperties.FACING, facing.getClockWise(around));
		}

		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
			return state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing.getClockWise());
		}

		return state;
	}

	private static Direction.Axis next(Direction.Axis axis) {
		return switch (axis) {
			case X -> Direction.Axis.Y;
			case Y -> Direction.Axis.Z;
			case Z -> Direction.Axis.X;
		};
	}

	/** The axis that is neither of the two given ones. */
	private static Direction.Axis third(Direction.Axis first, Direction.Axis second) {
		return next(first) == second ? next(second) : next(first);
	}
}

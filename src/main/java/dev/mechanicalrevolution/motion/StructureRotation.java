package dev.mechanicalrevolution.motion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Quarter turns of positions, directions and blocks around any axis. Positive turns follow the right-hand rule. */
public final class StructureRotation {
	private StructureRotation() {
	}

	public static BlockPos turn(BlockPos pos, Direction.Axis axis, int quarters) {
		BlockPos result = pos;

		for (int turn = 0; turn < Math.floorMod(quarters, 4); turn++) {
			result = switch (axis) {
				case X -> new BlockPos(result.getX(), -result.getZ(), result.getY());
				case Y -> new BlockPos(result.getZ(), result.getY(), -result.getX());
				case Z -> new BlockPos(-result.getY(), result.getX(), result.getZ());
			};
		}

		return result;
	}

	public static Direction turn(Direction direction, Direction.Axis axis, int quarters) {
		BlockPos turned = turn(BlockPos.ZERO.relative(direction), axis, quarters);
		return Direction.getNearest(turned.getX(), turned.getY(), turned.getZ(), direction);
	}

	/** Turns a block as far as its properties allow. A furnace, for example, cannot look up. */
	public static BlockState turn(BlockState state, Direction.Axis axis, int quarters) {
		int turns = Math.floorMod(quarters, 4);

		if (turns == 0) {
			return state;
		}

		if (axis == Direction.Axis.Y) {
			// The game counts clockwise seen from above, which is against the right-hand rule.
			return state.rotate(turns == 1 ? Rotation.COUNTERCLOCKWISE_90 : turns == 2 ? Rotation.CLOCKWISE_180
					: Rotation.CLOCKWISE_90);
		}

		if (state.hasProperty(BlockStateProperties.FACING)) {
			return state.setValue(BlockStateProperties.FACING, turn(state.getValue(BlockStateProperties.FACING), axis, turns));
		}

		if (state.hasProperty(BlockStateProperties.AXIS)) {
			Direction along = Direction.fromAxisAndDirection(state.getValue(BlockStateProperties.AXIS),
					Direction.AxisDirection.POSITIVE);
			return state.setValue(BlockStateProperties.AXIS, turn(along, axis, turns).getAxis());
		}

		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			Direction turned = turn(state.getValue(BlockStateProperties.HORIZONTAL_FACING), axis, turns);
			return turned.getAxis().isHorizontal() ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, turned) : state;
		}

		return state;
	}
}

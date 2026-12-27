package dev.mechanicalrevolution.block.electric;

import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.camera.MonitorWall;

/** Shows the pictures of all cameras that are connected to the same accumulators. Several of them form one large screen. */
public class MonitorBlock extends SimpleEntityBlock {
	/** Side from which it can be seen. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.NORTH, box(0, 0, 8, 16, 16, 16), Direction.SOUTH, box(0, 0, 0, 16, 16, 8),
			Direction.WEST, box(8, 0, 0, 16, 16, 16), Direction.EAST, box(0, 0, 0, 8, 16, 16));

	public MonitorBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(Electronics.RUNNING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, Electronics.RUNNING);
	}

	/** Continues the wall of a monitor that was clicked, hangs on a wall or looks at the player. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction side = context.getClickedFace();
		BlockState clicked = context.getLevel().getBlockState(context.getClickedPos().relative(side.getOpposite()));
		Direction front = clicked.is(this) && side.getAxis() != clicked.getValue(FACING).getAxis() ? clicked.getValue(FACING)
				: side.getAxis().isHorizontal() ? side : context.getHorizontalDirection().getOpposite();
		return defaultBlockState().setValue(FACING, front);
	}

	/** To the right for somebody who looks at the screen. */
	public static Direction right(BlockState state) {
		return state.getValue(FACING).getCounterClockWise();
	}

	/** The wall to which a monitor belongs. */
	public static MonitorWall wall(BlockGetter level, BlockPos pos, BlockState state) {
		Direction right = right(state);
		return MonitorWall.of((column, row) -> {
			BlockState other = level.getBlockState(pos.relative(right, column).above(row));
			return other.getBlock() instanceof MonitorBlock && other.getValue(FACING) == state.getValue(FACING);
		});
	}

	/** The monitor in the lower left corner of a wall, which decides what is shown. */
	public static BlockPos first(BlockGetter level, BlockPos pos, BlockState state) {
		MonitorWall wall = wall(level, pos, state);
		return pos.relative(right(state), -wall.left()).below(wall.below());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}
}

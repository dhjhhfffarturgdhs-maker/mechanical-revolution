package dev.mechanicalrevolution.block.redstone;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A flat box on the floor that takes a signal from behind and gives one to the front, like a repeater. */
public abstract class DirectedDeviceBlock extends Block {
	/** Side on which the signal comes out. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	/** Whether a signal comes in. */
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	/** Whether a signal goes out. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	static final VoxelShape SHAPE = box(0, 0, 0, 16, 5, 16);

	protected DirectedDeviceBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWERED, LIT);
	}

	/** The player stands behind the device and looks where the signal goes. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	/** Whether a signal arrives from behind. */
	protected static boolean isPowered(BlockState state, Level level, BlockPos pos) {
		Direction back = state.getValue(FACING).getOpposite();
		return level.getSignal(pos.relative(back), back) > 0;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, @Nullable Orientation orientation,
			boolean movedByPiston) {
		boolean powered = isPowered(state, level, pos);

		if (!level.isClientSide() && powered != state.getValue(POWERED)) {
			inputChanged(state.setValue(POWERED, powered), level, pos, powered);
		}
	}

	/** Called on the server when the signal from behind comes or goes. Has to store the new state. */
	protected abstract void inputChanged(BlockState state, Level level, BlockPos pos, boolean powered);

	/** Stores a state and tells the block in front about it. */
	public static void update(Level level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
		level.updateNeighborsAt(pos.relative(state.getValue(FACING)), state.getBlock(), null);
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	/** The side is counted from the neighbour that asks. */
	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return state.getValue(LIT) && side == state.getValue(FACING).getOpposite() ? 15 : 0;
	}

	@Override
	protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return getSignal(state, level, pos, side);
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

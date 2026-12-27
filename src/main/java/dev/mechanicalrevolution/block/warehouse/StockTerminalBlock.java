package dev.mechanicalrevolution.block.warehouse;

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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.electric.Electronics;

/** A desk with a screen where players order goods from a warehouse. */
public class StockTerminalBlock extends SimpleEntityBlock {
	/** Side where the player stands. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	/** Whether an order is open. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final VoxelShape DESK = Shapes.or(box(1, 0, 1, 15, 2, 15), box(3, 2, 3, 13, 6, 13), box(0, 6, 0, 16, 8, 16));
	private static final VoxelShape[] SHAPES = {Shapes.or(DESK, box(1, 8, 9, 15, 16, 15)), Shapes.or(DESK, box(1, 8, 1, 7, 16, 15)),
			Shapes.or(DESK, box(1, 8, 1, 15, 16, 7)), Shapes.or(DESK, box(9, 8, 1, 15, 16, 15))};

	public StockTerminalBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false)
				.setValue(Electronics.RUNNING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT, Electronics.RUNNING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[switch (state.getValue(FACING)) {
			case EAST -> 1;
			case SOUTH -> 2;
			case WEST -> 3;
			default -> 0;
		}];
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

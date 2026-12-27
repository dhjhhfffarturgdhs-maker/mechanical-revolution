package dev.mechanicalrevolution.block;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.electric.PowerNetwork;

/** A thin line with arms towards everything it connects to. Used for power cables and fluid pipes. */
public class PowerCableBlock extends Block {
	public static final Map<Direction, BooleanProperty> ARMS = new EnumMap<>(Map.of(
			Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN,
			Direction.NORTH, BlockStateProperties.NORTH, Direction.SOUTH, BlockStateProperties.SOUTH,
			Direction.WEST, BlockStateProperties.WEST, Direction.EAST, BlockStateProperties.EAST));

	public PowerCableBlock(Properties properties) {
		super(properties);
		BlockState state = stateDefinition.any();

		for (BooleanProperty arm : ARMS.values()) {
			state = state.setValue(arm, false);
		}

		registerDefaultState(state);
	}

	/** Whether an arm should reach towards a neighbour. */
	protected boolean connectsTo(BlockGetter level, BlockPos neighbour, Direction side) {
		return PowerNetwork.joins(level, neighbour, side);
	}

	/** Half the thickness of the line in sixteenths of a block. */
	protected double thickness() {
		return 2;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		ARMS.values().forEach(builder::add);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return withArms(defaultBlockState(), context.getLevel(), context.getClickedPos());
	}

	protected BlockState withArms(BlockState state, BlockGetter level, BlockPos pos) {
		BlockState result = state;

		for (Map.Entry<Direction, BooleanProperty> arm : ARMS.entrySet()) {
			result = result.setValue(arm.getValue(), connectsTo(level, pos.relative(arm.getKey()), arm.getKey()));
		}

		return result;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		return state.setValue(ARMS.get(direction), connectsTo(level, neighbourPos, direction));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		double low = 8 - thickness();
		double high = 8 + thickness();
		VoxelShape shape = box(low, low, low, high, high, high);

		for (Map.Entry<Direction, BooleanProperty> arm : ARMS.entrySet()) {
			if (state.getValue(arm.getValue())) {
				shape = Shapes.or(shape, switch (arm.getKey()) {
					case UP -> box(low, high, low, high, 16, high);
					case DOWN -> box(low, 0, low, high, low, high);
					case NORTH -> box(low, low, 0, high, high, low);
					case SOUTH -> box(low, low, high, high, high, 16);
					case WEST -> box(0, low, low, low, high, high);
					case EAST -> box(high, low, low, 16, high, high);
				});
			}
		}

		return shape;
	}
}

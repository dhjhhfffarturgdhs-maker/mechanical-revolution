package dev.mechanicalrevolution.block.logistics;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.logistics.ConveyorShape;

/**
 * A powered belt. Curves form by themselves where a line comes in from the side; the wrench turns a piece into a slope or a
 * lift.
 */
public class ConveyorBlock extends BeltBlock implements WrenchTarget {
	public static final EnumProperty<ConveyorShape> SHAPE = EnumProperty.create("shape", ConveyorShape.class);
	private static final VoxelShape FLAT = box(0, 0, 0, 16, 8, 16);
	private static final int STEPS = 4;

	public ConveyorBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(defaultBlockState().setValue(SHAPE, ConveyorShape.STRAIGHT));
	}

	@Override
	public ConveyorShape shape(BlockState state) {
		return state.getValue(SHAPE);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(SHAPE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return withCurve(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
			@Nullable Orientation orientation, boolean movedByPiston) {
		BlockState updated = withCurve(state, level, pos);

		if (!level.isClientSide() && updated != state) {
			level.setBlock(pos, updated, Block.UPDATE_ALL);
		}
	}

	/** A line that only comes in from one side makes a curve. */
	private static BlockState withCurve(BlockState state, BlockGetter level, BlockPos pos) {
		ConveyorShape shape = state.getValue(SHAPE);

		if (shape != ConveyorShape.STRAIGHT && !shape.isCurve()) {
			return state;
		}

		Direction travel = state.getValue(FACING);
		boolean behind = leadsHere(level, pos, travel);
		boolean left = leadsHere(level, pos, travel.getClockWise());
		boolean right = leadsHere(level, pos, travel.getCounterClockWise());
		ConveyorShape wanted = behind || left == right ? ConveyorShape.STRAIGHT : left ? ConveyorShape.LEFT : ConveyorShape.RIGHT;
		return state.setValue(SHAPE, wanted);
	}

	/** Whether a belt brings items to a place that move in a certain direction, either on the same level or from below. */
	private static boolean leadsHere(BlockGetter level, BlockPos pos, Direction travel) {
		BlockPos before = pos.relative(travel.getOpposite());
		return leads(level.getBlockState(before), travel, false) || leads(level.getBlockState(before.below()), travel, true);
	}

	private static boolean leads(BlockState state, Direction travel, boolean up) {
		return state.getBlock() instanceof ConveyorBlock belt && state.getValue(FACING) == travel
				&& (belt.shape(state) == ConveyorShape.RISING) == up;
	}

	/** A belt that climbs touches the next one only at an edge, and there the game tells nobody about changes. */
	private void tellTheTop(Level level, BlockPos pos, BlockState state) {
		if (state.is(this) && state.getValue(SHAPE) == ConveyorShape.RISING) {
			level.neighborChanged(pos.relative(state.getValue(FACING)).above(), this, null);
		}
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean movedByPiston) {
		super.onPlace(state, level, pos, before, movedByPiston);

		if (!level.isClientSide()) {
			tellTheTop(level, pos, before);
			tellTheTop(level, pos, state);
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		tellTheTop(level, pos, state);
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		ConveyorShape next = state.getValue(SHAPE).next();
		level.setBlock(pos, withCurve(state.setValue(SHAPE, next), level, pos), Block.UPDATE_ALL);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".conveyor."
				+ next.getSerializedName()), true);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(SHAPE)) {
			case STRAIGHT, LEFT, RIGHT -> FLAT;
			case LIFT, DROP -> Shapes.block();
			case RISING -> slope(state.getValue(FACING));
			case FALLING -> slope(state.getValue(FACING).getOpposite());
		};
	}

	/** A small staircase that is low enough to walk up without jumping. */
	private static VoxelShape slope(Direction up) {
		VoxelShape result = Shapes.empty();
		double depth = 16.0 / STEPS;

		for (int step = 0; step < STEPS; step++) {
			double from = step * depth;
			double top = 8 + (step + 1) * 16.0 / STEPS;
			double height = Math.min(16, top);
			result = Shapes.or(result, switch (up) {
				case SOUTH -> box(0, 0, from, 16, height, from + depth);
				case NORTH -> box(0, 0, 16 - from - depth, 16, height, 16 - from);
				case EAST -> box(from, 0, 0, from + depth, height, 16);
				default -> box(16 - from - depth, 0, 0, 16 - from, height, 16);
			});
		}

		return result;
	}
}

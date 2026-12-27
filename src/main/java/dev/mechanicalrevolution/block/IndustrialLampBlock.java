package dev.mechanicalrevolution.block;

import com.mojang.serialization.MapCodec;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.MechanicalRevolution;

/** A caged lamp for any surface. Shines while it gets a redstone signal, or while it does not when inverted. */
public class IndustrialLampBlock extends Block implements SimpleWaterloggedBlock, WrenchTarget {
	public static final MapCodec<IndustrialLampBlock> CODEC = simpleCodec(IndustrialLampBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final BooleanProperty INVERTED = BlockStateProperties.INVERTED;
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	public IndustrialLampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(LIT, false)
				.setValue(INVERTED, false).setValue(WATERLOGGED, false));
	}

	public static int lightLevel(BlockState state) {
		return state.getValue(LIT) ? 15 : 0;
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT, INVERTED, WATERLOGGED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		return defaultBlockState().setValue(FACING, context.getClickedFace())
				.setValue(LIT, level.hasNeighborSignal(pos))
				.setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
			@Nullable Orientation orientation, boolean movedByPiston) {
		if (!level.isClientSide()) {
			BlockState updated = withCorrectLight(state, level, pos);

			if (updated != state) {
				level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
			}
		}
	}

	private static BlockState withCorrectLight(BlockState state, Level level, BlockPos pos) {
		return state.setValue(LIT, level.hasNeighborSignal(pos) != state.getValue(INVERTED));
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState updated = withCorrectLight(state.cycle(INVERTED), level, pos);
		level.setBlock(pos, updated, Block.UPDATE_ALL);
		String mode = updated.getValue(INVERTED) ? "inverted" : "normal";
		player.displayClientMessage(
				Component.translatable("message." + MechanicalRevolution.MOD_ID + ".lamp." + mode), true);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.byFacing(state.getValue(FACING));
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}

		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	/** Outline for each direction the lamp can point in. */
	private static final class Shapes {
		private static final VoxelShape UP = box(2, 0, 2, 14, 10, 14);
		private static final VoxelShape DOWN = box(2, 6, 2, 14, 16, 14);
		private static final VoxelShape NORTH = box(2, 2, 6, 14, 14, 16);
		private static final VoxelShape SOUTH = box(2, 2, 0, 14, 14, 10);
		private static final VoxelShape WEST = box(6, 2, 2, 16, 14, 14);
		private static final VoxelShape EAST = box(0, 2, 2, 10, 14, 14);

		private static VoxelShape byFacing(Direction facing) {
			return switch (facing) {
				case UP -> UP;
				case DOWN -> DOWN;
				case NORTH -> NORTH;
				case SOUTH -> SOUTH;
				case WEST -> WEST;
				case EAST -> EAST;
			};
		}
	}
}

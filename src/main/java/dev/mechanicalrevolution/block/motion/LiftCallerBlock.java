package dev.mechanicalrevolution.block.motion;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.motion.LinearMoverBlockEntity;
import dev.mechanicalrevolution.registry.ModSounds;

/** Calls the platform of the nearest winch to its floor, by hand or with a signal. */
public class LiftCallerBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final int REACH = 8;

	public LiftCallerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWERED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
				.setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			boolean found = call(server, pos);
			player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".lift."
					+ (found ? "called" : "missing")), true);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
			@Nullable Orientation orientation, boolean movedByPiston) {
		boolean powered = level.hasNeighborSignal(pos);

		if (level instanceof ServerLevel server && powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);

			if (powered) {
				call(server, pos);
			}
		}
	}

	private static boolean call(ServerLevel level, BlockPos pos) {
		LinearMoverBlockEntity nearest = null;
		double best = Double.MAX_VALUE;

		for (int x = -REACH; x <= REACH; x += REACH) {
			for (int z = -REACH; z <= REACH; z += REACH) {
				BlockPos corner = pos.offset(x, 0, z);

				if (!level.isLoaded(corner)) {
					continue;
				}

				for (BlockEntity blockEntity : level.getChunkAt(corner).getBlockEntities().values()) {
					if (blockEntity instanceof LinearMoverBlockEntity mover && mover.isWinch() && isAbove(pos, mover.getBlockPos())) {
						double distance = mover.getBlockPos().distSqr(pos.atY(mover.getBlockPos().getY()));

						if (distance < best) {
							best = distance;
							nearest = mover;
						}
					}
				}
			}
		}

		if (nearest == null) {
			return false;
		}

		nearest.call(pos.getY());
		level.playSound(null, pos, ModSounds.CLUNK, SoundSource.BLOCKS, 0.5F, 1.8F);
		return true;
	}

	private static boolean isAbove(BlockPos caller, BlockPos winch) {
		return winch.getY() > caller.getY() && Math.abs(winch.getX() - caller.getX()) <= REACH
				&& Math.abs(winch.getZ() - caller.getZ()) <= REACH;
	}
}

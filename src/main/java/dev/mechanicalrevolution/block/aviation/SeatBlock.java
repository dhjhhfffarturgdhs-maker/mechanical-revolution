package dev.mechanicalrevolution.block.aviation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.entity.SeatEntity;

/** A seat for one person. Works on the ground, on lifts, on turning platforms and in aircraft. */
public class SeatBlock extends DirectedPartBlock {
	private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 7, 15), Block.box(2, 7, 12, 14, 16, 15));

	public SeatBlock(Properties properties) {
		this(properties, PartKind.SEAT, SHAPE);
	}

	protected SeatBlock(Properties properties, PartKind kind, VoxelShape north) {
		super(properties, kind, north);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player.isSecondaryUseActive() || player.isPassenger()) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			SeatEntity.sit(server, pos, player);
		}

		return InteractionResult.SUCCESS;
	}
}

package dev.mechanicalrevolution.block.aviation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.entity.AircraftEntity;

/** The pilot's seat with the instruments. It decides where the nose of the aircraft is and opens the pre-flight check. */
public class CockpitBlock extends SeatBlock {
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 6, 16), Block.box(1, 6, 0, 15, 13, 4), Block.box(2, 6, 12, 14, 16, 15));

	public CockpitBlock(Properties properties) {
		super(properties, PartKind.COCKPIT, SHAPE);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer pilot) {
			AircraftEntity.examine(pilot, pos);
		}

		return InteractionResult.SUCCESS;
	}
}

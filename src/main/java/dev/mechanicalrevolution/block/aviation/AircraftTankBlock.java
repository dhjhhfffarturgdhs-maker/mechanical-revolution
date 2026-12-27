package dev.mechanicalrevolution.block.aviation;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;

/** Fuel tank of an aircraft. Takes four buckets of biofuel, by hand or through a pipe. */
public class AircraftTankBlock extends AircraftPartBlock implements EntityBlock {
	public AircraftTankBlock(Properties properties) {
		super(properties, PartKind.FUEL_TANK);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TankBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : (world, pos, blockState, blockEntity) -> {
			if (blockEntity instanceof TankBlockEntity tank && world instanceof ServerLevel server) {
				tank.serverTick(server);
			}
		};
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof TankBlockEntity tank) {
			InteractionResult result = tank.useItem(player, hand, stack, hit.getDirection());

			if (result != InteractionResult.PASS) {
				return result;
			}
		}

		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}
}

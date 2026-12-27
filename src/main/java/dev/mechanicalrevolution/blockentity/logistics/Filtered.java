package dev.mechanicalrevolution.blockentity.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;

import dev.mechanicalrevolution.logistics.FilterMenu;

/** A block entity with a filter that players can set in a window. */
public interface Filtered extends ExtendedScreenHandlerFactory<BlockPos> {
	ItemFilter filter();

	private BlockEntity self() {
		return (BlockEntity) this;
	}

	@Override
	default Component getDisplayName() {
		return self().getBlockState().getBlock().getName();
	}

	@Override
	default AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new FilterMenu(id, inventory, filter(), self().getBlockPos());
	}

	@Override
	default BlockPos getScreenOpeningData(ServerPlayer player) {
		return self().getBlockPos();
	}
}

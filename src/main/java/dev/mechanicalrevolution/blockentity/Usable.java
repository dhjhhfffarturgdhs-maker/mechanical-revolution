package dev.mechanicalrevolution.blockentity;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A block entity that reacts to clicks. Called on both sides. */
public interface Usable {
	/** Returns {@link InteractionResult#PASS} to let the click do something else. */
	default InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		return InteractionResult.PASS;
	}

	default InteractionResult useEmptyHand(Player player, Direction side) {
		return InteractionResult.PASS;
	}
}

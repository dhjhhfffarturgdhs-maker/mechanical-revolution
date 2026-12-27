package dev.mechanicalrevolution.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;

/**
 * Lets the tools of the mod work on blocks with a window. Without this a chest would open instead of being taught to a
 * mechanical arm, and a machine would show its slots instead of obeying the wrench.
 */
public final class ToolClicks {
	private ToolClicks() {
	}

	public static void initialize() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);

			if (player.isSpectator() || stack.isEmpty()) {
				return InteractionResult.PASS;
			}

			UseOnContext context = new UseOnContext(player, hand, hit);
			return goesFirst(stack, context) ? stack.useOn(context) : InteractionResult.PASS;
		});
	}

	private static boolean goesFirst(ItemStack stack, UseOnContext context) {
		return stack.is(ModItems.WRENCH) || stack.is(ModItems.WELDER) || stack.is(ModItems.GUIDE_BOOK) || stack.is(ModItems.RADIO_REMOTE)
				|| stack.is(ModItems.TIMETABLE) || stack.is(ModItems.BLUEPRINT) && !context.getLevel().getBlockState(context.getClickedPos()).is(ModBlocks.BUILDER)
				|| stack.getItem() instanceof ArmItem && ArmItem.isPlace(context);
	}
}

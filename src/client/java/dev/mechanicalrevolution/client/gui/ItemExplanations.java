package dev.mechanicalrevolution.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.client.MechanicalRevolutionClient;
import dev.mechanicalrevolution.client.guide.GuideRecipes;
import dev.mechanicalrevolution.item.UnfinishedItem;

/** Adds a short explanation below the name of every item of this mod. */
public final class ItemExplanations {
	/** Widest line in pixels before the text wraps. */
	private static final int MAX_WIDTH = 190;

	private ItemExplanations() {
	}

	public static void initialize() {
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (MechanicalRevolutionClient.config().itemExplanations() && isOurs(stack)) {
				lines.addAll(Math.min(1, lines.size()), explain(stack));
			}

			if (UnfinishedItem.step(stack) > 0) {
				Component next = GuideRecipes.nextStep(stack);

				if (next != null) {
					lines.add(next);
				}
			}
		});
	}

	private static boolean isOurs(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(MechanicalRevolution.MOD_ID);
	}

	private static List<Component> explain(ItemStack stack) {
		String key = stack.getItem().getDescriptionId() + ".description";
		Language language = Language.getInstance();

		if (!language.has(key)) {
			return List.of();
		}

		List<Component> result = new ArrayList<>();

		for (FormattedText line : Minecraft.getInstance().font.getSplitter()
				.splitLines(language.getOrDefault(key), MAX_WIDTH, Style.EMPTY)) {
			result.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
		}

		return result;
	}
}

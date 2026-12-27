package dev.mechanicalrevolution.client.guide;

import java.util.List;
import java.util.Locale;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import dev.mechanicalrevolution.MechanicalRevolution;

/**
 * One page of the encyclopedia. Its texts live in the language files.
 *
 * @param titled   whether the page has a title of its own; otherwise it is called like its first item
 * @param items    blocks and items the page explains
 * @param sections names of the paragraphs
 * @param steps    for lessons: the scene of every step, or an empty text
 * @param scenes   3D pictures
 * @param related  other pages worth reading
 */
record GuidePage(String id, String category, Identifier icon, boolean titled, List<Identifier> items, List<String> sections, List<String> steps,
		List<String> scenes, List<String> related) {
	static final String KEY = "guide." + MechanicalRevolution.MOD_ID + ".";

	static ItemStack stack(Identifier item) {
		return new ItemStack(BuiltInRegistries.ITEM.getValue(item));
	}

	ItemStack iconStack() {
		return stack(icon);
	}

	Component title() {
		return titled ? Component.translatable(KEY + "page." + id + ".title") : stack(items.getFirst()).getHoverName();
	}

	Component text(String part) {
		return Component.translatable(KEY + "page." + id + "." + part);
	}

	/** How well the page fits what the player is looking for: 0 not at all, 3 best. */
	int rank(String query) {
		String title = title().getString().toLowerCase(Locale.ROOT);

		if (title.startsWith(query)) {
			return 3;
		}

		if (title.contains(query) || items.stream().anyMatch(item -> stack(item).getHoverName().getString().toLowerCase(Locale.ROOT).contains(query))) {
			return 2;
		}

		for (String section : sections) {
			if (text(section).getString().toLowerCase(Locale.ROOT).contains(query)) {
				return 1;
			}
		}

		for (int step = 1; step <= steps.size(); step++) {
			if (text("step" + step).getString().toLowerCase(Locale.ROOT).contains(query)) {
				return 1;
			}
		}

		return 0;
	}
}

package dev.mechanicalrevolution.test;

import java.util.Map;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.mechanicalrevolution.client.gui.SettingsScreen;
import dev.mechanicalrevolution.client.localization.ModTranslations;
import dev.mechanicalrevolution.localization.LanguageChoice;
import dev.mechanicalrevolution.registry.DecorBlocks;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;

/** Switches the language of the mod in a running client and takes a picture of each. */
@SuppressWarnings("UnstableApiUsage")
public class SettingsClientTest implements FabricClientGameTest {
	private static final Map<LanguageChoice, String> WRENCH = Map.of(
			LanguageChoice.UKRAINIAN, "Гайковий ключ",
			LanguageChoice.RUSSIAN, "Гаечный ключ",
			// The test runs with English game language, for which the mod falls back to Ukrainian.
			LanguageChoice.AUTO, "Гайковий ключ");

	@Override
	public void runTest(ClientGameTestContext context) {
		context.setScreen(() -> new SettingsScreen(null));

		for (Map.Entry<LanguageChoice, String> entry : WRENCH.entrySet()) {
			context.runOnClient(minecraft -> ModTranslations.choose(entry.getKey()));
			context.waitTicks(2);
			String name = context.computeOnClient(minecraft -> Component.translatable(ModItems.WRENCH.getDescriptionId()).getString());
			check(entry.getValue().equals(name), entry.getKey() + " shows " + name);
			context.takeScreenshot("settings-" + entry.getKey().id());
		}

		context.runOnClient(minecraft -> {
			Language language = Language.getInstance();
			ModItems.all().forEach(item -> check(language.has(item.getDescriptionId() + ".description"), item + " is not explained"));
			ModBlocks.all().forEach(block -> check(language.has(block.getDescriptionId()), block + " has no name"));
			DecorBlocks.all().forEach(block -> check(language.has(block.getDescriptionId()), block + " has no name"));
			check(!language.getOrDefault("block.minecraft.stone").equals("block.minecraft.stone"), "vanilla texts still work");
		});
		context.setScreen(() -> null);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}

package dev.mechanicalrevolution.client.gui;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

import dev.mechanicalrevolution.MechanicalRevolution;

/** The two ways into the settings: a key during the game and a button in the options menu. */
public final class SettingsAccess {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MechanicalRevolution.id("general"));

	private static final KeyMapping OPEN_SETTINGS = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key." + MechanicalRevolution.MOD_ID + ".settings", InputConstants.Type.KEYSYM, InputConstants.KEY_K, CATEGORY));

	private SettingsAccess() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			while (OPEN_SETTINGS.consumeClick()) {
				minecraft.setScreen(new SettingsScreen(null));
			}
		});

		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (screen instanceof OptionsScreen) {
				Screens.getButtons(screen).add(Button.builder(Component.translatable(SettingsScreen.KEY + ".open"),
						button -> minecraft.setScreen(new SettingsScreen(screen))).bounds(6, 6, 130, 20).build());
			}
		});
	}
}

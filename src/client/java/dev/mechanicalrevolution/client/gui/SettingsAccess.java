package dev.mechanicalrevolution.client.gui;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.client.guide.GuideScreen;

/**
 * The ways into the windows that belong to no block: keys during the game for settings and encyclopedia, and a button in the
 * options menu.
 */
public final class SettingsAccess {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MechanicalRevolution.id("general"));

	private static final KeyMapping OPEN_SETTINGS = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key." + MechanicalRevolution.MOD_ID + ".settings", InputConstants.Type.KEYSYM, InputConstants.KEY_K, CATEGORY));

	private static final KeyMapping OPEN_GUIDE = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key." + MechanicalRevolution.MOD_ID + ".guide", InputConstants.Type.KEYSYM, InputConstants.KEY_J, CATEGORY));

	private SettingsAccess() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			while (OPEN_SETTINGS.consumeClick()) {
				minecraft.setScreen(new SettingsScreen(null));
			}

			while (OPEN_GUIDE.consumeClick()) {
				GuideScreen.open(lookedAt(minecraft));
			}
		});

		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (screen instanceof OptionsScreen) {
				Screens.getButtons(screen).add(Button.builder(Component.translatable(SettingsScreen.KEY + ".open"),
						button -> minecraft.setScreen(new SettingsScreen(screen))).bounds(6, 6, 130, 20).build());
			}
		});
	}

	/** Name of the block of this mod the player looks at, or an empty text. */
	private static String lookedAt(Minecraft minecraft) {
		if (minecraft.level != null && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
			Identifier block = BuiltInRegistries.BLOCK.getKey(minecraft.level.getBlockState(hit.getBlockPos()).getBlock());
			return block.getNamespace().equals(MechanicalRevolution.MOD_ID) ? block.getPath() : "";
		}

		return "";
	}

	/** Whether a key is the one that opens and closes the encyclopedia. */
	public static boolean isGuideKey(KeyEvent event) {
		return OPEN_GUIDE.matches(event);
	}
}

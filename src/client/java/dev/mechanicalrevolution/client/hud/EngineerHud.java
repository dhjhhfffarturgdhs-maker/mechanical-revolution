package dev.mechanicalrevolution.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.registry.ModItems;

/** Shows the readings of the machine a player looks at while holding a wrench or a tachometer or wearing goggles. */
public final class EngineerHud {
	private static final int MARGIN = 6;

	private EngineerHud() {
	}

	public static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MechanicalRevolution.id("engineer"), EngineerHud::render);
	}

	private static boolean measures(LocalPlayer player) {
		return player.isHolding(stack -> stack.is(ModItems.WRENCH) || stack.is(ModItems.TACHOMETER))
				|| player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.GOGGLES);
	}

	private static void render(GuiGraphics graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;

		if (player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null || !measures(player)
				|| !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return;
		}

		BlockEntity block = minecraft.level.getBlockEntity(hit.getBlockPos());
		Readings readings = Readings.of(block);

		if (readings == null) {
			return;
		}

		Component name = block.getBlockState().getBlock().getName();
		int width = Math.max(80, Math.max(minecraft.font.width(name), readings.width(minecraft.font)));
		int x = graphics.guiWidth() / 2 + 16;
		int y = graphics.guiHeight() / 2 - 4;
		Panels.plate(graphics, x, y, width + 2 * MARGIN, Readings.LINE_HEIGHT + readings.height() + 2 * MARGIN - 2);
		graphics.drawString(minecraft.font, name, x + MARGIN, y + MARGIN, Panels.BRASS);
		readings.draw(graphics, minecraft.font, x + MARGIN, y + MARGIN + Readings.LINE_HEIGHT, width);
	}
}

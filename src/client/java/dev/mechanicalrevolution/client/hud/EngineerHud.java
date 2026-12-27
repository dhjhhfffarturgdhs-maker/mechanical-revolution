package dev.mechanicalrevolution.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.mechanics.NetworkStatus;
import dev.mechanicalrevolution.registry.ModItems;

/** Shows the readings of the machine a player looks at while holding a wrench or a tachometer. */
public final class EngineerHud {
	private static final String KEY = "reading." + MechanicalRevolution.MOD_ID + ".";
	private static final int LINE = 11;
	private static final int MARGIN = 6;

	private record Line(Component text, int color) {
	}

	private EngineerHud() {
	}

	public static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MechanicalRevolution.id("engineer"), EngineerHud::render);
	}

	private static void render(GuiGraphics graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;

		if (player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null
				|| !player.isHolding(stack -> stack.is(ModItems.WRENCH) || stack.is(ModItems.TACHOMETER))
				|| !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return;
		}

		BlockEntity block = minecraft.level.getBlockEntity(hit.getBlockPos());

		if (!(block instanceof KineticBlockEntity) && !(block instanceof Inspectable)) {
			return;
		}

		List<Line> lines = new ArrayList<>();
		lines.add(new Line(block.getBlockState().getBlock().getName(), Panels.BRASS));
		double load = -1;

		if (block instanceof KineticBlockEntity kinetic && kinetic.network() != 0) {
			load = ClientKinetics.stress(kinetic);
			addKinetics(lines, kinetic, load);
		}

		if (block instanceof Inspectable inspectable) {
			inspectable.inspect((key, value) -> lines.add(new Line(Component.translatable(KEY + key, value), Panels.WHITE)));
		}

		draw(graphics, minecraft, lines, load);
	}

	private static void addKinetics(List<Line> lines, KineticBlockEntity block, double load) {
		double rpm = ClientKinetics.rpm(block);
		lines.add(new Line(Component.translatable(KEY + "speed", String.format(Locale.ROOT, "%.0f", Math.abs(rpm))), Panels.WHITE));

		if (Math.abs(rpm) >= 0.5) {
			lines.add(new Line(Component.translatable(KEY + (rpm > 0 ? "positive" : "negative")), Panels.GREY));
		}

		NetworkStatus status = ClientKinetics.status(block);

		if (status.isFault()) {
			lines.add(new Line(Component.translatable(KEY + "status_" + status.name().toLowerCase(Locale.ROOT)), Panels.RED));
		}

		lines.add(new Line(Component.translatable(KEY + "load", String.format(Locale.ROOT, "%.0f", load * 100)),
				Panels.loadColor(load)));
	}

	private static void draw(GuiGraphics graphics, Minecraft minecraft, List<Line> lines, double load) {
		int width = 80;

		for (Line line : lines) {
			width = Math.max(width, minecraft.font.width(line.text()));
		}

		int bar = load >= 0 ? 6 : 0;
		int x = graphics.guiWidth() / 2 + 16;
		int y = graphics.guiHeight() / 2 - 4;
		int height = lines.size() * LINE + 2 * MARGIN - 2 + bar;
		Panels.plate(graphics, x, y, width + 2 * MARGIN, height);

		for (int i = 0; i < lines.size(); i++) {
			graphics.drawString(minecraft.font, lines.get(i).text(), x + MARGIN, y + MARGIN + i * LINE, lines.get(i).color());
		}

		if (load >= 0) {
			Panels.bar(graphics, x + MARGIN, y + height - MARGIN - 3, width, 3, load, Panels.loadColor(load));
		}
	}
}

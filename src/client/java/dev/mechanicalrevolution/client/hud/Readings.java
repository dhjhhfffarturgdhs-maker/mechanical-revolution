package dev.mechanicalrevolution.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.mechanics.NetworkStatus;

/**
 * What the instruments say about a block: speed, direction, load and everything special to it.
 *
 * @param load share of the possible load, or a negative number for blocks without a shaft
 */
public record Readings(List<Line> lines, double load) {
	public static final int LINE_HEIGHT = 11;

	private static final String KEY = "reading." + MechanicalRevolution.MOD_ID + ".";
	private static final int BAR = 6;

	/** One line of text. */
	public record Line(Component text, int color) {
	}

	/** Reads a block, or returns null when there is nothing to measure. */
	public static @Nullable Readings of(@Nullable BlockEntity block) {
		if (!(block instanceof KineticBlockEntity) && !(block instanceof Inspectable)) {
			return null;
		}

		List<Line> lines = new ArrayList<>();
		double load = -1;

		if (block instanceof KineticBlockEntity kinetic && kinetic.network() != 0) {
			load = ClientKinetics.stress(kinetic);
			addKinetics(lines, kinetic, load);
		}

		if (block instanceof Inspectable inspectable) {
			inspectable.inspect((key, value) -> lines.add(new Line(Component.translatable(KEY + key, value), Panels.WHITE)));
		}

		return new Readings(lines, load);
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

		lines.add(new Line(Component.translatable(KEY + "load", String.format(Locale.ROOT, "%.0f", load * 100)), Panels.loadColor(load)));
	}

	public int width(Font font) {
		return lines.stream().mapToInt(line -> font.width(line.text())).max().orElse(0);
	}

	public int height() {
		return lines.size() * LINE_HEIGHT + (load >= 0 ? BAR : 0);
	}

	/** Draws all lines and below them the bar that shows the load. */
	public void draw(GuiGraphics graphics, Font font, int x, int y, int barWidth) {
		for (Line line : lines) {
			graphics.drawString(font, line.text(), x, y, line.color());
			y += LINE_HEIGHT;
		}

		if (load >= 0) {
			Panels.bar(graphics, x, y + 1, barWidth, 3, load, Panels.loadColor(load));
		}
	}
}

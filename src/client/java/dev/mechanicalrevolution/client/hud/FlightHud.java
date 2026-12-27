package dev.mechanicalrevolution.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.client.flight.PilotInput;
import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.entity.VehicleEntity;
import dev.mechanicalrevolution.physics.FlightTelemetry;

/** The instruments of an aircraft: artificial horizon, compass, speed, height, engine and fuel. */
public final class FlightHud {
	private static final String KEY = "flight." + MechanicalRevolution.MOD_ID + ".";
	private static final int SKY = 0xFF4A86B8;
	private static final int EARTH = 0xFF7A5638;
	private static final int HORIZON = 66;
	private static final int WIDTH = 104;
	private static final int LINE = 11;
	/** Half the width of the row with the items in the player's hands. */
	private static final int HOTBAR = 91;
	/** Hints about the keys disappear once the vehicle has been on its way for a while. */
	private static final int HINT_TICKS = 200;

	private static int airborneTicks;

	private FlightHud() {
	}

	public static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MechanicalRevolution.id("flight"), FlightHud::render);
	}

	/** Counts how long the player has been flying. */
	public static void tick() {
		VehicleEntity aircraft = PilotInput.aircraft();

		if (aircraft == null) {
			airborneTicks = 0;
		} else if (aircraft.readings() != null && (!aircraft.readings().onGround() || aircraft.readings().airspeed() > 3)) {
			airborneTicks++;
		}
	}

	private static void render(GuiGraphics graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		VehicleEntity aircraft = PilotInput.aircraft();

		if (aircraft == null || aircraft.readings() == null || minecraft.options.hideGui) {
			return;
		}

		FlightTelemetry readings = aircraft.readings();
		// In a very small window there is no room next to the items in the player's hands, so everything moves above them.
		int bottom = graphics.guiHeight() - (graphics.guiWidth() < 2 * (HOTBAR + WIDTH + 8) ? 50 : 6);
		horizon(graphics, 6, bottom - HORIZON, readings);
		numbers(graphics, minecraft.font, bottom - HORIZON, readings);
		gauges(graphics, minecraft.font, graphics.guiWidth() - WIDTH - 6, bottom - HORIZON, readings, aircraft);
		warnings(graphics, minecraft.font, readings, aircraft);

		if (PilotInput.isPilot() && airborneTicks < HINT_TICKS) {
			hints(graphics, minecraft, aircraft);
		}
	}

	/** Blue above, brown below, turned against the aircraft just like the real horizon seems to be. */
	private static void horizon(GuiGraphics graphics, int x, int y, FlightTelemetry readings) {
		int half = HORIZON / 2;
		graphics.enableScissor(x, y, x + HORIZON, y + HORIZON);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + half, y + half);
		graphics.pose().rotate((float) Math.toRadians(-readings.roll()));
		int shift = (int) Math.round(Math.clamp(readings.pitch(), -45.0, 45.0) * 0.8);
		graphics.fill(-HORIZON, -2 * HORIZON, HORIZON, shift, SKY);
		graphics.fill(-HORIZON, shift, HORIZON, 2 * HORIZON, EARTH);
		graphics.fill(-HORIZON, shift, HORIZON, shift + 1, Panels.WHITE);

		for (int mark = -30; mark <= 30; mark += 10) {
			if (mark != 0) {
				int width = mark % 20 == 0 ? 8 : 5;
				int line = shift - (int) Math.round(mark * 0.8);
				graphics.fill(-width, line, width, line + 1, 0xC0FFFFFF);
			}
		}

		graphics.pose().popMatrix();
		graphics.disableScissor();
		// The aircraft itself stands still in the middle.
		graphics.fill(x + half - 16, y + half, x + half - 6, y + half + 2, Panels.BRASS);
		graphics.fill(x + half + 6, y + half, x + half + 16, y + half + 2, Panels.BRASS);
		graphics.fill(x + half - 1, y + half, x + half + 1, y + half + 2, Panels.BRASS);
		graphics.renderOutline(x, y, HORIZON, HORIZON, Panels.BRASS);
	}

	private static String whole(double value) {
		return Long.toString(Math.round(value));
	}

	/** One digit after the point, and never a zero with a minus. */
	private static String tenths(double value) {
		return String.format(Locale.ROOT, "%.1f", Math.round(10 * value) / 10.0);
	}

	/**
	 * Speed, height and so on, next to the horizon.
	 *
	 * @param row upper edge of the horizon
	 */
	private static void numbers(GuiGraphics graphics, Font font, int row, FlightTelemetry readings) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable(KEY + "speed", whole(readings.airspeed() * 3.6)));
		lines.add(Component.translatable(KEY + "altitude", whole(readings.altitude())));
		lines.add(Component.translatable(KEY + "climb", (readings.verticalSpeed() > 0.05 ? "+" : "") + tenths(readings.verticalSpeed())));
		String[] points = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
		lines.add(Component.translatable(KEY + "heading", whole(readings.heading() % 360),
				Component.translatable(KEY + "point_" + points[Math.floorMod(Math.round(readings.heading() / 45), 8)])));
		lines.add(Component.translatable(KEY + "load", tenths(readings.loadFactor())));
		lines.add(Component.translatable(KEY + "engine_rpm", whole(readings.engineRpm())));
		int width = Math.max(WIDTH, lines.stream().mapToInt(font::width).max().orElse(0) + 10);
		// If this would cover the items in the player's hands, it goes on top of the horizon.
		boolean beside = 6 + HORIZON + 4 + width < graphics.guiWidth() / 2 - HOTBAR;
		int x = beside ? 6 + HORIZON + 4 : 6;
		int y = beside ? row : row - HORIZON - 4;
		Panels.plate(graphics, x, y, width, HORIZON);

		for (int i = 0; i < lines.size(); i++) {
			graphics.drawString(font, lines.get(i), x + 5, y + 4 + i * (LINE - 1), Panels.WHITE);
		}
	}

	private static void gauges(GuiGraphics graphics, Font font, int x, int y, FlightTelemetry readings, VehicleEntity aircraft) {
		Panels.plate(graphics, x, y, WIDTH, HORIZON);
		double heat = (readings.engineTemperature() - 20) / 140;
		gauge(graphics, font, x, y + 4, "power", readings.throttle(), Panels.BRASS);
		gauge(graphics, font, x, y + 19, "fuel", readings.fuel(), readings.fuel() < 0.15 ? Panels.RED : Panels.GREEN);
		gauge(graphics, font, x, y + 34, "heat", heat, readings.engineTemperature() > 125 ? Panels.RED : readings.engineTemperature() > 110
				? Panels.YELLOW : Panels.GREEN);
		gauge(graphics, font, x, y + 49, "condition", readings.condition(), readings.condition() < 0.5 ? Panels.RED : readings.condition() < 0.8
				? Panels.YELLOW : Panels.GREEN);
	}

	private static void gauge(GuiGraphics graphics, Font font, int x, int y, String name, double share, int color) {
		graphics.drawString(font, Component.translatable(KEY + name, whole(Math.clamp(share, 0.0, 1.0) * 100)), x + 5, y, Panels.GREY);
		Panels.bar(graphics, x + 5, y + 9, WIDTH - 10, 2, share, color);
	}

	private static void warnings(GuiGraphics graphics, Font font, FlightTelemetry readings, VehicleEntity aircraft) {
		List<String> warnings = new ArrayList<>();

		if (readings.stalled()) {
			warnings.add("warning_stall");
		}

		if (readings.fuel() <= 0) {
			warnings.add("warning_empty");
		} else if (readings.fuel() < 0.1) {
			warnings.add("warning_fuel");
		}

		if (readings.engineTemperature() > 125) {
			warnings.add("warning_heat");
		}

		if (!readings.onGround() && !aircraft.areEnginesOn() && !aircraft.isAirship() && !aircraft.isGroundVehicle()) {
			warnings.add("warning_engines");
		}

		if (aircraft.isTrain()) {
			if (aircraft.isAssisted()) {
				warnings.add("autopilot");
			}
		} else if (!aircraft.isAssisted()) {
			warnings.add("warning_manual");
		}

		// Blinks twice a second.
		boolean shown = aircraft.tickCount % 10 < 7;

		for (int i = 0; i < warnings.size(); i++) {
			boolean calm = warnings.get(i).equals("warning_manual") || warnings.get(i).equals("autopilot");

			if (shown || calm) {
				graphics.drawCenteredString(font, Component.translatable(KEY + warnings.get(i)), graphics.guiWidth() / 2, 24 + i * LINE,
						calm ? Panels.YELLOW : Panels.RED);
			}
		}
	}

	private static void hints(GuiGraphics graphics, Minecraft minecraft, VehicleEntity aircraft) {
		Options options = minecraft.options;

		if (aircraft.isTrain()) {
			show(graphics, minecraft, List.of(hint("drive", options.keyUp, options.keyDown), hint("train", options.keyJump, PilotInput.ASSIST),
					hint("brake", PilotInput.BRAKE, PilotInput.PANEL)));
			return;
		}

		if (aircraft.isGroundVehicle()) {
			show(graphics, minecraft, List.of(hint("drive", options.keyUp, options.keyDown), hint("steer", options.keyLeft, options.keyRight),
					hint("brake", PilotInput.BRAKE, PilotInput.PANEL)));
			return;
		}

		String kind = aircraft.isRotorcraft() ? "helicopter" : aircraft.isAirship() ? "airship" : "airplane";

		if (aircraft.isBoat()) {
			show(graphics, minecraft, List.of(hint("power_airplane", options.keyJump, options.keySprint), hint("steer", options.keyLeft, options.keyRight),
					hint("others", PilotInput.ENGINES, PilotInput.PANEL)));
			return;
		}

		show(graphics, minecraft, List.of(
				hint("power_" + kind, options.keyJump, options.keySprint),
				hint("pitch_" + kind, options.keyUp, options.keyDown),
				hint("roll_" + kind, options.keyLeft, options.keyRight),
				hint("rudder", PilotInput.RUDDER_LEFT, PilotInput.RUDDER_RIGHT),
				hint("others", PilotInput.ENGINES, PilotInput.PANEL)));
	}

	private static void show(GuiGraphics graphics, Minecraft minecraft, List<Component> lines) {
		int width = lines.stream().mapToInt(minecraft.font::width).max().orElse(0) + 12;
		Panels.plate(graphics, 6, 6, width, lines.size() * LINE + 9);

		for (int i = 0; i < lines.size(); i++) {
			graphics.drawString(minecraft.font, lines.get(i), 12, 11 + i * LINE, Panels.WHITE);
		}
	}

	private static Component hint(String name, KeyMapping first, KeyMapping second) {
		return Component.translatable(KEY + "hint_" + name, first.getTranslatedKeyMessage(), second.getTranslatedKeyMessage());
	}
}

package dev.mechanicalrevolution.client.flight;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

import dev.mechanicalrevolution.client.MechanicalRevolutionClient;
import dev.mechanicalrevolution.entity.VehicleEntity;
import dev.mechanicalrevolution.physics.Rotation;

/** Tilts the view of people on board together with the aircraft. */
public final class FlightCamera {
	private static double tilt;
	private static double previous;

	private FlightCamera() {
	}

	/** Follows the aircraft a little more softly than it really moves, which is easier on the stomach. */
	public static void tick() {
		VehicleEntity aircraft = MechanicalRevolutionClient.config().tiltsCamera() ? PilotInput.aircraft() : null;
		LocalPlayer player = Minecraft.getInstance().player;
		double wanted = 0;

		if (aircraft != null && player != null && Minecraft.getInstance().getCameraEntity() == player) {
			Rotation attitude = aircraft.attitude();
			// Seen from the side, a raised nose looks like a bank and a bank like a raised nose.
			double aside = Math.toRadians(player.getYRot()) - attitude.yaw();
			wanted = attitude.roll() * Math.cos(aside) + attitude.pitch() * Math.sin(aside);
		}

		previous = tilt;
		tilt += (wanted - tilt) * 0.35;

		if (Math.abs(tilt) < 1.0e-4) {
			tilt = 0;
		}
	}

	/** Angle in radians by which the picture is turned, positive to the left. */
	public static float tilt() {
		return tilt == 0 && previous == 0 ? 0
				: (float) -Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true), previous, tilt);
	}
}

package dev.mechanicalrevolution.aviation;

import dev.mechanicalrevolution.physics.FlightTelemetry;

/**
 * Turns the two keys for more and less power into a lever position.
 *
 * <p>In airplanes and airships the keys move the lever and it stays where it was left. In helicopters with stabilisation
 * they ask for climbing or sinking, and letting go holds the height, because nobody can balance a lever with two keys.
 */
public final class PilotLevers {
	private static final double LEVER_PER_TICK = 0.02;
	private static final double CLIMB_RATE = 5.0;
	private static final double SINK_RATE = -3.0;
	/** Rotor pitch that carries a typical helicopter. */
	private static final double USUAL_COLLECTIVE = 0.45;
	private static final double WORKING_RPM = 1900;

	private double position;
	private double trim = USUAL_COLLECTIVE;

	/** Lever position from 0 to 1. */
	public double position() {
		return position;
	}

	public void setPosition(double position) {
		this.position = Math.clamp(position, 0.0, 1.0);
		trim = Math.max(USUAL_COLLECTIVE, this.position);
	}

	/**
	 * Moves the lever for one game tick.
	 *
	 * @param up   whether the pilot wants more power
	 * @param down whether the pilot wants less power
	 * @param hold whether the vehicle is a helicopter that should hold its height
	 */
	public double update(boolean up, boolean down, boolean hold, FlightTelemetry telemetry) {
		int wish = (up ? 1 : 0) - (down ? 1 : 0);

		if (!hold) {
			position = Math.clamp(position + wish * LEVER_PER_TICK, 0.0, 1.0);
			return position;
		}

		if (telemetry.onGround() && wish <= 0) {
			trim = USUAL_COLLECTIVE;
			position = Math.max(0.0, position - 2 * LEVER_PER_TICK);
			return position;
		}

		if (telemetry.engineRpm() < WORKING_RPM && telemetry.onGround()) {
			// Let the rotor get up to speed first.
			position = Math.min(position + LEVER_PER_TICK, 0.1);
			return position;
		}

		double wanted = wish > 0 ? CLIMB_RATE : wish < 0 ? SINK_RATE : 0.0;
		// Close to the ground the last blocks are taken gently by the pilot; the lever only smooths the way.
		double error = wanted - telemetry.verticalSpeed();
		trim = Math.clamp(trim + 0.0025 * error, 0.1, 1.0);
		double target = Math.clamp(trim + 0.07 * error, 0.05, 1.0);
		position = Math.clamp(position + Math.clamp(target - position, -3 * LEVER_PER_TICK, LEVER_PER_TICK), 0.0, 1.0);
		return position;
	}
}

package dev.mechanicalrevolution.power;

/**
 * Works out what a windmill gets from the wind.
 *
 * <p>Doubling the wind speed gives four times the torque and twice the speed, so eight times the power. More
 * sail area helps proportionally. In a storm the sails are reefed automatically to keep them in one piece.
 */
public final class Windmill {
	private static final double AIR_DENSITY = 1.2;
	/** Torque coefficient of a mill with many broad sails at standstill. */
	private static final double STALL_TORQUE_COEFFICIENT = 0.45;
	/** Speed of the sail tips without load, compared with the wind. */
	private static final double FREE_TIP_SPEED_RATIO = 2.6;
	private static final double REEFING_SPEED = 14.0;
	private static final double SHUTDOWN_SPEED = 24.0;

	private Windmill() {
	}

	/**
	 * Updates the source from the current wind.
	 *
	 * @param windSpeed wind speed in m/s across the sails
	 * @param sailArea  total sail area in m²
	 * @param radius    distance from the hub to the sail tips in blocks
	 * @param direction direction the sails are set to turn in
	 */
	public static void update(DroopSource source, double windSpeed, double sailArea, double radius, int direction) {
		if (!(windSpeed > 0.0) || !(sailArea > 0.0) || !(radius > 0.0) || windSpeed >= SHUTDOWN_SPEED) {
			source.set(0.0, 0.0, 0);
			return;
		}

		double reefed = Math.clamp((SHUTDOWN_SPEED - windSpeed) / (SHUTDOWN_SPEED - REEFING_SPEED), 0.0, 1.0);
		double effective = Math.min(windSpeed, REEFING_SPEED);
		double torque = 0.5 * AIR_DENSITY * sailArea * effective * effective * radius * STALL_TORQUE_COEFFICIENT;
		source.set(FREE_TIP_SPEED_RATIO * effective / radius, torque * reefed, direction);
	}

	/** Whether the wind is so strong that the sails are being taken in. */
	public static boolean isReefing(double windSpeed) {
		return windSpeed > REEFING_SPEED;
	}
}

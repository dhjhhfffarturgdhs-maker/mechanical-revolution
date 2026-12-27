package dev.mechanicalrevolution.physics;

/**
 * Physics options for server administrators.
 *
 * @param substeps         simulation steps per game tick; more is smoother but costs more time
 * @param gravity          gravity in m/s²
 * @param liftScale        multiplies the force of wings and rotors
 * @param dragScale        multiplies air resistance of the hull
 * @param torqueReaction   how much propellers twist the aircraft, from 0 (off) to 1 (realistic)
 * @param fuelConsumption  multiplies fuel use; tanks would last for hours at realistic values
 * @param maxSpeed         speed in m/s above which air resistance rises steeply, to protect chunk loading
 */
public record FlightSettings(int substeps, double gravity, double liftScale, double dragScale, double torqueReaction,
		double fuelConsumption, double maxSpeed) {
	public static final FlightSettings DEFAULT = new FlightSettings(4, Atmosphere.GRAVITY, 1.0, 1.0, 0.3, 15.0, 80.0);

	public FlightSettings {
		if (substeps < 1 || substeps > 20) {
			throw new IllegalArgumentException("substeps must be between 1 and 20, got " + substeps);
		}

		if (!(gravity >= 0 && liftScale >= 0 && dragScale >= 0 && torqueReaction >= 0 && fuelConsumption >= 0
				&& maxSpeed > 0)) {
			throw new IllegalArgumentException("Flight settings must not be negative");
		}
	}
}

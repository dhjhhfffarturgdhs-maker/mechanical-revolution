package dev.mechanicalrevolution.mechanics;

/**
 * Rules that server administrators can tune.
 *
 * @param stressLimit        stress (demanded torque divided by available torque) at which protection starts counting
 * @param overloadGraceTicks how long an overload may last before the protection trips
 * @param tripCooldownTicks  how long the sources stay disengaged after a trip
 * @param protectionEnabled  when false, overloaded networks simply stall and never trip
 * @param wearEnabled        when false, parts never fail from too much torque or speed
 * @param wearSecondsAtDouble seconds a part survives at twice its rated torque or speed
 */
public record NetworkSettings(double stressLimit, int overloadGraceTicks, int tripCooldownTicks,
		boolean protectionEnabled, boolean wearEnabled, double wearSecondsAtDouble) {
	public static final NetworkSettings DEFAULT = new NetworkSettings(1.0, 60, 100, true, true, 20.0);

	public NetworkSettings {
		if (!(stressLimit > 0.0)) {
			throw new IllegalArgumentException("stressLimit must be positive, got " + stressLimit);
		}

		if (overloadGraceTicks < 1 || tripCooldownTicks < 1) {
			throw new IllegalArgumentException("overload timings must be at least one tick");
		}

		if (!(wearSecondsAtDouble > 0.0)) {
			throw new IllegalArgumentException("wearSecondsAtDouble must be positive, got " + wearSecondsAtDouble);
		}
	}
}

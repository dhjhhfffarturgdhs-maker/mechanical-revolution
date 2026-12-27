package dev.mechanicalrevolution.mechanics;

/**
 * Read-only summary of a network for interfaces and for sending to players.
 *
 * @param networkId id that stays the same until the structure changes
 * @param omega     speed of the reference part in rad/s
 * @param capacity  torque available at the reference part in N·m
 * @param demand    torque needed at the reference part in N·m
 * @param power     power taken from the sources in watts
 * @param inertia   inertia felt at the reference part in kg·m²
 * @param nodes     number of connected parts
 * @param status    what the network is doing
 */
public record NetworkSnapshot(int networkId, double omega, double capacity, double demand, double power,
		double inertia, int nodes, NetworkStatus status) {
	/** Demanded torque divided by available torque. {@code 1} means fully loaded. */
	public double stress() {
		if (capacity > 0.0) {
			return demand / capacity;
		}

		return 0.0;
	}

	/** Energy in joules stored in everything that turns. */
	public double storedEnergy() {
		return 0.5 * inertia * omega * omega;
	}
}

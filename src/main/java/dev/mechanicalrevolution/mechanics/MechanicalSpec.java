package dev.mechanicalrevolution.mechanics;

/**
 * Physical properties of one mechanical part.
 *
 * @param inertia        moment of inertia in kg·m²; a large value makes the part slow to speed up and stop
 * @param frictionTorque constant bearing friction in N·m, present whenever the part turns
 * @param viscousDrag    friction that grows with speed, in N·m per rad/s
 * @param maxRpm         speed above which the part starts to wear out
 * @param maxTorque      torque in N·m the part can carry before it starts to wear out
 */
public record MechanicalSpec(double inertia, double frictionTorque, double viscousDrag, double maxRpm, double maxTorque) {
	public MechanicalSpec {
		requirePositive("inertia", inertia);
		requireNotNegative("frictionTorque", frictionTorque);
		requireNotNegative("viscousDrag", viscousDrag);
		requirePositive("maxRpm", maxRpm);
		requirePositive("maxTorque", maxTorque);
	}

	public double maxRadPerSecond() {
		return RotationUnits.rpmToRadPerSecond(maxRpm);
	}

	private static void requirePositive(String name, double value) {
		if (!(value > 0.0) || Double.isInfinite(value)) {
			throw new IllegalArgumentException(name + " must be positive and finite, got " + value);
		}
	}

	private static void requireNotNegative(String name, double value) {
		if (!(value >= 0.0) || Double.isInfinite(value)) {
			throw new IllegalArgumentException(name + " must not be negative, got " + value);
		}
	}
}

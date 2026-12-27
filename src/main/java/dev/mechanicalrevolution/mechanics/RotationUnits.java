package dev.mechanicalrevolution.mechanics;

/**
 * Conversions between the units players see (RPM, kilowatts) and the SI units the simulation uses
 * internally (radians per second, newton-metres, watts, kilogram square metres).
 */
public final class RotationUnits {
	/** Length of one server tick in seconds. */
	public static final double TICK_SECONDS = 1.0 / 20.0;

	private static final double RAD_PER_SECOND_PER_RPM = 2.0 * Math.PI / 60.0;

	private RotationUnits() {
	}

	public static double rpmToRadPerSecond(double rpm) {
		return rpm * RAD_PER_SECOND_PER_RPM;
	}

	public static double radPerSecondToRpm(double radPerSecond) {
		return radPerSecond / RAD_PER_SECOND_PER_RPM;
	}

	/** Mechanical power in watts carried by a torque at a speed. */
	public static double power(double torque, double radPerSecond) {
		return torque * radPerSecond;
	}

	/** Moment of inertia of a solid disc or cylinder spinning around its axis. */
	public static double discInertia(double mass, double radius) {
		return 0.5 * mass * radius * radius;
	}

	/** Moment of inertia of a thin rim, the shape a flywheel approximates. */
	public static double rimInertia(double mass, double radius) {
		return mass * radius * radius;
	}
}

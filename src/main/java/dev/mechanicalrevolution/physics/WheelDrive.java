package dev.mechanicalrevolution.physics;

import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.power.CombustionEngine;

/**
 * The stepless gearbox between an engine and the wheels of a vehicle.
 *
 * <p>It lets the engine run at the speed that belongs to the position of the accelerator and hands on whatever power is
 * left then: much force at low speed, little at high speed. Below walking pace its clutch slips.
 */
public final class WheelDrive implements DrivenRotor {
	/** Highest speed forward and backward in m/s. */
	public static final double TOP_SPEED = 25.0;
	private static final double TOP_SPEED_BACKWARD = 7.0;
	private static final double EFFICIENCY = 0.85;
	private static final double CLUTCH_SPEED = 3.0;

	private final CombustionEngine.Design engine;
	private double demand;
	private double omega;

	WheelDrive(CombustionEngine.Design engine) {
		this.engine = engine;
	}

	/** Force in newtons an engine can bring to the ground at a speed in m/s. */
	public static double force(CombustionEngine.Design engine, double speed) {
		return EFFICIENCY * engine.maxTorque() * RotationUnits.rpmToRadPerSecond(engine.torqueRpm()) / Math.max(Math.abs(speed), CLUTCH_SPEED);
	}

	/**
	 * Presses the accelerator.
	 *
	 * @param wish  -1 is full power backward, 1 is full power forward
	 * @param speed forward speed in m/s
	 */
	void accelerate(double wish, double speed) {
		double limit = wish >= 0 ? TOP_SPEED - speed : TOP_SPEED_BACKWARD + speed;
		demand = Math.abs(wish) * Math.clamp(limit / 2.0, 0.0, 1.0);
	}

	/** Engine lever that belongs to the position of the accelerator. */
	double throttle() {
		return demand;
	}

	@Override
	public double resistingTorque(double omega) {
		if (demand <= 0.0) {
			return 0.0;
		}

		double idle = RotationUnits.rpmToRadPerSecond(engine.idleRpm());
		double rated = RotationUnits.rpmToRadPerSecond(engine.torqueRpm());
		double target = idle + (0.9 * rated - idle) * demand;
		return Math.clamp((omega - target) / (0.1 * rated), 0.0, 1.2) * engine.maxTorque();
	}

	@Override
	public double inertia() {
		return 0.2;
	}

	@Override
	public double gearRatio() {
		return 1.0;
	}

	@Override
	public void setOmega(double omega) {
		this.omega = omega;
	}

	/** Force in newtons at the wheels at a speed in m/s. */
	double force(double speed) {
		return EFFICIENCY * resistingTorque(omega) * omega / Math.max(Math.abs(speed), CLUTCH_SPEED);
	}
}

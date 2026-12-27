package dev.mechanicalrevolution.power;

import dev.mechanicalrevolution.mechanics.TorqueSource;

/** Turns stored electricity into rotation. Needs no start-up and works in both directions. */
public final class ElectricMotor implements TorqueSource {
	private static final double EFFICIENCY = 0.88;
	private static final double IDLE_SHARE = 0.01;

	private final double ratedPower;
	private final double maxTorque;
	private final GovernedSource governor = new GovernedSource();
	private double targetRpm;
	private int direction;

	/**
	 * @param ratedPower highest power in watts
	 * @param maxTorque  highest torque in N·m, available up to the speed where the power limit takes over
	 */
	public ElectricMotor(double ratedPower, double maxTorque) {
		this.ratedPower = ratedPower;
		this.maxTorque = maxTorque;
	}

	/** Sets the speed the motor should hold. Negative values turn it the other way. */
	public void setTargetRpm(double rpm) {
		targetRpm = Math.abs(rpm);
		direction = (int) Math.signum(rpm);
	}

	/**
	 * Draws electricity for one step.
	 *
	 * @param omega           current shaft speed in rad/s
	 * @param availableEnergy joules that can be drawn during this step
	 * @return joules actually used
	 */
	public double step(double dt, double omega, double availableEnergy) {
		double targetOmega = targetRpm * 2.0 * Math.PI / 60.0;

		if (direction == 0 || targetOmega == 0.0) {
			governor.switchOff();
			return 0.0;
		}

		double powerLimitedTorque = ratedPower / targetOmega;
		double torque = Math.min(maxTorque, powerLimitedTorque);
		governor.set(targetRpm, torque, direction);

		double idle = IDLE_SHARE * ratedPower * dt;
		double needed = idle + Math.abs(governor.torque(omega) * omega) * dt / EFFICIENCY;

		if (needed > availableEnergy) {
			double share = Math.max(0.0, availableEnergy - idle) / Math.max(1.0e-9, needed - idle);
			governor.set(targetRpm, torque * share, share > 0.0 ? direction : 0);
			return Math.max(0.0, Math.min(needed, availableEnergy));
		}

		return needed;
	}

	@Override
	public double torque(double omega) {
		return governor.torque(omega);
	}

	@Override
	public double maxTorque() {
		return governor.maxTorque();
	}

	@Override
	public int direction() {
		return governor.direction();
	}
}

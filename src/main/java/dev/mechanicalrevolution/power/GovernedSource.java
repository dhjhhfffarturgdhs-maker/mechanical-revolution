package dev.mechanicalrevolution.power;

import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.mechanics.TorqueSource;

/**
 * An engine with a governor: full torque below the rated speed, then just enough to hold it.
 *
 * <p>The governor works in a narrow band below the rated speed. Without load the engine settles at the top of
 * the band, under full load at the bottom, and beyond full load the speed collapses.
 */
public final class GovernedSource implements TorqueSource {
	private static final double GOVERNOR_BAND = 0.04;

	private double ratedOmega;
	private double maxTorque;
	private int direction;

	/** Changes speed, strength and direction. A direction of {@code 0} switches the engine off. */
	public void set(double ratedRpm, double maxTorque, int direction) {
		this.ratedOmega = Math.max(0.0, RotationUnits.rpmToRadPerSecond(ratedRpm));
		this.maxTorque = Math.max(0.0, maxTorque);
		this.direction = Integer.signum(direction);
	}

	public void switchOff() {
		direction = 0;
	}

	@Override
	public double torque(double omega) {
		if (direction == 0 || ratedOmega == 0.0) {
			return 0.0;
		}

		double shortfall = (ratedOmega - direction * omega) / (GOVERNOR_BAND * ratedOmega);
		return direction * maxTorque * Math.clamp(shortfall, 0.0, 1.0);
	}

	@Override
	public double maxTorque() {
		return direction == 0 || ratedOmega == 0.0 ? 0.0 : maxTorque;
	}

	@Override
	public int direction() {
		return ratedOmega == 0.0 ? 0 : direction;
	}
}

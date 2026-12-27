package dev.mechanicalrevolution.power;

import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.mechanics.RotationUnits;

/**
 * Turns rotation into electricity. The faster it spins, the more it produces and the harder it is to turn.
 */
public final class Generator implements MechanicalLoad {
	private static final double EFFICIENCY = 0.9;

	private final double ratedTorque;
	private final double ratedOmega;
	private double excitation = 1.0;

	/**
	 * @param ratedPower mechanical power in watts absorbed at the rated speed
	 * @param ratedRpm   speed at which it reaches that power
	 */
	public Generator(double ratedPower, double ratedRpm) {
		this.ratedOmega = RotationUnits.rpmToRadPerSecond(ratedRpm);
		this.ratedTorque = ratedPower / ratedOmega;
	}

	/** How much electricity is wanted, from 0 (storage is full, spins freely) to 1. */
	public void setExcitation(double excitation) {
		this.excitation = Math.clamp(excitation, 0.0, 1.0);
	}

	@Override
	public double resistance(double speed) {
		return excitation * ratedTorque * Math.min(1.0, speed / ratedOmega);
	}

	/** Electric power in watts at the given shaft speed. */
	public double electricPower(double speed) {
		return EFFICIENCY * resistance(Math.abs(speed)) * Math.abs(speed);
	}
}

package dev.mechanicalrevolution.power;

import dev.mechanicalrevolution.mechanics.TorqueSource;

/**
 * A wheel pushed by a stream of water or air: strongest at standstill, powerless once it keeps up with the
 * stream. There is no governor, so every added load slows it down. It delivers the most power at half its
 * free speed.
 */
public final class DroopSource implements TorqueSource {
	private double freeOmega;
	private double stallTorque;
	private int direction;

	/**
	 * @param freeOmega   speed in rad/s the wheel reaches without load
	 * @param stallTorque torque in N·m at standstill
	 * @param direction   direction of the stream, or {@code 0} for none
	 */
	public void set(double freeOmega, double stallTorque, int direction) {
		this.freeOmega = Math.max(0.0, freeOmega);
		this.stallTorque = Math.max(0.0, stallTorque);
		this.direction = Integer.signum(direction);
	}

	/** Power in watts at the best possible speed. */
	public double peakPower() {
		return maxTorque() * freeOmega / 4.0;
	}

	public double freeOmega() {
		return freeOmega;
	}

	@Override
	public double torque(double omega) {
		if (direction == 0 || freeOmega == 0.0) {
			return 0.0;
		}

		return direction * stallTorque * Math.clamp(1.0 - direction * omega / freeOmega, 0.0, 1.0);
	}

	@Override
	public double maxTorque() {
		return direction == 0 || freeOmega == 0.0 ? 0.0 : stallTorque;
	}

	@Override
	public int direction() {
		return freeOmega == 0.0 ? 0 : direction;
	}
}

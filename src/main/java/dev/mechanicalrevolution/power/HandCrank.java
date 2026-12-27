package dev.mechanicalrevolution.power;

import dev.mechanicalrevolution.mechanics.TorqueSource;

/** Muscle power. Every turn of the handle keeps the crank driving for a moment. */
public final class HandCrank implements TorqueSource {
	/** What a healthy adult can keep up for a few minutes. */
	public static final double RATED_RPM = 60.0;
	public static final double MAX_TORQUE = 60.0;
	/** Holding the use key turns the handle every 4 ticks, so the motion never stutters. */
	private static final int TICKS_PER_TURN = 8;
	private static final int MAX_STORED_TICKS = 16;

	private final GovernedSource arm = new GovernedSource();
	private int ticksLeft;
	private int direction;

	/** The player pushes the handle. Pushing the other way takes effect immediately. */
	public void turn(int direction) {
		if (direction != this.direction) {
			ticksLeft = 0;
		}

		this.direction = Integer.signum(direction);
		ticksLeft = Math.min(MAX_STORED_TICKS, ticksLeft + TICKS_PER_TURN);
		arm.set(RATED_RPM, MAX_TORQUE, this.direction);
	}

	/** Call once per tick. */
	public void tick() {
		if (ticksLeft > 0 && --ticksLeft == 0) {
			arm.switchOff();
		}
	}

	public boolean isTurning() {
		return ticksLeft > 0;
	}

	@Override
	public double torque(double omega) {
		return arm.torque(omega);
	}

	@Override
	public double maxTorque() {
		return arm.maxTorque();
	}

	@Override
	public int direction() {
		return arm.direction();
	}
}

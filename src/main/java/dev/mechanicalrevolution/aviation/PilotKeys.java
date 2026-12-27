package dev.mechanicalrevolution.aviation;

import dev.mechanicalrevolution.physics.FlightControls;

/** The keys a pilot holds down, packed into one number for the network. */
public record PilotKeys(int pressed) {
	/** Every key with its place in the number. */
	public enum Key {
		FORWARD, BACK, LEFT, RIGHT, POWER, LESS_POWER, RUDDER_LEFT, RUDDER_RIGHT, BRAKE;

		public int bit() {
			return 1 << ordinal();
		}
	}

	public static final PilotKeys NONE = new PilotKeys(0);

	public boolean isDown(Key key) {
		return (pressed & key.bit()) != 0;
	}

	private int axis(Key less, Key more) {
		return (isDown(more) ? 1 : 0) - (isDown(less) ? 1 : 0);
	}

	/**
	 * Translates the keys into stick and pedals.
	 *
	 * @param throttle position of the power lever
	 * @param steering whether the keys for left and right also move the rudder, as on the ground and in airships
	 */
	public FlightControls controls(double throttle, boolean steering, boolean assist) {
		int sideways = axis(Key.LEFT, Key.RIGHT);
		int pedals = axis(Key.RUDDER_LEFT, Key.RUDDER_RIGHT);
		boolean braking = isDown(Key.BRAKE) || throttle <= 0 && isDown(Key.LESS_POWER);
		return new FlightControls(throttle, axis(Key.FORWARD, Key.BACK), Math.clamp(pedals + (steering ? sideways : 0), -1, 1), sideways,
				braking ? 1 : 0, assist);
	}
}

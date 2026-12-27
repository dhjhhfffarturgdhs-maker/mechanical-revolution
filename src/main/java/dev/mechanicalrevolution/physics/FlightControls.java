package dev.mechanicalrevolution.physics;

/**
 * What the pilot is doing.
 *
 * @param throttle engine lever from 0 to 1; for helicopters the collective lever
 * @param pitch    -1 pushes the nose down, 1 pulls it up
 * @param yaw      -1 turns left, 1 turns right
 * @param roll     -1 banks left, 1 banks right
 * @param brake    wheel brakes from 0 to 1
 * @param assist   whether the stabilisation helps
 * @param drive    accelerator of vehicles with driven wheels, -1 is backward, 1 forward
 */
public record FlightControls(double throttle, double pitch, double yaw, double roll, double brake, boolean assist, double drive) {
	public static final FlightControls NEUTRAL = new FlightControls(0, 0, 0, 0, 0, true);

	public FlightControls {
		throttle = sanitize(throttle, 0.0);
		pitch = sanitize(pitch, -1.0);
		yaw = sanitize(yaw, -1.0);
		roll = sanitize(roll, -1.0);
		brake = sanitize(brake, 0.0);
		drive = sanitize(drive, -1.0);
	}

	/** Controls of something that only flies. */
	public FlightControls(double throttle, double pitch, double yaw, double roll, double brake, boolean assist) {
		this(throttle, pitch, yaw, roll, brake, assist, 0.0);
	}

	/** Controls of a vehicle on wheels. */
	public static FlightControls driving(double drive, double steering, double brake) {
		return new FlightControls(0, 0, steering, 0, brake, true, drive);
	}

	/** Input arrives over the network, so it may be anything. */
	private static double sanitize(double value, double min) {
		return Double.isNaN(value) ? 0.0 : Math.clamp(value, min, 1.0);
	}

	public FlightControls withThrottle(double value) {
		return new FlightControls(value, pitch, yaw, roll, brake, assist, drive);
	}

	public FlightControls withStick(double pitch, double roll) {
		return new FlightControls(throttle, pitch, yaw, roll, brake, assist, drive);
	}

	public FlightControls withYaw(double value) {
		return new FlightControls(throttle, pitch, value, roll, brake, assist, drive);
	}

	public FlightControls withBrake(double value) {
		return new FlightControls(throttle, pitch, yaw, roll, value, assist, drive);
	}

	public FlightControls withAssist(boolean value) {
		return new FlightControls(throttle, pitch, yaw, roll, brake, value, drive);
	}
}

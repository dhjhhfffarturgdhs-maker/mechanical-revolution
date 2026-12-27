package dev.mechanicalrevolution.power;

/**
 * Works out how hard a stream pushes a water wheel.
 *
 * <p>Two effects add up. Flowing water drags the paddles along; its force grows with the square of the stream
 * speed. Falling water fills the buckets on one side and pulls with its weight, which makes a waterfall much
 * stronger than a river.
 */
public final class WaterWheel {
	private static final double WATER_DENSITY = 1000.0;
	private static final double GRAVITY = 9.81;
	private static final double PADDLE_DRAG = 0.55;
	/** Speed in m/s at which water leaves a one block drop is too fast for a wheel; the buckets limit it. */
	private static final double FALLING_WATER_SPEED = 2.6;
	private static final double BUCKET_FILL = 0.12;

	private final double radius;
	private final double paddleArea;

	/**
	 * @param radius     wheel radius in blocks
	 * @param paddleArea area in m² of one paddle dipping into the water
	 */
	public WaterWheel(double radius, double paddleArea) {
		if (!(radius > 0.0) || !(paddleArea > 0.0)) {
			throw new IllegalArgumentException("Wheel dimensions must be positive");
		}

		this.radius = radius;
		this.paddleArea = paddleArea;
	}

	/**
	 * Updates the source from the water around the wheel.
	 *
	 * @param streamSpeed   signed speed in m/s of the water along the rim, averaged over the wet paddles
	 * @param wetPaddles    number of paddles in flowing water
	 * @param fallingBlocks signed number of blocks of water falling onto the rim; the sign is the side it falls on
	 */
	public void update(DroopSource source, double streamSpeed, int wetPaddles, double fallingBlocks) {
		double streamTorque = PADDLE_DRAG * WATER_DENSITY * paddleArea * wetPaddles
				* streamSpeed * Math.abs(streamSpeed) * radius;
		double weightTorque = BUCKET_FILL * WATER_DENSITY * paddleArea * GRAVITY * fallingBlocks * radius;
		double torque = streamTorque + weightTorque;

		if (torque == 0.0) {
			source.set(0.0, 0.0, 0);
			return;
		}

		// The stronger effect decides how fast the rim can move.
		double fallingShare = Math.abs(weightTorque) / (Math.abs(weightTorque) + Math.abs(streamTorque));
		double rimSpeed = fallingShare * FALLING_WATER_SPEED + (1.0 - fallingShare) * Math.abs(streamSpeed);
		source.set(rimSpeed / radius, Math.abs(torque), torque > 0.0 ? 1 : -1);
	}
}

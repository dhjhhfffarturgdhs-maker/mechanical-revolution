package dev.mechanicalrevolution.rail;

/**
 * Drives a train without a driver: it stops at every station, waits there and turns round at the end of the track.
 */
public final class Autopilot {
	/** Comfortable braking in m/s². */
	public static final double BRAKING = 1.6;
	/** Closer than this the train counts as arrived. */
	private static final double ARRIVED = 0.06;
	private static final int PAUSE_AT_THE_END = 60;

	/**
	 * What lies ahead.
	 *
	 * @param station  way in metres to the next station, or infinity
	 * @param waiting  time in ticks a train should stay there
	 * @param held     whether the station keeps trains back
	 * @param trackEnd way to the end of the track or to an obstacle, or infinity
	 */
	public record View(double station, int waiting, boolean held, double trackEnd) {
	}

	/**
	 * What the train should do.
	 *
	 * @param wish  -1 for backward, 1 for forward and 0 for standing still
	 * @param limit highest speed in m/s that still allows it to stop in time
	 */
	public record Order(int wish, double limit) {
	}

	private int direction = 1;
	private int left;
	private boolean waiting;
	/** Set after a stop, so that the train does not stop at the same station again right away. */
	private boolean leaving;

	/** Direction of travel, 1 or -1. */
	public int direction() {
		return direction;
	}

	/** Lets the train leave in the other direction. */
	public void turn() {
		direction = -direction;
		leaving = false;
	}

	public boolean isWaiting() {
		return waiting;
	}

	/** Remaining time at the station in ticks. */
	public int left() {
		return left;
	}

	public void restore(int savedDirection, boolean savedWaiting, int savedLeft) {
		direction = savedDirection < 0 ? -1 : 1;
		waiting = savedWaiting;
		left = savedLeft;
		leaving = false;
	}

	/** Speed from which a train can still stop within a distance. */
	public static double safeSpeed(double distance) {
		return Math.sqrt(2 * BRAKING * Math.max(0, distance));
	}

	/** Decides what to do in this tick. */
	public Order decide(View view, double speed) {
		boolean atStation = view.station < ARRIVED;

		if (waiting) {
			if (view.held && atStation) {
				left = Math.max(left, 1);
				return new Order(0, 0);
			}

			if (--left > 0) {
				return new Order(0, 0);
			}

			waiting = false;
			leaving = atStation;

			if (view.trackEnd < 1) {
				direction = -direction;
				leaving = false;
				// What was ahead of the train is behind it now, so the next look decides.
				return new Order(0, 0);
			}
		}

		if (leaving && !atStation) {
			leaving = false;
		}

		double station = leaving ? Double.POSITIVE_INFINITY : view.station;
		double goal = Math.min(station, view.trackEnd);

		if (goal < ARRIVED && Math.abs(speed) < 0.3) {
			waiting = true;
			left = station < ARRIVED ? Math.max(1, view.waiting) : PAUSE_AT_THE_END;
			return new Order(0, 0);
		}

		return new Order(direction, safeSpeed(goal));
	}
}

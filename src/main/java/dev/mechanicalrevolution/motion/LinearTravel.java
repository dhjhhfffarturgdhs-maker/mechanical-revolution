package dev.mechanicalrevolution.motion;

/**
 * Movement along a straight line of grid places, numbered from 0 to the range. Structures may only stop on the grid, where
 * they become blocks again, and they stop in front of obstacles.
 */
public final class LinearTravel {
	/** Tells whether the way from one place to the next is free. */
	@FunctionalInterface
	public interface Track {
		/**
		 * @param place     place on the grid
		 * @param direction 1 for the next higher place, -1 for the next lower one
		 */
		boolean isFree(int place, int direction);
	}

	private static final double EPSILON = 1.0e-6;
	/** Speed in blocks per tick with which a structure without drive runs on to the next place. */
	private static final double COASTING_SPEED = 0.03;

	private double position;
	private int range;
	private double target = Double.NaN;
	private boolean coasting;
	private int direction = 1;

	public LinearTravel(int range) {
		this.range = range;
	}

	public double position() {
		return position;
	}

	/** Changes the position from outside, for example when a platform is found further down. */
	public void setPosition(double position) {
		this.position = position;
	}

	public int range() {
		return range;
	}

	public void setRange(int range) {
		this.range = range;
	}

	/** Place to go to regardless of all other wishes, or NaN. */
	public double target() {
		return coasting ? Double.NaN : target;
	}

	public void setTarget(double target) {
		this.target = Double.isNaN(target) ? target : Math.clamp(target, 0.0, range);
		coasting = false;
	}

	/** Whether there is anything to do for a structure that rests on the grid. */
	public boolean wantsToMove(double speed, int wish) {
		if (speed < EPSILON) {
			return false;
		}

		if (hasTarget()) {
			return Math.abs(target - position) > EPSILON;
		}

		return wish > 0 && position < range - EPSILON || wish < 0 && position > EPSILON;
	}

	private boolean hasTarget() {
		return !Double.isNaN(target);
	}

	/**
	 * Moves the structure by one tick.
	 *
	 * @param speed available speed in blocks per tick, never negative
	 * @param wish  1 to go away from the mover, -1 to come back, 0 to stop
	 * @return whether the structure has arrived on the grid and can be turned back into blocks
	 */
	public boolean advance(double speed, int wish, Track track) {
		boolean driven = speed > EPSILON && wish != 0;

		if (coasting && driven) {
			target = Double.NaN;
			coasting = false;
		} else if (!hasTarget() && !driven) {
			target = direction > 0 ? Math.ceil(position - EPSILON) : Math.floor(position + EPSILON);
			coasting = true;
		}

		double goal;

		if (hasTarget()) {
			double left = target - position;
			double step = Math.min(Math.abs(left), coasting ? Math.max(speed, COASTING_SPEED) : speed);
			goal = position + Math.copySign(step, left);
		} else {
			goal = Math.clamp(position + wish * speed, 0.0, Math.max(range, position));
		}

		if (goal != position) {
			direction = goal > position ? 1 : -1;
		}

		double reached = reach(goal, track);
		boolean blocked = Math.abs(reached - goal) > EPSILON;
		boolean atTarget = hasTarget() && Math.abs(target - reached) < EPSILON;
		boolean atEnd = !hasTarget() && (direction > 0 ? reached >= range - EPSILON : reached <= EPSILON);
		position = reached;

		if (Math.abs(position - Math.rint(position)) < EPSILON && (blocked || atTarget || atEnd)) {
			position = Math.rint(position);
			target = Double.NaN;
			coasting = false;
			return true;
		}

		return false;
	}

	/** Goes as far towards the goal as the track allows. */
	private double reach(double goal, Track track) {
		int place = (int) (direction > 0 ? Math.ceil(position - EPSILON) : Math.floor(position + EPSILON));

		while (direction * (goal - place) > EPSILON) {
			if (!track.isFree(place, direction)) {
				return place;
			}

			place += direction;
		}

		return goal;
	}

	public int direction() {
		return direction;
	}

	/** Restores a saved state. */
	public void restore(double position, int range, double target, int direction) {
		this.position = position;
		this.range = range;
		this.target = target;
		this.direction = direction;
		coasting = false;
	}
}

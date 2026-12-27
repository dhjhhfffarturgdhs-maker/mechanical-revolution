package dev.mechanicalrevolution.logistics;

/**
 * Finds out how hard something has to be thrown to come down at a certain distance after a certain time, with the same steps
 * the game uses for things in the air.
 *
 * @param gravity  speed gained downwards per tick in blocks
 * @param sideways share of the horizontal speed that is left after a tick
 * @param start    the same for the very first tick, in which the ground may still hold on to its victim
 * @param upright  share of the vertical speed that is left after a tick
 * @param early    whether gravity pulls before the step instead of after it
 */
public record Trajectory(double gravity, double sideways, double start, double upright, boolean early) {
	/** Dropped items. */
	public static final Trajectory ITEM = new Trajectory(0.04, 0.98, 0.98, 0.98, true);
	/** Animals and monsters. The air slows them down much more sideways. */
	public static final Trajectory CREATURE = new Trajectory(0.08, 0.91, 0.91, 0.98, false);
	/** Players move on their own computer, which still believes that they stand on the plate when they are thrown. */
	public static final Trajectory PLAYER = new Trajectory(0.08, 0.91, 0.91 * 0.6, 0.98, false);

	/** Speed in blocks per tick. */
	public record Throw(double forward, double up) {
	}

	/** Place in blocks after some time, seen from where the throw began. */
	record Place(double distance, double height) {
	}

	Place after(int ticks, double forward, double up) {
		return after(ticks, forward, up, gravity);
	}

	private Place after(int ticks, double forward, double up, double pull) {
		double x = 0;
		double y = 0;

		for (int tick = 0; tick < ticks; tick++) {
			up -= early ? pull : 0;
			x += forward;
			y += up;
			forward *= tick == 0 ? start : sideways;
			up = (up - (early ? 0 : pull)) * upright;
		}

		return new Place(x, y);
	}

	/** The throw that is back at the height it started from after the given time and has covered the distance by then. */
	public Throw to(double distance, int ticks) {
		// Everything grows evenly with the speed, so two trial throws are enough.
		Place unit = after(ticks, 1, 1, 0);
		double sunk = after(ticks, 0, 0, gravity).height;
		return new Throw(distance / unit.distance, -sunk / unit.height);
	}
}

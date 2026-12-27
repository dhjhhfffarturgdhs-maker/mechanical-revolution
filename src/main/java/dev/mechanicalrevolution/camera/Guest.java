package dev.mechanicalrevolution.camera;

/** Something that does not belong to the grid of the world: a creature or a structure that moves. */
public interface Guest {
	/** What a ray has met. */
	final class Meeting {
		double distance;
		int color;
		float shade;
		float glow;
	}

	/**
	 * Follows a ray to this guest.
	 *
	 * @param limit   only things nearer than this count
	 * @param meeting gets the result
	 * @return whether the ray has met something
	 */
	boolean meet(double ox, double oy, double oz, double dx, double dy, double dz, double limit, Meeting meeting);

	/** Light around it, like in {@link Scenery#light}. */
	int light();

	/** Whether it is alive, which makes it easy to find for cameras with night vision. */
	default boolean isWarm() {
		return false;
	}
}

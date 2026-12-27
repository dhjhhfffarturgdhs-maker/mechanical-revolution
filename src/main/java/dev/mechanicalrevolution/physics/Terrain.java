package dev.mechanicalrevolution.physics;

/** Lets the simulation feel the ground without knowing about blocks. */
@FunctionalInterface
public interface Terrain {
	/** No ground anywhere. */
	Terrain NONE = (x, y, z) -> Double.NEGATIVE_INFINITY;

	/**
	 * Height of the solid surface at or below a point. When the point is inside something solid, this is the top
	 * of that obstacle. Returns negative infinity when there is no ground.
	 */
	double surfaceHeight(double x, double y, double z);

	/**
	 * Lower side of the solid thing a point is in, for example of a ceiling. Returns positive infinity when the point is in the
	 * open, and negative infinity when the solid ground goes on below.
	 */
	default double underside(double x, double y, double z) {
		return y < surfaceHeight(x, y, z) ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
	}

	/** Height of the water surface when a point is under water, otherwise negative infinity. */
	default double waterHeight(double x, double y, double z) {
		return Double.NEGATIVE_INFINITY;
	}

	/** An endless plain. */
	static Terrain flat(double height) {
		return (x, y, z) -> height;
	}
}

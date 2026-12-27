package dev.mechanicalrevolution.power;

/**
 * The line of a wire that hangs between two points. Lengths are in blocks.
 *
 * @param x way from the first to the second end
 */
public record WireCurve(double x, double y, double z) {
	public static final double LONGEST = 32;
	/** Blocks that can be spanned with one piece of wire. */
	private static final double BLOCKS_PER_PIECE = 4;
	private static final double LARGEST_SAG = 1.8;

	/** A point of the wire, measured from its first end. */
	public record Point(double x, double y, double z) {
	}

	public double distance() {
		return Math.sqrt(x * x + y * y + z * z);
	}

	/** How far the middle hangs below the straight line. Long wires sag more than short ones. */
	public double sag() {
		double distance = distance();
		return Math.min(LARGEST_SAG, 0.02 * distance + 0.0016 * distance * distance);
	}

	/** @param share place on the wire, 0 at the first and 1 at the second end */
	public Point point(double share) {
		return new Point(x * share, y * share - 4 * sag() * share * (1 - share), z * share);
	}

	/** Number of straight parts from which the curve can be drawn without visible corners. */
	public int parts() {
		return Math.clamp((int) Math.ceil(distance() / 2) + 2, 4, 16);
	}

	/** Pieces of wire that are needed for a distance. */
	public static int cost(double distance) {
		return Math.max(1, (int) Math.ceil(distance / BLOCKS_PER_PIECE - 1.0e-9));
	}
}

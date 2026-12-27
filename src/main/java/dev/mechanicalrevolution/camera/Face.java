package dev.mechanicalrevolution.camera;

/** A flat rectangle somewhere in or around a block, with a picture on its front. Behind it is nothing to see. */
public final class Face {
	private static final double SAME = 1.0e-9;

	private final double x;
	private final double y;
	private final double z;
	private final double ax;
	private final double ay;
	private final double az;
	private final double bx;
	private final double by;
	private final double bz;
	private final double perWidth;
	private final double perHeight;
	private final double nx;
	private final double ny;
	private final double nz;
	private final float[] places;
	private final Raster raster;
	private final int tint;
	private final float shade;
	private final float glow;

	/**
	 * @param corners four corners in blocks, counterclockwise when seen from the front: x, y and z of each
	 * @param places  the place of every corner in the picture, from 0 to 1: s and t of each
	 * @param tint    colour by which the picture is multiplied
	 * @param shaded  whether its brightness depends on its direction, so that edges can be seen
	 * @param glow    brightness it always has, from 0 to 1
	 */
	public Face(double[] corners, float[] places, Raster raster, int tint, boolean shaded, float glow) {
		x = corners[0];
		y = corners[1];
		z = corners[2];
		ax = corners[3] - x;
		ay = corners[4] - y;
		az = corners[5] - z;
		bx = corners[9] - x;
		by = corners[10] - y;
		bz = corners[11] - z;
		perWidth = 1 / Math.max(SAME, ax * ax + ay * ay + az * az);
		perHeight = 1 / Math.max(SAME, bx * bx + by * by + bz * bz);
		double cx = ay * bz - az * by;
		double cy = az * bx - ax * bz;
		double cz = ax * by - ay * bx;
		double length = Math.max(SAME, Math.sqrt(cx * cx + cy * cy + cz * cz));
		nx = cx / length;
		ny = cy / length;
		nz = cz / length;
		this.places = places.clone();
		this.raster = raster;
		this.tint = tint;
		this.glow = glow;
		// The same brightness that the game gives to the six sides of a block.
		shade = shaded ? (float) (0.7 + (ny > 0 ? 0.3 : -0.2) * ny * ny - 0.1 * nx * nx + 0.1 * nz * nz) : 1;
	}

	/** One side of a box, with the whole picture on it. Sides are numbered like in the game: down, up, north, south, west, east. */
	public static Face side(int side, double[] box, Raster raster, int tint, float glow) {
		return new Face(corners(side, box), new float[] {0, 0, 0, 1, 1, 1, 1, 0}, raster, tint, true, glow);
	}

	/** One side of a box that has turned around an axle from west to east. */
	static Face turnedSide(int side, double[] box, Raster raster, double axleY, double axleZ, double angle) {
		double[] corners = corners(side, box);

		for (int corner = 0; corner < 4; corner++) {
			double y = corners[3 * corner + 1] - axleY;
			double z = corners[3 * corner + 2] - axleZ;
			corners[3 * corner + 1] = axleY + y * Math.cos(angle) - z * Math.sin(angle);
			corners[3 * corner + 2] = axleZ + y * Math.sin(angle) + z * Math.cos(angle);
		}

		return new Face(corners, new float[] {0, 0, 0, 1, 1, 1, 1, 0}, raster, -1, true, 0);
	}

	/** Upper left, lower left, lower right and upper right corner, as the picture is seen from outside. */
	private static double[] corners(int side, double[] box) {
		double x0 = box[0];
		double y0 = box[1];
		double z0 = box[2];
		double x1 = box[3];
		double y1 = box[4];
		double z1 = box[5];
		return switch (side) {
			case 0 -> new double[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1};
			case 1 -> new double[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
			case 2 -> new double[] {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0};
			case 3 -> new double[] {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1};
			case 4 -> new double[] {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1};
			default -> new double[] {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0};
		};
	}

	/** Distance along a ray to the front of the rectangle, or -1. Everything is measured from the corner of the block. */
	double distance(double ox, double oy, double oz, double dx, double dy, double dz) {
		double slope = dx * nx + dy * ny + dz * nz;

		if (slope > -SAME) {
			return -1;
		}

		double t = ((x - ox) * nx + (y - oy) * ny + (z - oz) * nz) / slope;
		double wx = ox + t * dx - x;
		double wy = oy + t * dy - y;
		double wz = oz + t * dz - z;
		double a = (wx * ax + wy * ay + wz * az) * perWidth;
		double b = (wx * bx + wy * by + wz * bz) * perHeight;
		return a < -SAME || a > 1 + SAME || b < -SAME || b > 1 + SAME ? -1 : t;
	}

	/** The colour at a point on the rectangle, with its opacity. */
	int color(double px, double py, double pz) {
		double wx = px - x;
		double wy = py - y;
		double wz = pz - z;
		double a = (wx * ax + wy * ay + wz * az) * perWidth;
		double b = (wx * bx + wy * by + wz * bz) * perHeight;
		int dot = raster.at(places[0] + a * (places[2] - places[0]) + b * (places[6] - places[0]),
				places[1] + a * (places[3] - places[1]) + b * (places[7] - places[1]));
		return tint == -1 ? dot : dot & 0xFF000000 | multiply(dot, tint, 16) | multiply(dot, tint, 8) | multiply(dot, tint, 0);
	}

	private static int multiply(int first, int second, int shift) {
		return (first >> shift & 0xFF) * (second >> shift & 0xFF) / 255 << shift;
	}

	float shade() {
		return shade;
	}

	float glow() {
		return glow;
	}
}

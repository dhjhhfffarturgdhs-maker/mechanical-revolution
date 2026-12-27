package dev.mechanicalrevolution.camera;

import java.util.List;

/** What a block looks like for a camera. */
public final class Body {
	private static final int SIDES = 6;
	private static final double[] WHOLE = {0, 0, 0, 1, 1, 1};

	private final Face[] faces;
	private final Face[][] sides;
	private final int liquid;

	private Body(List<Face> faces, Face[][] sides, int liquid) {
		this.faces = faces.toArray(Face[]::new);
		this.sides = sides;
		this.liquid = liquid;
	}

	/** Anything that is not a closed cube. */
	public static Body of(List<Face> faces) {
		return new Body(faces, null, 0);
	}

	/**
	 * A cube through which nothing can be seen.
	 *
	 * @param sides the pictures of all six sides, those on top last
	 */
	public static Body cube(List<List<Face>> sides) {
		Face[][] sorted = new Face[SIDES][];

		for (int side = 0; side < SIDES; side++) {
			sorted[side] = sides.get(side).toArray(Face[]::new);
		}

		return new Body(List.of(), sorted, 0);
	}

	/** A cube with the same picture on all sides. */
	public static Body cube(Raster raster, float glow) {
		return cube(java.util.stream.IntStream.range(0, SIDES).mapToObj(side -> List.of(Face.side(side, WHOLE, raster, -1, glow))).toList());
	}

	/** Something that gets darker the deeper one looks into it. */
	public static Body liquid(int color) {
		return new Body(List.of(), null, color | 0xFF000000);
	}

	boolean isCube() {
		return sides != null;
	}

	boolean isLiquid() {
		return liquid != 0;
	}

	int liquidColor() {
		return liquid;
	}

	Face[] faces() {
		return faces;
	}

	Face[] side(int side) {
		return sides[side];
	}
}

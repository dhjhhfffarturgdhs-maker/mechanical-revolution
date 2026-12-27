package dev.mechanicalrevolution.camera;

/**
 * A picture made of dots.
 *
 * @param pixels colours row by row, with their opacity in the highest eight bits
 */
public record Raster(int width, int height, int[] pixels) {
	public Raster {
		if (pixels.length != width * height || pixels.length == 0) {
			throw new IllegalArgumentException("Wrong number of dots: " + pixels.length);
		}
	}

	/** A single colour. */
	public static Raster of(int color) {
		return new Raster(1, 1, new int[] {color});
	}

	/** The dot at a place between 0 and 1, measured from the upper left corner. */
	int at(double s, double t) {
		int column = Math.clamp((int) (s * width), 0, width - 1);
		int row = Math.clamp((int) (t * height), 0, height - 1);
		return pixels[row * width + column];
	}

	/** Whether there is a dot through which something behind can be seen. */
	boolean hasHoles() {
		for (int pixel : pixels) {
			if (pixel >>> 24 != 0xFF) {
				return true;
			}
		}

		return false;
	}
}

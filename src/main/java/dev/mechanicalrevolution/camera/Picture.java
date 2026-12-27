package dev.mechanicalrevolution.camera;

import java.util.List;

/**
 * What a camera sees. The picture is taken line by line, so that it never costs much time at once, and developed when it is
 * complete: a camera adapts to the light, sees in green at night and prints the time into the corner.
 */
public final class Picture {
	/** Below the first brightness the camera switches to night vision, above the second one it switches back. */
	private static final double DARK = 0.085;
	private static final double BRIGHT = 0.12;
	/** Average brightness that the camera tries to reach. */
	private static final double WANTED = 0.42;
	private static final double STRONGEST = 2.2;
	private static final int DIGIT_WIDTH = 3;
	private static final int DIGIT_HEIGHT = 5;
	/** Five rows of three dots for every digit, and a colon at the end. */
	private static final int[] DIGITS = {0b111_101_101_101_111, 0b010_110_010_010_111, 0b111_001_111_100_111, 0b111_001_111_001_111, 0b101_101_111_001_001,
			0b111_100_111_001_111, 0b111_100_111_101_111, 0b111_001_010_010_010, 0b111_101_111_101_111, 0b111_101_111_001_111, 0b000_010_000_010_000};
	private static final int COLON = 10;

	private final int width;
	private final int height;
	private final float[] light;
	private final int[] pixels;
	private int line = -1;
	private boolean nightVision;
	private long frames;
	private double natural;
	private RayTracer tracer;
	private CameraPose pose;
	private double x;
	private double y;
	private double z;

	public Picture(int width, int height) {
		this.width = width;
		this.height = height;
		light = new float[3 * width * height];
		pixels = new int[width * height];
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	/** The last complete picture, row by row, with full opacity. */
	public int[] pixels() {
		return pixels;
	}

	/** Whether the last picture was taken at night. */
	public boolean hasNightVision() {
		return nightVision;
	}

	/** Whether a picture has been started but not finished. */
	public boolean isTaking() {
		return line >= 0;
	}

	/** Starts a new picture from a point in the world. */
	public void begin(Scenery world, Ambience ambience, List<? extends Guest> guests, CameraPose newPose, double fromX, double fromY, double fromZ) {
		tracer = new RayTracer(world, ambience, guests, nightVision);
		pose = newPose;
		x = fromX;
		y = fromY;
		z = fromZ;
		line = 0;
		natural = 0;
	}

	/**
	 * Takes the next line.
	 *
	 * @param minutes time of the day that is printed into the corner
	 * @return whether the picture is complete now
	 */
	public boolean takeLine(int minutes) {
		double[] axes = pose.axes();
		double spread = pose.spread();
		double up = spread * (height - 1 - 2 * line) / width;
		int index = 3 * width * line;

		for (int column = 0; column < width; column++) {
			double right = spread * (2 * column + 1 - width) / width;
			double dx = axes[6] + right * axes[0] + up * axes[3];
			double dy = axes[7] + right * axes[1] + up * axes[4];
			double dz = axes[8] + right * axes[2] + up * axes[5];
			double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
			float[] color = tracer.trace(x, y, z, dx / length, dy / length, dz / length);
			light[index++] = color[0];
			light[index++] = color[1];
			light[index++] = color[2];
			natural += Math.min(1, color[RayTracer.NATURAL]);
		}

		if (++line < height) {
			return false;
		}

		line = -1;
		tracer = null;
		develop();
		print(minutes);
		frames++;
		return true;
	}

	private void develop() {
		double sum = 0;

		for (int i = 0; i < light.length; i += 3) {
			sum += Math.min(1, RayTracer.brightness(light[i], light[i + 1], light[i + 2]));
		}

		double average = sum / (width * height);
		double gain = Math.clamp(WANTED / Math.max(average, 1.0e-4), 0.85, STRONGEST);
		double strength = Math.clamp(0.2 / Math.max(average, 1.0e-4), 1.0, 6.0);
		boolean green = nightVision;

		for (int row = 0; row < height; row++) {
			for (int column = 0; column < width; column++) {
				int index = row * width + column;
				double right = 2.0 * column / width - 1;
				double down = 2.0 * row / height - 1;
				double edge = 1 - 0.16 * (right * right + down * down);
				double factor = gain * edge * (row % 2 == 0 ? 1 : 0.955);
				float red = light[3 * index];
				float lime = light[3 * index + 1];
				float blue = light[3 * index + 2];

				if (green) {
					double grey = Math.pow(strength * RayTracer.brightness(red, lime, blue), 0.75) * edge + 0.05 * grain(index);
					pixels[index] = pack(grey * 0.42, grey, grey * 0.5);
				} else {
					double noise = 0.018 * grain(index);
					pixels[index] = pack(red * factor + noise, lime * factor + noise, blue * factor + noise);
				}
			}
		}

		double brightness = natural / (width * height);
		nightVision = nightVision ? brightness < BRIGHT : brightness < DARK;
	}

	/** Noise between -0.5 and 0.5 that is different in every picture. */
	private double grain(int index) {
		long value = (index + 1) * 0x9E3779B97F4A7C15L ^ frames * 0xC2B2AE3D27D4EB4FL;
		value = (value ^ value >>> 29) * 0xBF58476D1CE4E5B9L;
		return (value >>> 40 & 0xFFFF) / 65535.0 - 0.5;
	}

	private static int pack(double red, double green, double blue) {
		return 0xFF000000 | channel(red) << 16 | channel(green) << 8 | channel(blue);
	}

	private static int channel(double value) {
		return (int) (255 * Math.clamp(value, 0.0, 1.0));
	}

	/** Prints the time and a red dot that blinks as long as pictures arrive. */
	private void print(int minutes) {
		int unit = Math.max(1, height / 72);
		int hour = Math.floorMod(minutes / 60, 24);
		int minute = Math.floorMod(minutes, 60);
		int[] text = {hour / 10, hour % 10, COLON, minute / 10, minute % 10};
		int left = width - unit * ((DIGIT_WIDTH + 1) * text.length + 3);
		int top = height - unit * (DIGIT_HEIGHT + 3);

		for (int place = 0; place < text.length; place++) {
			for (int dot = 0; dot < DIGIT_WIDTH * DIGIT_HEIGHT; dot++) {
				if ((DIGITS[text[place]] >> DIGIT_WIDTH * DIGIT_HEIGHT - 1 - dot & 1) != 0) {
					stamp(left + unit * (place * (DIGIT_WIDTH + 1) + dot % DIGIT_WIDTH), top + unit * (dot / DIGIT_WIDTH), unit, 0xFFF2F2E8);
				}
			}
		}

		if (frames % 4 < 2) {
			stamp(3 * unit, 3 * unit, 3 * unit, 0xFFE03A2C);
		}
	}

	private void stamp(int left, int top, int size, int color) {
		for (int row = top; row < top + size; row++) {
			for (int column = left; column < left + size; column++) {
				if (row >= 0 && row < height && column >= 0 && column < width) {
					pixels[row * width + column] = color;
				}
			}
		}
	}
}

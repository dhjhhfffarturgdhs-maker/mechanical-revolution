package dev.mechanicalrevolution.camera;

import dev.mechanicalrevolution.power.Sunlight;

/** Colour of the sky and of the light at some time. Colours are numbers from 0 to 1 for red, green and blue. */
public final class Ambience {
	/** Half the size of sun and moon at a distance of one block. */
	private static final double SUN = 0.14;
	private static final double MOON = 0.1;
	private static final double STARS = 110;

	private final double sunX;
	private final double sunY;
	private final double day;
	private final double dusk;
	private final double clouds;
	private final float[] fixed;
	private final float[] skyLight = new float[3];

	private Ambience(double angle, double rain, float[] fixed) {
		sunX = -Math.sin(angle);
		sunY = Math.cos(angle);
		day = Math.clamp(sunY * 2.2 + 0.45, 0.0, 1.0);
		dusk = Math.clamp(1 - Math.abs(sunY - 0.04) / 0.32, 0.0, 1.0);
		clouds = Math.clamp(rain, 0.0, 1.0);
		this.fixed = fixed;
		double strength = (0.16 + 0.84 * day) * (1 - 0.35 * clouds);
		skyLight[0] = (float) (strength * (0.62 + 0.38 * day));
		skyLight[1] = (float) (strength * (0.7 + 0.3 * day));
		skyLight[2] = (float) strength;
	}

	/** A world with a sun. */
	public static Ambience at(long dayTime, double rain) {
		return new Ambience(Sunlight.angle(dayTime), rain, null);
	}

	/** A world that has the same colour in all directions at any time. */
	public static Ambience without(float red, float green, float blue) {
		return new Ambience(Math.PI, 0, new float[] {red, green, blue});
	}

	/** Colour of white things in the light of the sky. */
	float[] skyLight() {
		return skyLight;
	}

	private static double mix(double first, double second, double share) {
		return first + (second - first) * share;
	}

	/**
	 * Adds a part of the colour that is seen in a direction.
	 *
	 * @param clear whether sun, moon and stars can be seen
	 */
	void addSky(double dx, double dy, double dz, boolean clear, double share, float[] color) {
		if (fixed != null) {
			add((float) (share * fixed[0]), (float) (share * fixed[1]), (float) (share * fixed[2]), color);
			return;
		}

		double height = Math.sqrt(Math.clamp(dy, 0.0, 1.0));
		double red = mix(0.03, 0.74, day) + height * (mix(0.008, 0.42, day) - mix(0.03, 0.74, day));
		double green = mix(0.04, 0.85, day) + height * (mix(0.012, 0.62, day) - mix(0.04, 0.85, day));
		double blue = mix(0.09, 1.0, day) + height * (mix(0.035, 0.98, day) - mix(0.09, 1.0, day));
		// The glow of the horizon below a low sun.
		double warm = dusk * (1 - clouds) * Math.clamp(dx * Math.signum(sunX) * 0.6 + 0.5, 0.0, 1.0) * Math.clamp(1 - 2.2 * Math.abs(dy - 0.05), 0.0, 1.0);
		red = mix(red, 0.98, 0.75 * warm);
		green = mix(green, 0.52, 0.75 * warm);
		blue = mix(blue, 0.25, 0.75 * warm);
		double grey = mix(0.05, 0.55, day);
		red = mix(red, grey, 0.85 * clouds);
		green = mix(green, grey * 1.04, 0.85 * clouds);
		blue = mix(blue, grey * 1.1, 0.85 * clouds);

		if (clear && dy > -0.05 && clouds < 0.5) {
			double light = heavens(dx, dy, dz);
			red = Math.max(red, light);
			green = Math.max(green, light * 0.98);
			blue = Math.max(blue, light * 0.86);
		}

		add((float) (share * red), (float) (share * green), (float) (share * blue), color);
	}

	private static void add(float red, float green, float blue, float[] color) {
		color[0] += red;
		color[1] += green;
		color[2] += blue;
		color[RayTracer.NATURAL] += RayTracer.brightness(red, green, blue);
	}

	/** Brightness of sun, moon and stars in a direction. */
	private double heavens(double dx, double dy, double dz) {
		double forward = dx * sunX + dy * sunY;
		double across = dx * sunY - dy * sunX;
		double size = forward > 0 ? SUN : MOON;
		double depth = Math.abs(forward);

		if (Math.abs(across) < size * depth && Math.abs(dz) < size * depth) {
			return forward > 0 ? 1 : 0.9;
		}

		if (day > 0.3) {
			return 0;
		}

		// The stars turn together with the moon.
		long cell = Math.round(across * STARS) * 73_856_093L ^ Math.round(dz * STARS) * 19_349_663L ^ Math.round(forward * STARS) * 83_492_791L;
		cell = (cell ^ cell >>> 15) * 0x9E3779B97F4A7C15L;
		return (cell >>> 40 & 0x1FF) == 7 ? (0.35 + (cell >>> 50 & 0xF) / 24.0) * (1 - day / 0.3) : 0;
	}
}

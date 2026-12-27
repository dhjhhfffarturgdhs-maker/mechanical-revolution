package dev.mechanicalrevolution.physics;

/** Air and gravity, scaled so that altitude matters within the height of a Minecraft world. */
public final class Atmosphere {
	public static final double GRAVITY = 9.81;
	public static final double SEA_LEVEL_DENSITY = 1.225;
	private static final double SEA_LEVEL = 63.0;
	/** Height in blocks over which the air thins out by a factor of e. */
	private static final double SCALE_HEIGHT = 1100.0;

	private Atmosphere() {
	}

	/** Air density in kg/m³ at a height in blocks. */
	public static double density(double y) {
		return SEA_LEVEL_DENSITY * densityRatio(y);
	}

	/** Air density compared with sea level. */
	public static double densityRatio(double y) {
		return Math.exp(-Math.clamp(y - SEA_LEVEL, -130.0, 3000.0) / SCALE_HEIGHT);
	}
}

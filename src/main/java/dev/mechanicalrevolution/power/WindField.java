package dev.mechanicalrevolution.power;

/**
 * The wind of a world: calm spells, windy days and gusts, stronger high up and in bad weather.
 *
 * <p>The wind is a pure function of the world seed and the time. Server and clients therefore agree on it
 * without sending a single packet, and it costs nothing while nobody asks.
 */
public final class WindField {
	private static final double MEAN_SPEED = 6.0;
	private static final double WEATHER_PERIOD_TICKS = 6000.0;
	private static final double GUST_PERIOD_TICKS = 90.0;
	private static final double DIRECTION_PERIOD_TICKS = 9000.0;
	private static final double SEA_LEVEL = 63.0;
	/** Exponent of the wind profile over open land. */
	private static final double SHEAR = 0.16;

	private final long seed;

	public WindField(long seed) {
		this.seed = seed;
	}

	/** Weather that influences the wind. */
	public enum Weather {
		CLEAR(1.0),
		RAIN(1.35),
		THUNDER(1.9);

		private final double factor;

		Weather(double factor) {
			this.factor = factor;
		}
	}

	/**
	 * Wind speed in m/s.
	 *
	 * @param time    world time in ticks, with a fraction for smooth animation
	 * @param y       height in blocks
	 * @param weather current weather
	 */
	public double speed(double time, double y, Weather weather) {
		double trend = noise(time / WEATHER_PERIOD_TICKS, 0x1DL);
		double gust = noise(time / GUST_PERIOD_TICKS, 0x2FL) - 0.5;
		double base = MEAN_SPEED * (0.35 + 1.3 * trend) * (1.0 + 0.35 * gust);
		double height = Math.clamp(y - SEA_LEVEL, 4.0, 260.0);
		return base * weather.factor * Math.pow(height / 10.0, SHEAR);
	}

	/** Direction the wind blows towards, in radians around the vertical axis. */
	public double direction(double time) {
		return 2.0 * Math.PI * 1.5 * noise(time / DIRECTION_PERIOD_TICKS, 0x3BL);
	}

	/** Smooth noise between 0 and 1 with one random value per unit of {@code x}. */
	private double noise(double x, long channel) {
		long cell = (long) Math.floor(x);
		double t = x - cell;
		double blend = t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
		double from = random(cell, channel);
		return from + (random(cell + 1, channel) - from) * blend;
	}

	private double random(long cell, long channel) {
		long hash = seed ^ (cell * 0x9E3779B97F4A7C15L) ^ (channel * 0xD1B54A32D192ED03L);
		hash = (hash ^ (hash >>> 30)) * 0xBF58476D1CE4E5B9L;
		hash = (hash ^ (hash >>> 27)) * 0x94D049BB133111EBL;
		return ((hash ^ (hash >>> 31)) >>> 11) * 0x1.0p-53;
	}
}

package dev.mechanicalrevolution.power;

/** Where the sun stands and how much of its light solar cells can use. All angles are in radians. */
public final class Sunlight {
	private static final double FULL_TURN = 2 * Math.PI;
	private static final double DAY = 24_000;
	/** Time of the day at which the sun stands highest. */
	private static final double NOON = 0.25;
	/** How quickly the light gets weaker on its long way through the air when the sun is low. */
	private static final double HAZE = 0.1;
	private static final double RAIN_LOSS = 0.7;
	private static final double THUNDER_LOSS = 0.2;
	/** What comes in from the side when something is above the cells. */
	private static final double SHADE = 0.25;
	/** By how much the light of the sky is weaker at night, and which share of the daylight clouds take away. */
	private static final double NIGHT = 11;
	private static final double CLOUD_SHADE = 5.0 / 16;
	/** Furthest tilt of a panel that follows the sun. */
	public static final double GREATEST_TILT = Math.toRadians(65);

	private Sunlight() {
	}

	/** Angle between the sun and the zenith: 0 at noon, positive in the evening, negative in the morning. */
	public static double angle(long dayTime) {
		double day = dayTime / DAY - NOON;
		day -= Math.floor(day);
		// The game lets the sun move a little faster at sunrise and sunset.
		double time = (day * 2 + 0.5 - Math.cos(day * Math.PI) / 2) / 3;
		return FULL_TURN * (time > 0.5 ? time - 1 : time);
	}

	/**
	 * What solar cells deliver compared with their full power.
	 *
	 * @param tilt    how far they lean towards the evening sun
	 * @param sky     brightness of the sky above them, from 0 to 1
	 * @param rain    strength of the rain, from 0 to 1
	 * @param thunder strength of a thunderstorm, from 0 to 1
	 */
	public static double yield(long dayTime, double tilt, double sky, double rain, double thunder) {
		double angle = angle(dayTime);
		double height = Math.cos(angle);

		if (height <= 0) {
			return 0;
		}

		double strength = height * (1 + HAZE) / (height + HAZE);
		double clouds = 1 - RAIN_LOSS * rain - THUNDER_LOSS * thunder;
		double open = sky >= 1 ? 1 : SHADE * sky;
		return Math.clamp(strength * Math.max(0, Math.cos(angle - tilt)) * clouds * open, 0.0, 1.0);
	}

	/**
	 * Light that comes from the sky, on the scale of the game. Below 8 it is dark enough for lamps.
	 *
	 * @param sky how well a place can be reached by the light of the sky, from 0 to 15
	 */
	public static double naturalLight(long dayTime, int sky, double rain, double thunder) {
		double height = 0.5 + 2 * Math.clamp(Math.cos(angle(dayTime)), -0.25, 0.25);
		double clouds = (1 - rain * CLOUD_SHADE) * (1 - thunder * CLOUD_SHADE);
		return Math.max(0, sky - NIGHT * (1 - height * clouds));
	}

	/** Tilt of a panel that follows the sun by day and slowly swings back to the east at night. */
	public static double trackerTilt(long dayTime) {
		double angle = angle(dayTime);

		if (Math.cos(angle) > 0) {
			return Math.clamp(angle, -GREATEST_TILT, GREATEST_TILT);
		}

		double night = ((angle < 0 ? angle + FULL_TURN : angle) - FULL_TURN / 4) / (FULL_TURN / 2);
		return GREATEST_TILT * (1 - 2 * night * night * (3 - 2 * night));
	}
}

package dev.dynamicnature.environment;

import dev.dynamicnature.util.Maths;

/** How strongly the wind pushes something. Shared by the server (animals, items) and the client (the own player). */
public final class WindPush {
    /** Below this speed nothing moves. Beaufort 7, "whole trees in motion". */
    public static final double NOTICEABLE = 13.0;

    private static final double STRENGTH = 0.00045;

    private WindPush() {}

    /**
     * Acceleration in blocks per tick, per tick.
     *
     * @param windSpeed metres per second including the gust
     * @param weight    1 is a person; items are light, cows are heavy
     */
    public static double acceleration(double windSpeed, double weight) {
        if (windSpeed <= NOTICEABLE) return 0.0;
        return Math.pow(windSpeed - NOTICEABLE, 1.2) * STRENGTH / Math.max(0.15, weight);
    }

    /** Rough weight of a body from its size in blocks, where a player has about 0.8. */
    public static double weight(double width, double height) {
        return Maths.clamp(width * width * height * 1.2, 0.2, 6.0);
    }
}

package dev.dynamicnature.weather;

/**
 * Makes the wind breathe. Gusts are computed from the time alone, so the server and all clients feel the same gust in
 * the same moment without a single network packet.
 */
public final class WindGusts {
    private WindGusts() {}

    /** A value that swings between about -1 (lull) and 1 (gust). */
    public static double swing(double seconds) {
        return 0.45 * Math.sin(seconds * 0.53)
                + 0.30 * Math.sin(seconds * 1.27 + 1.9)
                + 0.17 * Math.sin(seconds * 2.71 + 0.6)
                + 0.08 * Math.sin(seconds * 5.13 + 4.2);
    }

    /** What the wind speed is multiplied by, from about 0.7 to 1.35. */
    public static double factor(double seconds) {
        double swing = swing(seconds);
        return 1.0 + (swing > 0.0 ? 0.35 : 0.30) * swing;
    }
}

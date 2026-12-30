package dev.dynamicnature.storms;

/** Five strengths of a storm cell, from a harmless shower with thunder to a once-in-a-year monster. */
public enum StormTier {
    MINOR(0.35, 11.0, 0.55, 110.0, 170.0),
    MODERATE(0.55, 15.0, 0.68, 140.0, 220.0),
    STRONG(0.75, 20.0, 0.80, 170.0, 270.0),
    SEVERE(0.90, 27.0, 0.90, 200.0, 330.0),
    EXTREME(1.00, 38.0, 1.00, 260.0, 420.0);

    private static final StormTier[] VALUES = values();

    private final double thunder;
    private final double wind;
    private final double darkness;
    private final double minRadius;
    private final double maxRadius;

    StormTier(double thunder, double wind, double darkness, double minRadius, double maxRadius) {
        this.thunder = thunder;
        this.wind = wind;
        this.darkness = darkness;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
    }

    /** Lightning activity at the centre, 0 to 1. */
    public double thunder() {
        return thunder;
    }

    /** Wind at the centre in metres (blocks) per second. */
    public double wind() {
        return wind;
    }

    /** Darkness below the centre, 0 to 1. */
    public double darkness() {
        return darkness;
    }

    public double minRadius() {
        return minRadius;
    }

    public double maxRadius() {
        return maxRadius;
    }

    /** Picks the tier for a value from 0 (weakest) to 1 (strongest). */
    public static StormTier forStrength(double strength) {
        int index = (int) Math.floor(strength * VALUES.length);
        return VALUES[Math.max(0, Math.min(VALUES.length - 1, index))];
    }

    /** Never fails, even with a number from a damaged packet. */
    public static StormTier byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : MINOR;
    }
}

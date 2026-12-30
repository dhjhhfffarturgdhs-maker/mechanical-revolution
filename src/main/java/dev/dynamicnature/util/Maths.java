package dev.dynamicnature.util;

/**
 * Small maths helpers without any Minecraft class.
 *
 * <p>Everything the simulation computes goes through plain Java like this. That is why the seasons, the weather and
 * the tornado can be tested without starting the game.</p>
 */
public final class Maths {
    public static final double TWO_PI = Math.PI * 2.0;

    private Maths() {}

    public static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }

    public static double clamp01(double value) {
        return clamp(value, 0.0, 1.0);
    }

    /** Linear blend: {@code t = 0} gives {@code a}, {@code t = 1} gives {@code b}. */
    public static double lerp(double t, double a, double b) {
        return a + (b - a) * t;
    }

    /**
     * Soft step from 0 to 1 while {@code x} moves from {@code from} to {@code to}. The curve is flat at both ends, so
     * nothing starts or stops with a visible jerk. {@code from} may be larger than {@code to}.
     */
    public static double smooth(double from, double to, double x) {
        if (from == to) return x < from ? 0.0 : 1.0;
        double t = clamp01((x - from) / (to - from));
        return t * t * (3.0 - 2.0 * t);
    }

    /** The way back from {@link #smooth}: which {@code t} gives this value? */
    public static double inverseSmooth(double value) {
        return 0.5 - Math.sin(Math.asin(1.0 - 2.0 * clamp01(value)) / 3.0);
    }

    /** Moves {@code current} towards {@code target}, but at most by {@code maxStep}. */
    public static double approach(double current, double target, double maxStep) {
        double difference = target - current;
        if (Math.abs(difference) <= maxStep) return target;
        return current + Math.copySign(maxStep, difference);
    }

    /** Brings an angle in radians into the range from -PI to PI. */
    public static double wrapAngle(double angle) {
        double wrapped = angle % TWO_PI;
        if (wrapped >= Math.PI) wrapped -= TWO_PI;
        if (wrapped < -Math.PI) wrapped += TWO_PI;
        return wrapped;
    }

    /** Blends two angles in radians along the shorter way around the circle. */
    public static double lerpAngle(double t, double a, double b) {
        return wrapAngle(a + wrapAngle(b - a) * t);
    }

    /** Scrambles a number so that neighbouring inputs give unrelated outputs (the "splitmix64" mixer). */
    public static long mix(long seed) {
        long z = seed + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** A repeatable "random" number from 0 to 1 that depends only on the arguments. */
    public static double hash01(long seed, int x, int z) {
        long mixed = mix(seed ^ (x * 0x632BE59BD9B4E019L) ^ (z * 0x9E3779B97F4A7C15L));
        return (mixed >>> 11) * 0x1.0p-53;
    }

    /** Smooth two-dimensional noise from 0 to 1 with hills about one unit wide. */
    public static double noise(long seed, double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double tx = smooth(0.0, 1.0, x - x0);
        double tz = smooth(0.0, 1.0, z - z0);
        double near = lerp(tx, hash01(seed, x0, z0), hash01(seed, x0 + 1, z0));
        double far = lerp(tx, hash01(seed, x0, z0 + 1), hash01(seed, x0 + 1, z0 + 1));
        return lerp(tz, near, far);
    }
}

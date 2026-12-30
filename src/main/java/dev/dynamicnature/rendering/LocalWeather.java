package dev.dynamicnature.rendering;

import dev.dynamicnature.util.Maths;

/**
 * The weather as the player feels it at this moment, smoothed over time.
 *
 * <p>The simulation gives exact values, but a player who walks out of a storm or over a biome border would see them
 * jump. This class lets every value glide towards its target. It also remembers the previous tick, so that the picture
 * between two ticks can be blended ("partial tick").</p>
 */
public final class LocalWeather {
    /** The values that are tracked, each with the largest change per tick. */
    public enum Value {
        RAIN(0.02), SNOW(0.02), THUNDER(0.02), FOG(0.01), DARKNESS(0.012), DUST(0.01), STORM(0.015),
        WIND_X(0.25), WIND_Z(0.25), HEAT(0.01), DROUGHT(0.01),
        /** 1 under the open sky, 0 below a roof. */
        OUTDOORS(0.06),
        /** 1 on the surface, 0 deep in a cave. */
        SURFACE(0.03),
        /** How close a tornado is, 0 to 1. */
        TORNADO(0.03);

        private final double step;

        Value(double step) {
            this.step = step;
        }
    }

    private static final int COUNT = Value.values().length;

    private final double[] before = new double[COUNT];
    private final double[] now = new double[COUNT];
    private final double[] target = new double[COUNT];

    void aim(Value value, double newTarget) {
        target[value.ordinal()] = newTarget;
    }

    /** Lets all values glide one tick further. */
    void tick() {
        for (Value value : Value.values()) {
            int i = value.ordinal();
            before[i] = now[i];
            now[i] = Maths.approach(now[i], target[i], value.step);
        }
    }

    /** Jumps to the target without gliding. Used after joining a world. */
    void settle() {
        System.arraycopy(target, 0, now, 0, COUNT);
        System.arraycopy(target, 0, before, 0, COUNT);
    }

    void clear() {
        java.util.Arrays.fill(target, 0.0);
        settle();
    }

    public double get(Value value) {
        return now[value.ordinal()];
    }

    public double get(Value value, float partialTick) {
        int i = value.ordinal();
        return Maths.lerp(partialTick, before[i], now[i]);
    }

    /** Rain and snow together. */
    public double precipitation() {
        return precipitation(1.0F);
    }

    public double precipitation(float partialTick) {
        return Maths.clamp01(get(Value.RAIN, partialTick) + get(Value.SNOW, partialTick));
    }

    /** How much the clouds hide the sun, no matter whether something falls out of them. */
    double gloom() {
        return Math.max(precipitation(), Maths.smooth(0.30, 0.80, get(Value.DARKNESS)));
    }

    /** Wind in metres (blocks) per second. */
    public double windSpeed() {
        return Math.hypot(get(Value.WIND_X), get(Value.WIND_Z));
    }
}

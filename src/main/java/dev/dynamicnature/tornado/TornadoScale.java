package dev.dynamicnature.tornado;

import java.util.Locale;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * The size classes of tornadoes, named after the real Enhanced Fujita scale. Winds are close to the real ones, sizes
 * are smaller, because a real EF5 would be wider than most Minecraft render distances.
 */
public enum TornadoScale {
    EF0(2.5, 33.0, 72.0, 70, 130, 30.0, 0.35F),
    EF1(4.0, 43.0, 84.0, 90, 160, 28.0, 0.6F),
    EF2(6.0, 55.0, 96.0, 110, 190, 20.0, 2.0F),
    EF3(8.5, 67.0, 108.0, 130, 220, 12.0, 2.5F),
    EF4(12.0, 82.0, 120.0, 150, 250, 7.0, 3.0F),
    EF5(16.0, 98.0, 132.0, 170, 280, 3.0, 5.0F);

    private static final TornadoScale[] VALUES = values();

    private final double coreRadius;
    private final double maxWind;
    private final double height;
    private final int minSeconds;
    private final int maxSeconds;
    private final double weight;
    private final float breaksHardness;

    TornadoScale(double coreRadius, double maxWind, double height, int minSeconds, int maxSeconds, double weight, float breaksHardness) {
        this.coreRadius = coreRadius;
        this.maxWind = maxWind;
        this.height = height;
        this.minSeconds = minSeconds;
        this.maxSeconds = maxSeconds;
        this.weight = weight;
        this.breaksHardness = breaksHardness;
    }

    /** Distance from the centre to the ring of the strongest wind, in blocks, near the ground. */
    public double coreRadius() {
        return coreRadius;
    }

    /** Strongest wind in metres (blocks) per second. */
    public double maxWind() {
        return maxWind;
    }

    /** Height of the funnel in blocks. */
    public double height() {
        return height;
    }

    /** Blocks up to this hardness can be torn out. Dirt has 0.5, wood 2, stone 1.5 (but stone needs a tool and stays). */
    public float breaksHardness() {
        return breaksHardness;
    }

    public double lifetimeSeconds(RandomGenerator random) {
        return minSeconds + random.nextDouble() * (maxSeconds - minSeconds);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Draws a random class. Weak tornadoes are common, monsters are rare; strong storms shift the odds upwards.
     * In the strongest storm about one tornado in 25 is an EF5.
     */
    public static TornadoScale pick(RandomGenerator random, double stormStrength) {
        double total = 0.0;
        double[] weights = new double[VALUES.length];
        for (int i = 0; i < VALUES.length; i++) {
            weights[i] = VALUES[i].weight * Math.pow(0.55 + 0.55 * stormStrength, i);
            total += weights[i];
        }
        double ticket = random.nextDouble() * total;
        for (int i = 0; i < VALUES.length; i++) {
            ticket -= weights[i];
            if (ticket < 0.0) return VALUES[i];
        }
        return EF0;
    }

    public static Optional<TornadoScale> byId(String id) {
        for (TornadoScale scale : VALUES) {
            if (scale.id().equals(id)) return Optional.of(scale);
        }
        return Optional.empty();
    }

    /** Never fails, even with a number from a damaged file or packet. */
    public static TornadoScale byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : EF0;
    }
}

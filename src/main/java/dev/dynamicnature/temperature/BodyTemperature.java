package dev.dynamicnature.temperature;

import dev.dynamicnature.util.Maths;

/**
 * How cold or hot a player is, on a scale from -1 (freezing to death) over 0 (comfortable) to 1 (heat stroke).
 *
 * <p>The body reacts slowly. Running through a blizzard to the next house is fine, standing in it is not.</p>
 */
public final class BodyTemperature {
    /** Between these temperatures a player without armour feels well. */
    private static final double COMFORT_LOW = 6.0;
    private static final double COMFORT_HIGH = 31.0;

    /** Degrees beyond the comfort zone at which the body reaches the end of the scale. */
    private static final double COLD_RANGE = 26.0;
    private static final double HOT_RANGE = 17.0;

    /** Share of the difference that the body catches up per second. */
    private static final double DRIFT_PER_SECOND = 0.011;
    private static final double RECOVERY_PER_SECOND = 0.035;

    private BodyTemperature() {}

    /**
     * The value the body is heading for if nothing changes.
     *
     * @param feelsLike      temperature on the skin, see {@link TemperatureModel#feelsLike}
     * @param coldProtection degrees of additional cold the clothes can take
     * @param heatProtection degrees of additional heat the clothes can take; negative for thick winter clothes
     * @param wetness        0 (dry) to 1 (soaked)
     * @param difficulty     the setting: 0 switches the danger off, 1 is normal, 2 is harsh
     */
    public static double target(double feelsLike, double coldProtection, double heatProtection, double wetness, double difficulty) {
        // Wet clothes lose more than half of their warmth, but water helps against heat.
        double low = COMFORT_LOW - coldProtection * (1.0 - 0.6 * wetness) + 5.0 * wetness;
        double high = Math.max(COMFORT_HIGH + heatProtection + 7.0 * wetness, low + 8.0);
        if (feelsLike < low) return -Maths.clamp((low - feelsLike) / COLD_RANGE * difficulty, 0.0, 1.15);
        if (feelsLike > high) return Maths.clamp((feelsLike - high) / HOT_RANGE * difficulty, 0.0, 1.15);
        return 0.0;
    }

    /** Moves the body towards the target. Warming up at a fire works faster than cooling down. */
    public static double step(double body, double target, double seconds) {
        boolean recovering = Math.abs(target) < Math.abs(body) || Math.signum(target) != Math.signum(body) && body != 0.0;
        double rate = recovering ? RECOVERY_PER_SECOND : DRIFT_PER_SECOND;
        double next = body + (target - body) * (1.0 - Math.exp(-rate * seconds));
        // The last, tiny difference would take forever, so a small fixed step is added.
        next = Maths.approach(next, target, 0.0008 * seconds);
        return Maths.clamp(next, -1.0, 1.0);
    }

    public static Stage stage(double body) {
        double amount = Math.abs(body);
        if (amount < 0.30) return Stage.COMFORTABLE;
        if (body < 0.0) {
            if (amount < 0.55) return Stage.CHILLY;
            return amount < 0.85 ? Stage.COLD : Stage.FREEZING;
        }
        if (amount < 0.55) return Stage.WARM;
        return amount < 0.85 ? Stage.HOT : Stage.HEAT_STROKE;
    }

    /** The stages a player notices. Their effects are applied by {@link TemperatureSystem}. */
    public enum Stage {
        FREEZING(-3), COLD(-2), CHILLY(-1), COMFORTABLE(0), WARM(1), HOT(2), HEAT_STROKE(3);

        private final int level;

        Stage(int level) {
            this.level = level;
        }

        /** Negative is cold, positive is hot. */
        public int level() {
            return level;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public String translationKey() {
            return "temperature.dynamicnature.stage." + id();
        }
    }
}

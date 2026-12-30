package dev.dynamicnature.weather;

import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.util.Maths;
import java.util.EnumMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Decides which weather may follow which, and how likely each candidate is.
 *
 * <p>This happens in two steps:</p>
 * <ol>
 *   <li>{@link #STEPS} is a map of roads. It only allows believable steps, so a tornado never appears out of a blue
 *       sky: it needs rain, then a thunderstorm, then a severe thunderstorm first.</li>
 *   <li>{@link #climate} asks how well a candidate fits the season, the temperature, the humidity, the pressure and
 *       the wind of this moment, and multiplies the chance of the road by the answer.</li>
 * </ol>
 */
public final class WeatherTransitions {
    private static final Map<WeatherType, Map<WeatherType, Double>> STEPS = new EnumMap<>(WeatherType.class);

    static {
        from(WeatherType.CLEAR)
                .to(WeatherType.CLEAR, 1.0).to(WeatherType.LIGHT_RAIN, 1.3).to(WeatherType.STRONG_WIND, 0.45)
                .to(WeatherType.FOG, 0.75).to(WeatherType.SNOWFALL, 1.3).to(WeatherType.HEAT_WAVE, 0.55)
                .to(WeatherType.EXTREME_FROST, 0.5);
        from(WeatherType.LIGHT_RAIN)
                .to(WeatherType.CLEAR, 0.8).to(WeatherType.HEAVY_RAIN, 1.5).to(WeatherType.THUNDERSTORM, 0.7)
                .to(WeatherType.FOG, 0.5).to(WeatherType.SNOWFALL, 0.8);
        from(WeatherType.HEAVY_RAIN)
                .to(WeatherType.LIGHT_RAIN, 1.1).to(WeatherType.THUNDERSTORM, 1.4).to(WeatherType.STRONG_WIND, 0.4)
                .to(WeatherType.CLEAR, 0.2).to(WeatherType.HEAVY_SNOWFALL, 0.6);
        from(WeatherType.THUNDERSTORM)
                .to(WeatherType.HEAVY_RAIN, 0.8).to(WeatherType.LIGHT_RAIN, 0.6).to(WeatherType.CLEAR, 0.3)
                .to(WeatherType.SEVERE_THUNDERSTORM, 1.6);
        from(WeatherType.SEVERE_THUNDERSTORM)
                .to(WeatherType.TORNADO, 1.4).to(WeatherType.SUPERSTORM, 0.7).to(WeatherType.THUNDERSTORM, 0.8)
                .to(WeatherType.HEAVY_RAIN, 0.5);
        from(WeatherType.TORNADO)
                .to(WeatherType.THUNDERSTORM, 0.7).to(WeatherType.HEAVY_RAIN, 1.0).to(WeatherType.STRONG_WIND, 0.4);
        from(WeatherType.SUPERSTORM)
                .to(WeatherType.SEVERE_THUNDERSTORM, 0.3).to(WeatherType.THUNDERSTORM, 1.0)
                .to(WeatherType.HEAVY_RAIN, 0.8).to(WeatherType.TORNADO, 0.4);
        from(WeatherType.STRONG_WIND)
                .to(WeatherType.CLEAR, 1.0).to(WeatherType.LIGHT_RAIN, 0.8).to(WeatherType.THUNDERSTORM, 0.6)
                .to(WeatherType.SNOWFALL, 0.8).to(WeatherType.HEAVY_SNOWFALL, 0.5);
        from(WeatherType.FOG)
                .to(WeatherType.CLEAR, 1.2).to(WeatherType.DENSE_FOG, 0.9).to(WeatherType.LIGHT_RAIN, 0.6)
                .to(WeatherType.SNOWFALL, 0.4);
        from(WeatherType.DENSE_FOG)
                .to(WeatherType.FOG, 1.5).to(WeatherType.CLEAR, 0.3);
        from(WeatherType.SNOWFALL)
                .to(WeatherType.CLEAR, 0.8).to(WeatherType.HEAVY_SNOWFALL, 1.4).to(WeatherType.EXTREME_FROST, 0.6)
                .to(WeatherType.FOG, 0.2).to(WeatherType.LIGHT_RAIN, 0.8);
        from(WeatherType.HEAVY_SNOWFALL)
                .to(WeatherType.SNOWFALL, 1.0).to(WeatherType.BLIZZARD, 1.5).to(WeatherType.CLEAR, 0.2)
                .to(WeatherType.HEAVY_RAIN, 0.5);
        from(WeatherType.BLIZZARD)
                .to(WeatherType.HEAVY_SNOWFALL, 1.0).to(WeatherType.SNOWFALL, 0.8).to(WeatherType.EXTREME_FROST, 0.4);
        from(WeatherType.EXTREME_FROST)
                .to(WeatherType.CLEAR, 1.0).to(WeatherType.SNOWFALL, 0.8);
        from(WeatherType.HEAT_WAVE)
                .to(WeatherType.CLEAR, 1.0).to(WeatherType.THUNDERSTORM, 1.2).to(WeatherType.STRONG_WIND, 0.3);
    }

    private WeatherTransitions() {}

    /** The chance of every possible next weather. The numbers do not add up to 1; only their proportions matter. */
    public static Map<WeatherType, Double> weights(WeatherType current, AirState air, WeatherContext context) {
        Map<WeatherType, Double> weights = new EnumMap<>(WeatherType.class);
        for (Map.Entry<WeatherType, Double> step : STEPS.get(current).entrySet()) {
            WeatherType next = step.getKey();
            double weight = step.getValue() * climate(next, air, context) * settings(next, context.rules());
            if (weight > 0.0005) weights.put(next, weight);
        }
        // Clear sky is always possible. Without this, very strict settings could leave no way out.
        if (weights.isEmpty()) weights.put(WeatherType.CLEAR, 1.0);
        return weights;
    }

    /** Draws the next weather like a ticket from a box that holds more tickets for the likely ones. */
    public static WeatherType pick(WeatherType current, AirState air, WeatherContext context, RandomGenerator random) {
        Map<WeatherType, Double> weights = weights(current, air, context);
        double total = 0.0;
        for (double weight : weights.values()) total += weight;

        double ticket = random.nextDouble() * total;
        for (Map.Entry<WeatherType, Double> entry : weights.entrySet()) {
            ticket -= entry.getValue();
            if (ticket < 0.0) return entry.getKey();
        }
        return WeatherType.CLEAR;
    }

    private static double settings(WeatherType type, WeatherRules rules) {
        if (type == WeatherType.CLEAR) return 1.0;
        double factor = rules.frequency();
        if (type.extreme() && !rules.extremes()) factor = 0.0;
        if (type == WeatherType.TORNADO) factor *= rules.tornadoFrequency();
        return factor;
    }

    /** How well a weather fits the season and the air: 0 is impossible, around 1 is normal, above 1 is typical. */
    static double climate(WeatherType type, AirState air, WeatherContext context) {
        SeasonBlend season = context.seasons();
        double celsius = context.celsius();
        double humidity = air.humidity();
        double low = Maths.smooth(1020.0, 992.0, air.pressure());
        double calm = Maths.smooth(12.0, 2.0, air.windSpeed());
        double rainy = Maths.smooth(-2.0, 3.0, celsius) * (context.zone().precipitation() ? 1.0 : 0.15);
        double snowy = Maths.smooth(3.0, -2.0, celsius) * (context.zone().precipitation() ? 1.0 : 0.15);
        double afternoon = context.day() ? 1.2 : 0.8;
        double night = context.day() ? 0.8 : 1.3;
        double misty = context.zone().precipitation() ? 1.0 : 0.25;

        return switch (type) {
            case CLEAR -> (0.5 + 1.0 * (1.0 - low) + 0.3 * (1.0 - humidity)) * season.mix(0.9, 1.0, 0.8, 0.7);
            case LIGHT_RAIN -> rainy * (0.35 + humidity) * (0.5 + low) * season.mix(1.6, 0.75, 1.25, 0.8);
            case HEAVY_RAIN -> rainy * (0.2 + humidity) * (0.3 + 1.2 * low) * season.mix(1.1, 0.8, 1.6, 0.6);
            case THUNDERSTORM -> rainy * Maths.smooth(3.0, 18.0, celsius) * (0.3 + humidity) * (0.35 + low)
                    * season.mix(1.5, 1.5, 1.1, 0.1) * afternoon;
            case SEVERE_THUNDERSTORM -> rainy * Maths.smooth(10.0, 24.0, celsius) * (0.3 + humidity) * (0.2 + low)
                    * season.mix(0.8, 1.4, 0.6, 0.02) * afternoon;
            case TORNADO -> Maths.smooth(10.0, 22.0, celsius) * (0.3 + low) * season.mix(1.0, 1.2, 0.5, 0.02) * afternoon;
            case SUPERSTORM -> rainy * (0.2 + low * low) * (0.3 + humidity) * season.mix(0.5, 1.0, 0.8, 0.2);
            case STRONG_WIND -> (0.4 + low) * season.mix(1.2, 1.1, 2.6, 1.3) * (context.zone().precipitation() ? 1.0 : 2.0);
            case FOG -> humidity * humidity * 1.8 * (0.3 + calm) * season.mix(0.8, 0.25, 1.5, 0.7) * night * misty;
            case DENSE_FOG -> humidity * humidity * 1.5 * (0.2 + calm) * season.mix(0.6, 0.15, 1.8, 0.6) * night * misty;
            case SNOWFALL -> snowy * (0.4 + humidity) * (0.5 + low) * season.mix(0.6, 0.2, 0.7, 1.8);
            case HEAVY_SNOWFALL -> snowy * (0.3 + humidity) * (0.4 + low) * season.mix(0.4, 0.1, 0.5, 1.7);
            case BLIZZARD -> snowy * Maths.smooth(2.0, -6.0, celsius) * (0.4 + low) * season.mix(0.3, 0.05, 0.3, 1.4);
            case EXTREME_FROST -> Maths.smooth(2.0, -10.0, celsius) * (0.35 + 1.0 - low) * season.mix(0.2, 0.0, 0.2, 1.4);
            case HEAT_WAVE -> Maths.smooth(17.0, 27.0, celsius) * (0.35 + 1.0 - low) * (1.2 - humidity * 0.6)
                    * season.mix(0.15, 1.5, 0.15, 0.0);
        };
    }

    private static Steps from(WeatherType type) {
        Map<WeatherType, Double> targets = new EnumMap<>(WeatherType.class);
        STEPS.put(type, targets);
        return new Steps(targets);
    }

    private record Steps(Map<WeatherType, Double> targets) {
        Steps to(WeatherType next, double weight) {
            targets.put(next, weight);
            return this;
        }
    }
}

package dev.dynamicnature.weather;

import dev.dynamicnature.storms.StormCell;
import dev.dynamicnature.util.Maths;
import java.util.List;

/**
 * Answers the question "what is the weather like right here?".
 *
 * <p>The dimension has one common {@link WeatherState}, but it does not feel the same everywhere: storm cells are
 * strong only near their centre, a desert stays dry, and on a cold mountain the rain falls as snow. The server and
 * every client call exactly this method with the same numbers. This way they agree without sending anything.</p>
 */
public final class WeatherSampler {
    /** Below this temperature rain turns into snow. */
    public static final double SNOW_BELOW = 0.8;

    /** Between two storm cells, a thunderstorm keeps this share of its strength. */
    private static final double BETWEEN_CELLS = 0.6;

    private WeatherSampler() {}

    /**
     * @param celsius the temperature at this place without the weather
     * @param x       block position east-west
     * @param z       block position north-south
     */
    public static WeatherSample sample(WeatherState state, AirState air, List<StormCell> cells, ClimateZone zone,
                                       double celsius, double x, double z, WeatherTuning tuning) {
        double precipitation = state.mixWithIntensity(WeatherProfile::precipitation);
        double thunder = state.mixWithIntensity(WeatherProfile::thunder);
        double fog = state.mixWithIntensity(WeatherProfile::fog);
        double darkness = state.mixWithIntensity(WeatherProfile::darkness);
        double temperature = state.mixWithIntensity(WeatherProfile::temperature);
        Wind wind = wind(air, cells, x, z, tuning);

        // Away from the storm cells the weather is weaker than the forecast says, at their centre it is stronger.
        double storm = 0.0;
        if (!cells.isEmpty()) {
            double away = Maths.lerp(state.mix(WeatherSampler::cellular), 1.0, BETWEEN_CELLS);
            precipitation *= away;
            thunder *= away;
            darkness *= away;

            for (StormCell cell : cells) {
                double influence = cell.influence(x, z) * cell.power();
                if (influence <= 0.0) continue;
                storm = Math.max(storm, influence);
                precipitation = Math.max(precipitation, influence);
                thunder = Math.max(thunder, influence * cell.tier().thunder());
                darkness = Math.max(darkness, influence * cell.tier().darkness());
                fog = Math.max(fog, influence * 0.35);
            }
        }

        precipitation = Maths.clamp01(precipitation * boost(tuning.stormIntensity(), thunder));
        darkness = Maths.clamp01(darkness * boost(tuning.stormIntensity(), thunder));
        thunder = Maths.clamp01(thunder * tuning.stormIntensity());

        Precipitation kind = Precipitation.NONE;
        double dust = 0.0;
        if (!zone.precipitation()) {
            // No rain reaches the ground of a desert. The wind of the storm raises dust instead.
            dust = Maths.clamp01(Maths.smooth(9.0, 24.0, wind.speed()) + precipitation * 0.25);
            fog = Math.max(fog * 0.25, dust * 0.65);
            darkness *= 0.6;
            precipitation = 0.0;
        } else if (precipitation > 0.02) {
            kind = celsius + temperature < SNOW_BELOW ? Precipitation.SNOW : Precipitation.RAIN;
        }

        WeatherType type = describe(kind, precipitation, thunder, wind.speed(), fog, dust, storm, temperature, state);
        return new WeatherSample(type, kind, precipitation, thunder, wind.speed(), wind.angle(), Maths.clamp01(fog),
                darkness, dust, temperature, Maths.clamp01(storm));
    }

    /** Only the wind at a place. Much cheaper than a full sample, because it does not need the biome. */
    public static Wind wind(AirState air, List<StormCell> cells, double x, double z, WeatherTuning tuning) {
        double speed = air.windSpeed();
        double storm = 0.0;
        for (StormCell cell : cells) {
            double influence = cell.influence(x, z) * cell.power();
            storm = Math.max(storm, influence);
            speed = Math.max(speed, influence * cell.tier().wind() * tuning.wind());
        }
        // The wind circles slightly around the strongest storm.
        return new Wind(speed, Maths.wrapAngle(air.windAngle() + storm * 0.4));
    }

    private static double cellular(WeatherProfile profile) {
        return profile.thunder() > 0.0 ? 1.0 : 0.0;
    }

    /** The storm setting changes storms, but it must not turn a light drizzle into a flood. */
    private static double boost(double stormIntensity, double thunder) {
        return Maths.lerp(Maths.clamp01(thunder * 2.0), 1.0, stormIntensity);
    }

    /** Finds the word for the local weather, so that the display does not say "blizzard" in a desert. */
    private static WeatherType describe(Precipitation kind, double precipitation, double thunder, double windSpeed,
                                        double fog, double dust, double storm, double temperature, WeatherState state) {
        WeatherType common = state.blend() < 0.5 ? state.previous() : state.type();
        if (kind == Precipitation.SNOW) {
            if (precipitation > 0.65 && windSpeed > 15.0) return WeatherType.BLIZZARD;
            return precipitation > 0.6 ? WeatherType.HEAVY_SNOWFALL : WeatherType.SNOWFALL;
        }
        if (common == WeatherType.TORNADO || common == WeatherType.SUPERSTORM) return common;
        if (kind == Precipitation.RAIN) {
            if (thunder > 0.8 && storm > 0.35) return WeatherType.SEVERE_THUNDERSTORM;
            if (thunder > 0.25) return WeatherType.THUNDERSTORM;
            return precipitation > 0.6 ? WeatherType.HEAVY_RAIN : WeatherType.LIGHT_RAIN;
        }
        if (dust > 0.35) return WeatherType.STRONG_WIND;
        if (fog > 0.65) return WeatherType.DENSE_FOG;
        if (fog > 0.25) return WeatherType.FOG;
        if (temperature > 5.0) return WeatherType.HEAT_WAVE;
        if (temperature < -8.0) return WeatherType.EXTREME_FROST;
        return windSpeed > 11.5 ? WeatherType.STRONG_WIND : WeatherType.CLEAR;
    }
}

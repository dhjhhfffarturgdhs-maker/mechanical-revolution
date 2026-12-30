package dev.dynamicnature.configuration;

import dev.dynamicnature.environment.EnvironmentRules;
import dev.dynamicnature.seasons.SeasonRules;
import dev.dynamicnature.temperature.TemperatureRules;
import dev.dynamicnature.tornado.TornadoRules;
import dev.dynamicnature.weather.WeatherRules;
import java.util.Set;

/**
 * All server settings as one unchangeable object.
 *
 * <p>The settings can change while the game runs, by the menu or by editing the file. The rest of the mod
 * therefore never reads the file values one by one. It asks for this object, which is replaced as a whole.</p>
 */
public record NatureSettings(
        SeasonRules seasons, WeatherRules weather, TornadoRules tornado, TemperatureRules temperature,
        EnvironmentRules environment, PerformanceRules performance, Set<String> dimensions) {

    public static final NatureSettings DEFAULT = new NatureSettings(
            SeasonRules.DEFAULT, WeatherRules.DEFAULT, TornadoRules.DEFAULT, TemperatureRules.DEFAULT,
            EnvironmentRules.DEFAULT, PerformanceRules.DEFAULT, Set.of("minecraft:overworld"));

    private static volatile NatureSettings current = DEFAULT;

    public NatureSettings {
        dimensions = Set.copyOf(dimensions);
    }

    /** The settings of this moment. Do not keep them for longer than one tick. */
    public static NatureSettings get() {
        return current;
    }

    static void set(NatureSettings settings) {
        current = settings;
    }
}

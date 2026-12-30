package dev.dynamicnature.temperature;

import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;

/**
 * Computes temperatures in degrees Celsius.
 *
 * <p>Every influence is a separate, small method that returns degrees to add. To add a new one, write another method
 * and add it to the sum in {@link #air}.</p>
 */
public final class TemperatureModel {
    /** Degrees lost per block above sea level. Real mountains lose 0.0065 per metre, but Minecraft's are ten times smaller. */
    private static final double COLDER_PER_BLOCK = 0.065;
    private static final double CAVE_CELSIUS = 11.0;
    /** The warmest moment of the day, in ticks. Tick 0 is sunrise. */
    private static final double WARMEST_TICK = 8000.0;

    private TemperatureModel() {}

    /**
     * Temperature of the open air without the influence of the weather.
     *
     * @param zone      climate of the biome
     * @param seasons   shares of the seasons
     * @param dayTime   time of day in ticks, 0 to 24000
     * @param aboveSea  blocks above sea level; negative below
     */
    public static double air(ClimateZone zone, SeasonBlend seasons, long dayTime, double aboveSea) {
        return zone.celsius() + season(zone, seasons) + altitude(aboveSea) + timeOfDay(zone, dayTime);
    }

    /** Average temperature of the whole day. The weather engine uses it, so that a cold night does not turn July to snow. */
    public static double dailyMean(ClimateZone zone, SeasonBlend seasons) {
        return zone.celsius() + season(zone, seasons);
    }

    public static double season(ClimateZone zone, SeasonBlend seasons) {
        return seasons.mix(-1.0, 9.5, -2.0, -19.0) * zone.seasonality();
    }

    public static double altitude(double aboveSea) {
        return aboveSea > 0.0 ? -aboveSea * COLDER_PER_BLOCK : 0.0;
    }

    public static double timeOfDay(ClimateZone zone, long dayTime) {
        double angle = (Math.floorMod(dayTime, 24000L) - WARMEST_TICK) / 24000.0 * Maths.TWO_PI;
        return Math.cos(angle) * zone.daySwing();
    }

    /**
     * Caves keep the same temperature all year. The deeper, the closer to that value; near the bottom of the world the
     * lava makes it warmer again.
     *
     * @param outside temperature of the open air above
     * @param cover   how much rock protects this place: 0 under the open sky, 1 deep inside
     * @param y       height of the block
     */
    public static double underground(double outside, double cover, double y) {
        double deepHeat = y < 0.0 ? Math.min(14.0, -y * 0.22) : 0.0;
        return Maths.lerp(Maths.clamp01(cover), outside, CAVE_CELSIUS + deepHeat);
    }

    /**
     * What the temperature feels like on the skin: wind makes cold air colder, humidity makes hot air hotter.
     *
     * @param celsius   air temperature
     * @param windSpeed metres per second at this place; 0 inside a house
     * @param humidity  0 to 1
     */
    public static double feelsLike(double celsius, double windSpeed, double humidity) {
        if (celsius <= 10.0 && windSpeed > 1.4) {
            // The wind chill formula used by weather services in Europe and North America (wind in km/h).
            double kmh = Math.pow(windSpeed * 3.6, 0.16);
            return Math.min(celsius, 13.12 + 0.6215 * celsius - 11.37 * kmh + 0.3965 * celsius * kmh);
        }
        if (celsius > 26.0) return celsius + (celsius - 26.0) * Maths.clamp01(humidity) * 0.6;
        return celsius;
    }
}

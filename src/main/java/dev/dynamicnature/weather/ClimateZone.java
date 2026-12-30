package dev.dynamicnature.weather;

import dev.dynamicnature.util.Maths;

/**
 * The climate of a biome in numbers that the simulation understands.
 *
 * @param celsius       average temperature of the year at sea level
 * @param humidity      from 0 (desert) to 1 (jungle, swamp, ocean)
 * @param precipitation whether it can rain or snow here at all
 * @param seasonality   how strongly the seasons are felt, from 0 (tropics) to 1 (temperate forest)
 * @param daySwing      how many degrees it is warmer in the afternoon and colder at night
 */
public record ClimateZone(double celsius, double humidity, boolean precipitation, double seasonality, double daySwing) {
    public static final ClimateZone TEMPERATE = new ClimateZone(13.0, 0.6, true, 1.0, 5.0);

    /** Vanilla biome temperatures and the degrees Celsius they stand for. */
    private static final double[][] CELSIUS = {
            {-0.7, -21.0}, {-0.5, -15.0}, {0.0, -7.0}, {0.2, 2.0}, {0.3, 5.0}, {0.5, 9.5},
            {0.7, 12.5}, {0.8, 14.0}, {0.95, 25.0}, {1.2, 27.0}, {2.0, 31.0}
    };

    /**
     * Translates the climate values of a biome.
     *
     * @param temperature      the {@code temperature} from the biome file
     * @param downfall         the {@code downfall} from the biome file
     * @param hasPrecipitation the {@code has_precipitation} from the biome file
     */
    public static ClimateZone of(double temperature, double downfall, boolean hasPrecipitation) {
        double celsius = celsius(temperature);
        double humidity = hasPrecipitation ? Maths.clamp(0.25 + 0.65 * downfall, 0.05, 1.0) : 0.08;

        // Hot and wet means tropics: it is always summer there. Eternal ice knows seasons, but weaker ones.
        double tropical = Maths.smooth(18.0, 25.0, celsius) * Maths.smooth(0.3, 0.7, humidity);
        double polar = Maths.smooth(-2.0, -16.0, celsius);
        double dry = hasPrecipitation ? 0.0 : 1.0;
        double seasonality = 1.0 - 0.75 * tropical - 0.35 * polar - 0.45 * dry;

        double daySwing = Maths.lerp(humidity, 11.0, 3.0);
        return new ClimateZone(celsius, humidity, hasPrecipitation, Maths.clamp(seasonality, 0.15, 1.0), daySwing);
    }

    private static double celsius(double temperature) {
        if (temperature <= CELSIUS[0][0]) return CELSIUS[0][1];
        for (int i = 1; i < CELSIUS.length; i++) {
            if (temperature <= CELSIUS[i][0]) {
                double t = (temperature - CELSIUS[i - 1][0]) / (CELSIUS[i][0] - CELSIUS[i - 1][0]);
                return Maths.lerp(t, CELSIUS[i - 1][1], CELSIUS[i][1]);
            }
        }
        return CELSIUS[CELSIUS.length - 1][1];
    }

    /** The average climate of several places, for example of all players of a server. */
    public static ClimateZone average(Iterable<ClimateZone> zones) {
        double celsius = 0.0;
        double humidity = 0.0;
        double seasonality = 0.0;
        double daySwing = 0.0;
        int wet = 0;
        int count = 0;
        for (ClimateZone zone : zones) {
            celsius += zone.celsius;
            humidity += zone.humidity;
            seasonality += zone.seasonality;
            daySwing += zone.daySwing;
            if (zone.precipitation) wet++;
            count++;
        }
        if (count == 0) return TEMPERATE;
        return new ClimateZone(celsius / count, humidity / count, wet * 2 >= count, seasonality / count, daySwing / count);
    }
}

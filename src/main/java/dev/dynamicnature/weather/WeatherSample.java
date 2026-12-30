package dev.dynamicnature.weather;

/**
 * The weather at one place, for example where a player stands. Made by {@link WeatherSampler}.
 *
 * @param type          the word that describes this place best; may differ from the weather of the whole dimension
 * @param kind          rain, snow or nothing
 * @param precipitation strength of rain or snow, 0 to 1
 * @param thunder       activity of the lightning, 0 to 1
 * @param windSpeed     metres (blocks) per second, without gusts
 * @param windAngle     direction the wind blows to, in radians
 * @param fog           thickness of the air, 0 to 1
 * @param darkness      how dark the clouds make it, 0 to 1
 * @param dust          sand and dust in the air of dry regions, 0 to 1
 * @param temperature   degrees Celsius that the weather adds
 * @param storm         how close the centre of a storm cell is: 0 is far away, 1 is right above
 */
public record WeatherSample(
        WeatherType type, Precipitation kind, double precipitation, double thunder, double windSpeed, double windAngle,
        double fog, double darkness, double dust, double temperature, double storm) {
    public static final WeatherSample CALM =
            new WeatherSample(WeatherType.CLEAR, Precipitation.NONE, 0, 0, 1.5, 0, 0, 0, 0, 0, 0);

    public double windX() {
        return Math.cos(windAngle) * windSpeed;
    }

    public double windZ() {
        return Math.sin(windAngle) * windSpeed;
    }

    public double rain() {
        return kind == Precipitation.RAIN ? precipitation : 0.0;
    }

    public double snow() {
        return kind == Precipitation.SNOW ? precipitation : 0.0;
    }
}

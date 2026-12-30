package dev.dynamicnature.temperature;

/**
 * What the thermometer of a player shows.
 *
 * @param active    {@code false} if the temperature system is off here (creative mode, another dimension, settings)
 * @param celsius   air temperature in degrees Celsius
 * @param feelsLike the same with wind and humidity
 * @param body      from -1 (freezing) to 1 (heat stroke), see {@link BodyTemperature}
 * @param wetness   from 0 (dry) to 1 (soaked)
 */
public record ClimateReading(boolean active, double celsius, double feelsLike, double body, double wetness) {
    public static final ClimateReading NONE = new ClimateReading(false, 15.0, 15.0, 0.0, 0.0);

    /** Whether the difference is large enough to be worth a packet. */
    public boolean differsFrom(ClimateReading other) {
        return active != other.active
                || Math.abs(celsius - other.celsius) > 0.25
                || Math.abs(feelsLike - other.feelsLike) > 0.4
                || Math.abs(body - other.body) > 0.008
                || Math.abs(wetness - other.wetness) > 0.05;
    }

    public BodyTemperature.Stage stage() {
        return BodyTemperature.stage(body);
    }
}

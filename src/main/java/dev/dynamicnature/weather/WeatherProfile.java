package dev.dynamicnature.weather;

/**
 * The numbers that make one kind of weather what it is. All shares go from 0 (nothing) to 1 (as much as possible).
 *
 * @param precipitation how much rain or snow falls
 * @param thunder       how active the lightning is
 * @param minWind       wind at the lowest intensity, in metres (blocks) per second
 * @param maxWind       wind at the highest intensity, in metres (blocks) per second
 * @param fog           how thick the air is
 * @param darkness      how much the clouds darken sky and light
 * @param temperature   how many degrees Celsius the weather adds or takes away
 * @param moisture      how the weather changes the humidity it is heading for
 * @param pressure      the air pressure this weather comes with, in hectopascals
 * @param minMinutes    shortest duration in real minutes
 * @param maxMinutes    longest duration in real minutes
 * @param extreme       rare and dangerous weather, can be switched off in the settings
 */
public record WeatherProfile(
        double precipitation, double thunder, double minWind, double maxWind, double fog, double darkness,
        double temperature, double moisture, double pressure, double minMinutes, double maxMinutes, boolean extreme) {

    /** Starts the description of calm weather. Change only what is different from a quiet, sunny day. */
    public static Builder calm() {
        return new Builder();
    }

    public static final class Builder {
        private double precipitation;
        private double thunder;
        private double minWind = 0.5;
        private double maxWind = 5.0;
        private double fog;
        private double darkness;
        private double temperature;
        private double moisture;
        private double pressure = 1018.0;
        private double minMinutes = 4.0;
        private double maxMinutes = 10.0;
        private boolean extreme;

        public Builder precipitation(double value) {
            precipitation = value;
            return this;
        }

        public Builder thunder(double value) {
            thunder = value;
            return this;
        }

        public Builder wind(double min, double max) {
            minWind = min;
            maxWind = max;
            return this;
        }

        public Builder fog(double value) {
            fog = value;
            return this;
        }

        public Builder darkness(double value) {
            darkness = value;
            return this;
        }

        public Builder temperature(double degrees) {
            temperature = degrees;
            return this;
        }

        public Builder moisture(double value) {
            moisture = value;
            return this;
        }

        public Builder pressure(double hectopascals) {
            pressure = hectopascals;
            return this;
        }

        public Builder minutes(double min, double max) {
            minMinutes = min;
            maxMinutes = max;
            return this;
        }

        public Builder extreme() {
            extreme = true;
            return this;
        }

        public WeatherProfile build() {
            return new WeatherProfile(precipitation, thunder, minWind, maxWind, fog, darkness, temperature, moisture,
                    pressure, minMinutes, maxMinutes, extreme);
        }
    }
}

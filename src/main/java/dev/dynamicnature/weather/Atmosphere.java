package dev.dynamicnature.weather;

import dev.dynamicnature.util.Maths;

/**
 * The air of a dimension: humidity, pressure, wind, and the water in the ground. It changes slowly and has a memory, unlike the weather type,
 * which is chosen from time to time.
 *
 * <p>The two influence each other. Weather pulls the air towards the values in its {@link WeatherProfile}, and the air
 * decides which weather is likely next (see {@link WeatherTransitions}). On top of that, large pressure waves wander
 * through the world, like real highs and lows. A falling barometer therefore really announces bad weather.</p>
 */
public final class Atmosphere {
    /** One high or low takes about this many seconds to pass. */
    private static final double WAVE_SECONDS = 60.0 * 24.0;
    private static final double WAVE_HECTOPASCALS = 16.0;

    private static final double HUMIDITY_PER_SECOND = 0.0012;
    private static final double PRESSURE_PER_SECOND = 0.12;
    private static final double WIND_PER_SECOND = 0.35;
    private static final double TURN_PER_SECOND = 0.01;
    private static final double SOAKING_PER_SECOND = 0.0028;
    private static final double EVAPORATION_PER_SECOND = 0.00006;

    private final long seed;
    private double seconds;
    private AirState air;
    private double pressureTrend;

    /**
     * @param seed    makes the pressure waves of every world different
     * @param seconds the age of the world in seconds, so that the waves go on where they stopped
     */
    public Atmosphere(long seed, double seconds, AirState air) {
        this.seed = seed;
        this.seconds = seconds;
        this.air = air;
    }

    public void tick(double passedSeconds, WeatherState weather, WeatherContext context) {
        seconds += passedSeconds;

        double seasonHumidity = context.seasons().mix(0.65, 0.50, 0.78, 0.55);
        double targetHumidity = Maths.clamp01(
                0.6 * context.zone().humidity() + 0.4 * seasonHumidity + weather.mix(WeatherProfile::moisture));
        double humidity = Maths.approach(air.humidity(), targetHumidity, HUMIDITY_PER_SECOND * passedSeconds);

        double targetPressure = Maths.clamp(weather.mix(WeatherProfile::pressure) + wave(seconds), 940.0, 1050.0);
        double pressure = Maths.approach(air.pressure(), targetPressure, PRESSURE_PER_SECOND * passedSeconds);
        double trend = (pressure - air.pressure()) / passedSeconds * 60.0;
        pressureTrend = Maths.lerp(Maths.clamp01(passedSeconds / 30.0), pressureTrend, trend);

        double targetWind = weather.targetWind() * context.rules().wind();
        double windSpeed = Maths.approach(air.windSpeed(), targetWind, WIND_PER_SECOND * passedSeconds);

        double heading = (Maths.noise(seed ^ 0x57494E44L, seconds / 420.0, 0.5) * 2.0 - 0.5) * Maths.TWO_PI;
        double turn = Maths.clamp(Maths.wrapAngle(heading - air.windAngle()),
                -TURN_PER_SECOND * passedSeconds, TURN_PER_SECOND * passedSeconds);

        air = new AirState(humidity, pressure, windSpeed, Maths.wrapAngle(air.windAngle() + turn),
                soil(passedSeconds, weather, context));
    }

    /**
     * Rain soaks the ground, the sun dries it out again. Warm air takes up far more water than cold air, so a drought
     * only happens in warm seasons with little rain.
     */
    private double soil(double passedSeconds, WeatherState weather, WeatherContext context) {
        double rain = context.zone().precipitation() ? weather.mixWithIntensity(WeatherProfile::precipitation) : 0.0;
        double celsius = context.celsius() + weather.mixWithIntensity(WeatherProfile::temperature);
        double evaporation = EVAPORATION_PER_SECOND * Math.exp(Maths.clamp(celsius, -20.0, 45.0) / 11.0);
        return Maths.clamp01(air.soil() + (rain * SOAKING_PER_SECOND - evaporation) * passedSeconds);
    }

    private double wave(double time) {
        double slow = Maths.noise(seed ^ 0x48494748L, time / WAVE_SECONDS, 0.5);
        double quick = Maths.noise(seed ^ 0x4C4F57L, time / (WAVE_SECONDS * 0.37), 0.5);
        return ((slow * 0.7 + quick * 0.3) * 2.0 - 1.0) * WAVE_HECTOPASCALS;
    }

    public AirState air() {
        return air;
    }

    public double seconds() {
        return seconds;
    }

    /** Change of the pressure in hectopascals per minute. Clearly negative means that a storm is coming. */
    public double pressureTrend() {
        return pressureTrend;
    }
}

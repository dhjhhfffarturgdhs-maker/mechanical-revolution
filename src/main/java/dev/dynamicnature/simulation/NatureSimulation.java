package dev.dynamicnature.simulation;

import dev.dynamicnature.seasons.SeasonCalendar;
import dev.dynamicnature.seasons.SeasonClock;
import dev.dynamicnature.seasons.SeasonDate;
import dev.dynamicnature.seasons.SeasonRules;
import dev.dynamicnature.storms.StormManager;
import dev.dynamicnature.temperature.TemperatureModel;
import dev.dynamicnature.weather.Atmosphere;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.WeatherContext;
import dev.dynamicnature.weather.WeatherEngine;
import dev.dynamicnature.weather.WeatherRules;
import dev.dynamicnature.weather.WeatherTuning;
import dev.dynamicnature.weather.WeatherType;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The complete simulation of one dimension: calendar, atmosphere, weather and storm cells working together.
 *
 * <p>There is no Minecraft class in here. The game side is {@link ServerNature}, which feeds this class with the time
 * and the players and carries out what it decides. The unit tests use it to run many years in a few seconds.</p>
 */
public final class NatureSimulation {
    private static final long NIGHTFALL = 12500L;

    private final SeasonClock clock;
    private final WeatherEngine engine;
    private final StormManager storms;
    private WeatherTuning tuning;

    public NatureSimulation(long seed, RandomGenerator random, NatureSnapshot start) {
        clock = new SeasonClock(start.calendar(), start.seasonTicks());
        engine = new WeatherEngine(random, new Atmosphere(seed, start.airSeconds(), start.air()), start.weather());
        storms = new StormManager(random, start.storms());
        tuning = start.tuning();
    }

    /**
     * Lets time pass.
     *
     * @param ticks   ticks since the last call
     * @param dayTime time of day of the world
     * @param zone    average climate where the players are
     * @param players positions of the players
     * @param seasons the season settings
     * @param rules   the weather settings
     * @return {@code true} if another weather has begun
     */
    public boolean tick(int ticks, long dayTime, ClimateZone zone, List<StormManager.Spot> players,
                     SeasonRules seasons, WeatherRules rules) {
        clock.useCalendar(seasons.calendar());
        clock.follow(dayTime, seasons.enabled());

        boolean day = Math.floorMod(dayTime, SeasonCalendar.TICKS_PER_DAY) < NIGHTFALL;
        double celsius = TemperatureModel.dailyMean(zone, clock.date().blend());
        WeatherContext context = new WeatherContext(clock.date().blend(), zone, celsius, day, rules);

        boolean weatherChanged = engine.tick(ticks, context);
        storms.tick(ticks / 20.0, engine.state(), engine.atmosphere().air(), players);
        return weatherChanged;
    }

    /** Starts a weather at once. {@code minutes = 0} means a typical duration. */
    public void forceWeather(WeatherType type, double intensity, double minutes, WeatherRules rules) {
        engine.force(type, intensity, minutes, rules);
        if (!type.hasStormCells()) storms.fadeOutAll();
    }

    /** Stores the settings that travel to the clients together with the snapshot. */
    public void tune(WeatherTuning newTuning) {
        tuning = newTuning;
    }

    public NatureSnapshot snapshot() {
        return new NatureSnapshot(clock.ticks(), clock.calendar(), engine.state(), engine.atmosphere().air(),
                engine.atmosphere().seconds(), storms.cells(), tuning);
    }

    public SeasonClock clock() {
        return clock;
    }

    public SeasonDate date() {
        return clock.date();
    }

    public WeatherEngine engine() {
        return engine;
    }

    public StormManager storms() {
        return storms;
    }
}

package dev.dynamicnature.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.temperature.TemperatureModel;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WeatherEngineTest {
    private static final int STEP = 20;
    private static final long HOUR = 20L * 60 * 60;

    private static WeatherContext context(Season season, ClimateZone zone, WeatherRules rules) {
        SeasonBlend blend = SeasonBlend.only(season);
        return new WeatherContext(blend, zone, TemperatureModel.dailyMean(zone, blend), true, rules);
    }

    private static WeatherEngine engine(long seed) {
        return new WeatherEngine(new Random(seed), new Atmosphere(seed, 0.0, AirState.CALM), WeatherState.CALM);
    }

    /** Runs the engine and counts how many ticks each weather lasted. */
    private static Map<WeatherType, Long> run(WeatherContext context, long hours, long seed) {
        WeatherEngine engine = engine(seed);
        Map<WeatherType, Long> times = new EnumMap<>(WeatherType.class);
        for (long t = 0; t < hours * HOUR; t += STEP) {
            engine.tick(STEP, context);
            times.merge(engine.state().type(), (long) STEP, Long::sum);
        }
        return times;
    }

    @Test
    void theSameSeedGivesTheSameWeather() {
        WeatherContext context = context(Season.AUTUMN, ClimateZone.TEMPERATE, WeatherRules.DEFAULT);
        assertEquals(run(context, 20, 7L), run(context, 20, 7L));
    }

    @Test
    void everySeasonHasItsOwnWeather() {
        Set<WeatherType> summer = run(context(Season.SUMMER, ClimateZone.TEMPERATE, WeatherRules.DEFAULT), 400, 1L).keySet();
        for (WeatherType winterOnly : EnumSet.of(WeatherType.SNOWFALL, WeatherType.HEAVY_SNOWFALL, WeatherType.BLIZZARD, WeatherType.EXTREME_FROST)) {
            assertFalse(summer.contains(winterOnly), winterOnly + " in summer");
        }
        assertTrue(summer.contains(WeatherType.HEAT_WAVE), "no heat wave in 400 hours of summer");
        assertTrue(summer.contains(WeatherType.SEVERE_THUNDERSTORM), "no severe storm in 400 hours of summer");

        Set<WeatherType> winter = run(context(Season.WINTER, ClimateZone.TEMPERATE, WeatherRules.DEFAULT), 400, 2L).keySet();
        assertFalse(winter.contains(WeatherType.HEAT_WAVE), "heat wave in winter");
        assertFalse(winter.contains(WeatherType.TORNADO), "tornado in winter");
        assertTrue(winter.contains(WeatherType.BLIZZARD), "no blizzard in 400 hours of winter");
        assertTrue(winter.contains(WeatherType.EXTREME_FROST), "no extreme frost in 400 hours of winter");
    }

    @Test
    void autumnIsWetterAndFoggierThanSummer() {
        Map<WeatherType, Long> summer = run(context(Season.SUMMER, ClimateZone.TEMPERATE, WeatherRules.DEFAULT), 600, 3L);
        Map<WeatherType, Long> autumn = run(context(Season.AUTUMN, ClimateZone.TEMPERATE, WeatherRules.DEFAULT), 600, 3L);
        assertTrue(share(autumn, WeatherType.FOG, WeatherType.DENSE_FOG) > 3 * share(summer, WeatherType.FOG, WeatherType.DENSE_FOG), "fog");
        assertTrue(share(autumn, WeatherType.LIGHT_RAIN, WeatherType.HEAVY_RAIN) > share(summer, WeatherType.LIGHT_RAIN, WeatherType.HEAVY_RAIN), "rain");
        assertTrue(share(summer, WeatherType.SEVERE_THUNDERSTORM) > 4 * share(autumn, WeatherType.SEVERE_THUNDERSTORM), "storms");
    }

    @Test
    void extremeWeatherIsRareAndCanBeSwitchedOff() {
        WeatherRules calm = new WeatherRules(true, 1.0, 1.0, 1.0, 1.0, 1.0, false, 1.0);
        for (Season season : Season.values()) {
            Map<WeatherType, Long> normal = run(context(season, ClimateZone.TEMPERATE, WeatherRules.DEFAULT), 300, 4L);
            double extremes = 0.0;
            for (WeatherType type : WeatherType.values()) if (type.extreme()) extremes += share(normal, type);
            assertTrue(extremes < 0.25, "too much extreme weather in " + season + ": " + extremes);
            for (WeatherType type : run(context(season, ClimateZone.TEMPERATE, calm), 300, 4L).keySet()) {
                assertFalse(type.extreme(), type + " although extreme weather is off");
            }
        }
    }

    @Test
    void theFrequencySettingWorks() {
        WeatherRules never = new WeatherRules(true, 0.0, 1.0, 1.0, 1.0, 1.0, true, 1.0);
        WeatherRules often = new WeatherRules(true, 3.0, 1.0, 1.0, 1.0, 1.0, true, 1.0);
        double normalShare = share(run(context(Season.SPRING, ClimateZone.TEMPERATE, WeatherRules.DEFAULT), 300, 5L), WeatherType.CLEAR);
        assertEquals(1.0, share(run(context(Season.SPRING, ClimateZone.TEMPERATE, never), 100, 5L), WeatherType.CLEAR), 1.0e-9);
        assertTrue(share(run(context(Season.SPRING, ClimateZone.TEMPERATE, often), 300, 5L), WeatherType.CLEAR) < normalShare * 0.75, "not cloudier");
    }

    @Test
    void switchedOffWeatherStaysAsItIs() {
        WeatherRules off = new WeatherRules(false, 1.0, 1.0, 1.0, 1.0, 1.0, true, 1.0);
        WeatherEngine engine = engine(6L);
        engine.force(WeatherType.HEAVY_RAIN, 0.8, 1.0, off);
        for (int i = 0; i < 20_000; i++) engine.tick(STEP, context(Season.SUMMER, ClimateZone.TEMPERATE, off));
        assertEquals(WeatherType.HEAVY_RAIN, engine.state().type());
    }

    @Test
    void aForcedWeatherLastsAsLongAsAsked() {
        for (WeatherType type : WeatherType.values()) {
            WeatherEngine engine = engine(8L);
            engine.force(type, 0.7, 5.0, WeatherRules.DEFAULT);
            assertEquals(type, engine.state().type());
            WeatherContext context = context(Season.SUMMER, ClimateZone.TEMPERATE, WeatherRules.DEFAULT);
            long ticks = 0;
            while (!engine.tick(STEP, context)) ticks += STEP;
            assertEquals(5.0, ticks / 1200.0, 0.1);
        }
    }

    @Test
    void theAirStaysPlausible() {
        for (Season season : Season.values()) {
            WeatherEngine engine = engine(9L);
            WeatherContext context = context(season, ClimateZone.TEMPERATE, WeatherRules.DEFAULT);
            double lastPressure = AirState.CALM.pressure();
            for (long t = 0; t < 200 * HOUR; t += STEP) {
                engine.tick(STEP, context);
                AirState air = engine.atmosphere().air();
                assertTrue(air.pressure() > 940 && air.pressure() < 1060, "pressure " + air.pressure());
                assertTrue(air.humidity() >= 0 && air.humidity() <= 1 && air.soil() >= 0 && air.soil() <= 1, "humidity " + air);
                assertTrue(air.windSpeed() >= 0 && air.windSpeed() < 60, "wind " + air.windSpeed());
                assertTrue(Math.abs(air.pressure() - lastPressure) < 1.0, "pressure jumped");
                lastPressure = air.pressure();
            }
        }
    }

    private static double share(Map<WeatherType, Long> times, WeatherType... types) {
        long all = times.values().stream().mapToLong(Long::longValue).sum();
        long some = 0;
        for (WeatherType type : types) some += times.getOrDefault(type, 0L);
        return (double) some / all;
    }
}

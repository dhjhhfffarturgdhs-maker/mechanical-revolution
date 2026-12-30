package dev.dynamicnature.temperature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.weather.ClimateZone;
import org.junit.jupiter.api.Test;

class TemperatureTest {
    private static final ClimateZone PLAINS = ClimateZone.of(0.8, 0.4, true);
    private static final ClimateZone SNOWY = ClimateZone.of(0.0, 0.5, true);
    private static final ClimateZone DESERT = ClimateZone.of(2.0, 0.0, false);

    private static double air(ClimateZone zone, Season season, long time) {
        return TemperatureModel.air(zone, SeasonBlend.only(season), time, 0.0);
    }

    @Test
    void seasonsBiomesHeightAndTimeMatter() {
        assertTrue(air(PLAINS, Season.SUMMER, 8000) > air(PLAINS, Season.SPRING, 8000) + 5, "summer is warmer than spring");
        assertTrue(air(PLAINS, Season.WINTER, 8000) < 3, "even at noon a winter day in the plains stays near the freezing point");
        assertTrue(air(SNOWY, Season.WINTER, 20_000) < -12, "a winter night in the snow is very cold");
        assertTrue(air(DESERT, Season.SUMMER, 8000) > 33, "a desert in summer is hot");
        assertTrue(air(PLAINS, Season.SUMMER, 20_000) < air(PLAINS, Season.SUMMER, 8000) - 4, "nights are colder");
        assertTrue(TemperatureModel.altitude(100) < -5, "mountains are colder");
        assertEquals(0.0, TemperatureModel.altitude(-40), 1.0e-9);
    }

    @Test
    void cavesAreTheSameAllYear() {
        assertEquals(TemperatureModel.underground(-20, 1.0, 20), TemperatureModel.underground(35, 1.0, 20), 1.0e-9);
        assertTrue(TemperatureModel.underground(-20, 1.0, -55) > TemperatureModel.underground(-20, 1.0, 20), "it is warmer near the lava");
        assertEquals(-20.0, TemperatureModel.underground(-20, 0.0, 64), 1.0e-9);
    }

    @Test
    void windChillsAndHumidityWarms() {
        // Table of the Canadian weather service: -10 °C with 30 km/h feels like -20.
        assertEquals(-20.0, TemperatureModel.feelsLike(-10.0, 30 / 3.6, 0.5), 0.6);
        assertEquals(20.0, TemperatureModel.feelsLike(20.0, 15.0, 0.9), 1.0e-9);
        assertTrue(TemperatureModel.feelsLike(35.0, 0.0, 0.8) > 38, "humid heat feels hotter");
        for (double c = -30; c <= 45; c += 0.1) {
            assertTrue(TemperatureModel.feelsLike(c + 0.1, 8, 0.5) >= TemperatureModel.feelsLike(c, 8, 0.5) - 1.0e-9 || c > 9.8 && c < 10.1, "not monotone at " + c);
        }
    }

    /** Seconds until a player reaches a stage, or -1. */
    private static int secondsUntil(BodyTemperature.Stage stage, double feelsLike, double coldProtection, double heatProtection, double wetness, double difficulty) {
        double body = 0.0;
        for (int s = 0; s < 3600; s++) {
            if (BodyTemperature.stage(body) == stage) return s;
            body = BodyTemperature.step(body, BodyTemperature.target(feelsLike, coldProtection, heatProtection, wetness, difficulty), 1.0);
        }
        return -1;
    }

    @Test
    void frostIsDangerousWithoutWarmClothes() {
        int naked = secondsUntil(BodyTemperature.Stage.FREEZING, -22, 0, 0, 0, 1.0);
        assertTrue(naked > 60 && naked < 400, "without clothes it took " + naked + " s");
        assertEquals(-1, secondsUntil(BodyTemperature.Stage.FREEZING, -22, 28, 0, 0, 1.0));
        int wet = secondsUntil(BodyTemperature.Stage.FREEZING, -22, 0, 0, 1.0, 1.0);
        assertTrue(wet > 0 && wet < naked, "wet players must freeze faster");
        int harsh = secondsUntil(BodyTemperature.Stage.FREEZING, -22, 0, 0, 0, 2.0);
        assertTrue(harsh > 0 && harsh < naked, "the difficulty must matter");
    }

    @Test
    void heatWavesAreDangerousAndAHatHelps() {
        int plain = secondsUntil(BodyTemperature.Stage.HEAT_STROKE, 47, 0, 0, 0, 1.0);
        assertTrue(plain > 0, "no heat stroke in extreme heat");
        assertEquals(-1, secondsUntil(BodyTemperature.Stage.HEAT_STROKE, 40, 0, 6, 0, 1.0));
        assertEquals(-1, secondsUntil(BodyTemperature.Stage.HEAT_STROKE, 42, 0, 0, 1.0, 1.0));
    }

    @Test
    void mildWeatherIsHarmlessAndTheBodyRecovers() {
        for (double c = 7; c <= 30; c += 1) assertEquals(0.0, BodyTemperature.target(c, 0, 0, 0, 1.0), 1.0e-9);
        assertEquals(0.0, BodyTemperature.target(-60, 0, 0, 1.0, 0.0), 1.0e-9);
        double body = -1.0;
        int seconds = 0;
        while (BodyTemperature.stage(body) != BodyTemperature.Stage.COMFORTABLE && seconds < 1000) {
            body = BodyTemperature.step(body, 0.0, 1.0);
            seconds++;
        }
        assertTrue(seconds < 60, "recovering took " + seconds + " s");
    }
}

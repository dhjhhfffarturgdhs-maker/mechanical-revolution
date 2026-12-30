package dev.dynamicnature.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.storms.StormCell;
import dev.dynamicnature.storms.StormTier;
import java.util.List;
import org.junit.jupiter.api.Test;

class WeatherSamplerTest {
    private static final ClimateZone DESERT = ClimateZone.of(2.0, 0.0, false);

    private static WeatherState state(WeatherType type) {
        return new WeatherState(type, 1.0, type, 1.0, 1000, 10_000, 200);
    }

    private static WeatherSample sample(WeatherType type, ClimateZone zone, double celsius) {
        return WeatherSampler.sample(state(type), AirState.CALM, List.of(), zone, celsius, 0, 0, WeatherTuning.DEFAULT);
    }

    @Test
    void theTemperatureDecidesBetweenRainAndSnow() {
        assertEquals(Precipitation.RAIN, sample(WeatherType.HEAVY_RAIN, ClimateZone.TEMPERATE, 15.0).kind());
        assertEquals(Precipitation.SNOW, sample(WeatherType.HEAVY_RAIN, ClimateZone.TEMPERATE, -3.0).kind());
        // On a warm coast the snowfall of the mountains is just rain.
        assertEquals(Precipitation.RAIN, sample(WeatherType.SNOWFALL, ClimateZone.TEMPERATE, 12.0).kind());
    }

    @Test
    void desertsGetDustInsteadOfRain() {
        for (WeatherType type : WeatherType.values()) {
            WeatherSample sample = sample(type, DESERT, 35.0);
            assertEquals(Precipitation.NONE, sample.kind());
            assertEquals(0.0, sample.precipitation(), 1.0e-9);
        }
        WeatherSample windy = WeatherSampler.sample(state(WeatherType.STRONG_WIND), new AirState(0.2, 1005, 22, 0, 0.1),
                List.of(), DESERT, 35.0, 0, 0, WeatherTuning.DEFAULT);
        assertTrue(windy.dust() > 0.5, "strong wind should raise dust in a desert");
    }

    @Test
    void stormsAreStrongestInTheirMiddle() {
        StormCell cell = new StormCell(1, StormTier.SEVERE, 0, 0, 5, 0, 250, 300, 600);
        double last = Double.MAX_VALUE;
        double lastWind = Double.MAX_VALUE;
        for (int x = 0; x <= 400; x += 5) {
            WeatherSample sample = WeatherSampler.sample(state(WeatherType.SEVERE_THUNDERSTORM), AirState.CALM, List.of(cell),
                    ClimateZone.TEMPERATE, 20.0, x, 0, WeatherTuning.DEFAULT);
            assertTrue(sample.thunder() <= last + 1.0e-9, "thunder grows with the distance at " + x);
            assertTrue(sample.windSpeed() <= lastWind + 1.0e-9, "wind grows with the distance at " + x);
            assertTrue(last == Double.MAX_VALUE || last - sample.thunder() < 0.06, "thunder jumps at " + x);
            last = sample.thunder();
            lastWind = sample.windSpeed();
        }
    }

    @Test
    void windIsTheSameWithAndWithoutTheRest() {
        StormCell cell = new StormCell(1, StormTier.EXTREME, 40, 10, 5, 0, 300, 200, 600);
        WeatherTuning strong = new WeatherTuning(1.0, 1.5, true, true);
        AirState air = new AirState(0.7, 990, 14, 1.0, 0.8);
        for (int x = -300; x <= 300; x += 50) {
            WeatherSample sample = WeatherSampler.sample(state(WeatherType.SUPERSTORM), air, List.of(cell), ClimateZone.TEMPERATE, 18.0, x, 20, strong);
            Wind wind = WeatherSampler.wind(air, List.of(cell), x, 20, strong);
            assertEquals(sample.windSpeed(), wind.speed(), 1.0e-9);
            assertEquals(sample.windAngle(), wind.angle(), 1.0e-9);
        }
    }

    @Test
    void theStormSettingDoesNotTouchDrizzle() {
        WeatherTuning harsh = new WeatherTuning(2.0, 1.0, true, true);
        WeatherSample normal = sample(WeatherType.LIGHT_RAIN, ClimateZone.TEMPERATE, 12.0);
        WeatherSample tuned = WeatherSampler.sample(state(WeatherType.LIGHT_RAIN), AirState.CALM, List.of(), ClimateZone.TEMPERATE, 12.0, 0, 0, harsh);
        assertEquals(normal.precipitation(), tuned.precipitation(), 1.0e-9);
    }

    @Test
    void weatherChangesWithoutJumps() {
        for (WeatherType from : WeatherType.values()) {
            for (WeatherType to : WeatherType.values()) {
                WeatherState state = state(from).changeTo(to, 0.9, 10_000, 600);
                WeatherSample last = WeatherSampler.sample(state(from), AirState.CALM, List.of(), ClimateZone.TEMPERATE, 5.0, 0, 0, WeatherTuning.DEFAULT);
                for (int t = 0; t < 700; t += 10) {
                    WeatherSample now = WeatherSampler.sample(state.advance(t), AirState.CALM, List.of(), ClimateZone.TEMPERATE, 5.0, 0, 0, WeatherTuning.DEFAULT);
                    assertTrue(Math.abs(now.precipitation() - last.precipitation()) < 0.08, from + " to " + to + ": precipitation jumps at " + t);
                    assertTrue(Math.abs(now.fog() - last.fog()) < 0.08, from + " to " + to + ": fog jumps at " + t);
                    assertTrue(Math.abs(now.darkness() - last.darkness()) < 0.08, from + " to " + to + ": darkness jumps at " + t);
                    last = now;
                }
            }
        }
    }
}

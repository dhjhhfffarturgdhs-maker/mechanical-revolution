package dev.dynamicnature.shaders.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.rendering.SkyPalette.Mood;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.seasons.SeasonBlend;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SceneAirTest {
    private static final Mood CALM = new Mood(0, 0, 0, 0, 0, 0, 0);

    private static SceneLight light(double sunDegrees, double overcast) {
        return SceneLight.of(sunDegrees, sunDegrees + 180.0, 0.4, overcast);
    }

    private static SceneAir air(Mood mood, double rain, Season season, double sunDegrees, double wetness, double celsius, long time) {
        double overcast = SceneLight.overcast(mood.darkness(), rain + mood.snow(), mood.fog(), mood.dust());
        return SceneAir.of(mood, rain, SeasonBlend.only(season), light(sunDegrees, overcast), wetness, 0.6, celsius, 2.0, time);
    }

    @Test
    void theSkyClosesBeforeItRains() {
        for (long time = 0; time < 2_000_000; time += 5000) {
            SceneAir fair = air(CALM, 0.0, Season.SUMMER, 0.0, 0.0, 20.0, time);
            assertTrue(fair.clouds() > 0.1 && fair.clouds() < 0.75, "fair weather " + fair.clouds());
            assertTrue(air(CALM, 0.5, Season.SUMMER, 0.0, 0.0, 20.0, time).clouds() > 0.9, "rain needs clouds");
        }
        SceneAir storm = air(new Mood(1, 1, 0, 0, 0, 0, 0), 1.0, Season.SUMMER, 0.0, 0.0, 20.0, 0);
        assertEquals(1.0, storm.clouds(), 1.0e-9);
        assertTrue(storm.tower() > 0.9, "storm clouds are high");
    }

    @Test
    void mistBelongsToAutumnMornings() {
        double morning = air(CALM, 0.0, Season.AUTUMN, -80.0, 0.0, 8.0, 0).mist();
        assertTrue(morning > 0.3, "morning " + morning);
        assertTrue(air(CALM, 0.0, Season.AUTUMN, 0.0, 0.0, 8.0, 0).mist() < 0.05, "noon");
        assertTrue(air(CALM, 0.0, Season.AUTUMN, 80.0, 0.0, 8.0, 0).mist() < 0.05, "evening");
        assertTrue(air(CALM, 0.0, Season.SUMMER, -80.0, 0.0, 20.0, 0).mist() < morning * 0.6, "summer morning");
    }

    @Test
    void aRainbowNeedsSunAndWater() {
        assertTrue(air(CALM, 0.05, Season.SPRING, 65.0, 0.8, 12.0, 0).rainbow() > 0.6, "low sun after rain");
        assertEquals(0.0, air(CALM, 0.0, Season.SPRING, 65.0, 0.0, 12.0, 0).rainbow(), 1.0e-9);
        assertEquals(0.0, air(CALM, 0.05, Season.SPRING, 0.0, 0.8, 12.0, 0).rainbow(), 1.0e-9);
        assertEquals(0.0, air(CALM, 0.05, Season.SPRING, 180.0, 0.8, 12.0, 0).rainbow(), 1.0e-9);
        assertTrue(air(new Mood(1, 0, 0, 0, 0, 0, 0), 1.0, Season.SPRING, 65.0, 1.0, 12.0, 0).rainbow() < 0.05, "in the middle of the storm");
    }

    @Test
    void northernLightsAreSpecial() {
        int nights = 0;
        for (int day = 0; day < 200; day++) {
            long midnight = day * 24_000L + 18_000L;
            if (air(CALM, 0.0, Season.WINTER, 180.0, 0.0, -14.0, midnight).aurora() > 0.1) nights++;
            assertEquals(0.0, air(CALM, 0.0, Season.SUMMER, 180.0, 0.0, 18.0, midnight).aurora(), 1.0e-9);
            assertEquals(0.0, air(CALM, 0.0, Season.WINTER, 0.0, 0.0, -14.0, midnight).aurora(), 1.0e-9);
        }
        assertTrue(nights > 30 && nights < 150, nights + " of 200 cold nights");
    }

    @Test
    void everythingStaysBetweenZeroAndOne() {
        Random random = new Random(5);
        for (int i = 0; i < 100_000; i++) {
            Mood mood = new Mood(random.nextDouble(), random.nextDouble(), random.nextDouble(), random.nextDouble(), random.nextDouble(), random.nextDouble(), random.nextDouble());
            SceneAir air = air(mood, random.nextDouble(), Season.values()[random.nextInt(4)], random.nextDouble() * 360.0 - 180.0, random.nextDouble(),
                    random.nextDouble() * 60.0 - 30.0, random.nextInt(10_000_000));
            for (double value : new double[] {air.clouds(), air.tower(), air.mist(), air.rainbow(), air.aurora()}) {
                assertTrue(value >= 0.0 && value <= 1.0, air.toString());
            }
        }
    }
}

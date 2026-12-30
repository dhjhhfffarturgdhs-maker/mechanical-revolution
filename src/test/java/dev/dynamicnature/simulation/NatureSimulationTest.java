package dev.dynamicnature.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.seasons.SeasonCalendar;
import dev.dynamicnature.seasons.SeasonRules;
import dev.dynamicnature.storms.StormManager;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.WeatherRules;
import dev.dynamicnature.weather.WeatherSample;
import dev.dynamicnature.weather.WeatherType;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class NatureSimulationTest {
    private static final int STEP = 20;
    private static final List<StormManager.Spot> PLAYERS = List.of(new StormManager.Spot(0, 0), new StormManager.Spot(300, 100));

    private static NatureSimulation simulation(long seed, NatureSnapshot start) {
        return new NatureSimulation(seed, new Random(seed), start);
    }

    private static void tick(NatureSimulation simulation, long time) {
        simulation.tick(STEP, time, ClimateZone.TEMPERATE, PLAYERS, SeasonRules.DEFAULT, WeatherRules.DEFAULT);
    }

    /** The server sends the state now and then; in between every client continues on its own. Both must stay together. */
    @Test
    void clientsStayInStepWithTheServer() {
        NatureSimulation server = simulation(11L, NatureSnapshot.DEFAULT);
        long time = 0;
        tick(server, time);
        NatureSnapshot client = server.snapshot();
        SyncPlanner planner = new SyncPlanner();
        planner.sent(client);
        int packets = 0;
        double worst = 0.0;
        int seconds = 10 * 3600;
        for (int second = 1; second < seconds; second++) {
            time += STEP;
            tick(server, time);
            client = client.advance(STEP, true);
            NatureSnapshot truth = server.snapshot();
            if (planner.isDue(truth, STEP, true, 15 * 20)) {
                planner.sent(truth);
                client = truth;
                packets++;
                continue;
            }
            assertEquals(truth.weather(), client.weather());
            assertEquals(truth.seasonTicks(), client.seasonTicks());
            assertEquals(truth.storms().size(), client.storms().size());
            WeatherSample here = truth.sample(ClimateZone.TEMPERATE, 14.0, 0, 0);
            WeatherSample there = client.sample(ClimateZone.TEMPERATE, 14.0, 0, 0);
            worst = Math.max(worst, Math.abs(here.windSpeed() - there.windSpeed()));
            assertEquals(here.kind(), there.kind());
            assertEquals(here.precipitation(), there.precipitation(), 0.02, "precipitation at second " + second);
            assertEquals(here.thunder(), there.thunder(), 0.02, "thunder at second " + second);
        }
        assertTrue(worst < 1.6, "wind differs by " + worst + " m/s between two packets");
        double perMinute = packets * 60.0 / seconds;
        assertTrue(perMinute < 6.0, "too much traffic: " + perMinute + " packets per minute");
    }

    @Test
    void savingAndLoadingContinuesTheSameWeather() {
        NatureSimulation first = simulation(21L, NatureSnapshot.DEFAULT);
        long time = 0;
        for (int i = 0; i < 5000; i++) tick(first, time += STEP);
        NatureSnapshot saved = first.snapshot();
        NatureSimulation second = simulation(21L, saved);
        assertEquals(saved, second.snapshot());
        tick(second, time);
        tick(second, time += STEP);
        assertEquals(saved.weather().type(), second.snapshot().weather().type());
        assertEquals(saved.date().day(), second.snapshot().date().day());
        assertEquals(saved.air().pressure(), second.snapshot().air().pressure(), 0.5);
    }

    @Test
    void aWholeYearRunsWithoutNonsense() {
        NatureSimulation simulation = simulation(31L, NatureSnapshot.DEFAULT);
        long time = 0;
        boolean[] seen = new boolean[Season.values().length];
        for (long t = 0; t < 64L * SeasonCalendar.TICKS_PER_DAY; t += STEP) {
            tick(simulation, time += STEP);
            NatureSnapshot now = simulation.snapshot();
            seen[now.date().season().ordinal()] = true;
            WeatherSample sample = now.sample(ClimateZone.TEMPERATE, 10.0, 0, 0);
            for (double value : new double[] {sample.precipitation(), sample.thunder(), sample.fog(), sample.darkness(), sample.dust(), sample.storm()}) {
                assertTrue(value >= 0.0 && value <= 1.0, "out of range: " + sample);
            }
            assertTrue(sample.windSpeed() >= 0.0 && sample.windSpeed() < 60.0, "wind " + sample.windSpeed());
            assertTrue(now.storms().size() <= 8, "too many storms: " + now.storms().size());
        }
        for (Season season : Season.values()) assertTrue(seen[season.ordinal()], season + " never came");
    }

    @Test
    void commandsWorkAtOnce() {
        NatureSimulation simulation = simulation(41L, NatureSnapshot.DEFAULT);
        simulation.clock().moveTo(Season.WINTER, 0.5);
        assertEquals(Season.WINTER, simulation.snapshot().date().season());
        simulation.forceWeather(WeatherType.BLIZZARD, 1.0, 10.0, WeatherRules.DEFAULT);
        long time = 0;
        for (int i = 0; i < 90; i++) tick(simulation, time += STEP);
        WeatherSample sample = simulation.snapshot().sample(ClimateZone.TEMPERATE, -3.0, 0, 0);
        assertEquals(WeatherType.BLIZZARD, sample.type());
        simulation.forceWeather(WeatherType.CLEAR, 1.0, 10.0, WeatherRules.DEFAULT);
        for (int i = 0; i < 90; i++) tick(simulation, time += STEP);
        assertEquals(0.0, simulation.snapshot().sample(ClimateZone.TEMPERATE, -3.0, 0, 0).precipitation(), 0.02);
    }
}

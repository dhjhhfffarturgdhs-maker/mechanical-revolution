package dev.dynamicnature.tornado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TornadoTest {
    @Test
    void theWindIsStrongestAtTheEdgeOfTheFunnel() {
        for (TornadoScale scale : TornadoScale.values()) {
            double core = scale.coreRadius();
            double strongest = 0.0;
            double place = 0.0;
            for (double d = 0.0; d < core * 7; d += 0.1) {
                double speed = TornadoField.at(d, 0.0, 0.0, core, scale.maxWind(), scale.height(), 1.0).horizontalSpeed();
                assertTrue(Double.isFinite(speed), "no number");
                if (speed > strongest) {
                    strongest = speed;
                    place = d;
                }
            }
            assertEquals(core, place, core * 0.4, "place of the strongest wind of " + scale);
            assertEquals(scale.maxWind(), strongest, scale.maxWind() * 0.15, "strongest wind of " + scale);
        }
    }

    @Test
    void itTurnsPullsInAndLifts() {
        TornadoScale scale = TornadoScale.EF3;
        double r = scale.coreRadius() * 1.5;
        TornadoField.Flow east = TornadoField.at(r, 1.0, 0.0, scale.coreRadius(), scale.maxWind(), scale.height(), 1.0);
        assertTrue(east.z() < 0, "east of the centre the wind must blow north");
        assertTrue(east.x() < 0, "near the ground the air must flow inwards");
        assertTrue(east.y() > 0, "the air must rise");
        TornadoField.Flow north = TornadoField.at(0.0, 1.0, -r, scale.coreRadius(), scale.maxWind(), scale.height(), 1.0);
        assertTrue(north.x() < 0, "north of the centre the wind must blow west");
        assertEquals(east.horizontalSpeed(), north.horizontalSpeed(), 1.0e-6);
    }

    @Test
    void nothingIsFeltFarAway() {
        TornadoScale scale = TornadoScale.EF5;
        double reach = TornadoField.reach(scale.coreRadius());
        assertEquals(TornadoField.Flow.NONE, TornadoField.at(reach + 1, 0, 0, scale.coreRadius(), scale.maxWind(), scale.height(), 1.0));
        double atTheEdge = TornadoField.at(reach - 0.5, 0, 0, scale.coreRadius(), scale.maxWind(), scale.height(), 1.0).horizontalSpeed();
        assertTrue(atTheEdge < 1.0, "the wind must fade out softly, but it is " + atTheEdge);
    }

    @Test
    void aTornadoGrowsLivesAndDies() {
        TornadoTrack track = new TornadoTrack(TornadoScale.EF2, 99L, 0, 0, 0, 0, 120);
        double last = track.strength();
        double strongest = 0.0;
        double way = 0.0;
        while (!track.isOver()) {
            double x = track.x();
            double z = track.z();
            track.tick(0.05, 0.3);
            way += Math.hypot(track.x() - x, track.z() - z);
            assertTrue(Math.abs(track.strength() - last) < 0.02, "strength jumps at second " + track.age());
            last = track.strength();
            strongest = Math.max(strongest, last);
        }
        assertTrue(strongest > 0.85, "never became strong: " + strongest);
        assertTrue(last < 0.05, "ends suddenly with strength " + last);
        assertTrue(way > 60 && way < 900, "distance travelled: " + way);
    }

    @Test
    void dissipatingNeverMakesItStronger() {
        for (double age = 1; age < 119; age += 4) {
            TornadoTrack track = new TornadoTrack(TornadoScale.EF4, 5L, 0, 0, 0, age, 120);
            double before = track.strength();
            track.dissipate();
            assertEquals(before, track.strength(), 0.02);
            assertTrue(track.strength() <= before + 0.02, "stronger after the end began, at age " + age);
            double seconds = 0;
            while (!track.isOver()) {
                track.tick(0.05, 0.0);
                seconds += 0.05;
            }
            assertTrue(seconds <= 21, "needs " + seconds + " s to disappear");
        }
    }

    /** At the border of the simulated part of the world it can go no further. */
    @Test
    void itDiesWhereItIsHalted() {
        TornadoTrack track = new TornadoTrack(TornadoScale.EF3, 11L, 0, 0, 0, 40, 160);
        double seconds = 0;
        double last = track.strength();
        while (!track.isOver()) {
            track.tick(0.05, 0.0);
            track.halt(3.0, 4.0);
            seconds += 0.05;
            assertEquals(3.0, track.x(), 1.0e-9);
            assertEquals(4.0, track.z(), 1.0e-9);
            assertTrue(track.strength() <= last + 0.02, "it becomes stronger while it dies, at second " + seconds);
            last = track.strength();
        }
        assertTrue(seconds > 3 && seconds <= 26, "needs " + seconds + " s to disappear");
    }

    @Test
    void strongTornadoesAreRare() {
        Random random = new Random(3);
        Map<TornadoScale, Integer> count = new EnumMap<>(TornadoScale.class);
        for (int i = 0; i < 20_000; i++) count.merge(TornadoScale.pick(random, 0.9), 1, Integer::sum);
        assertTrue(count.getOrDefault(TornadoScale.EF5, 0) < 1000, "EF5: " + count);
        assertTrue(count.getOrDefault(TornadoScale.EF5, 0) > 0, "EF5 must be possible");
        assertTrue(count.get(TornadoScale.EF0) + count.get(TornadoScale.EF1) > 8_000, "weak ones must be common: " + count);
    }
}

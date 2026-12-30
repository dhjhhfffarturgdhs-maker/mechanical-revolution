package dev.dynamicnature.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ServerClockTest {
    @Test
    void usuallyTheStateMovesOnWithEveryTick() {
        ServerClock clock = new ServerClock();
        clock.reset(5_000);
        for (long time = 5_001; time < 8_000; time++) assertEquals(1, clock.advance(time));
    }

    /** An overloaded server needs twice as long for its ticks. Minecraft sets the clock of the player back every 20 ticks. */
    @Test
    void followsASlowServerWithoutJumps() {
        ServerClock clock = new ServerClock();
        clock.reset(0);
        double server = 0.0;
        long player = 0;
        long shown = 0;
        double farthest = 0.0;
        for (int tick = 0; tick < 20 * 120; tick++) {
            server += 0.5;
            player = server % 20 == 0 ? (long) server : player + 1;
            int step = clock.advance(player);
            assertTrue(step >= 0 && step <= 2, "the storms jump by " + step + " ticks");
            shown += step;
            farthest = Math.max(farthest, Math.abs(shown - server));
        }
        assertTrue(farthest < 30, "the player sees storms that are up to " + farthest + " ticks away from the server");
    }

    @Test
    void waitsUntilTheServerHasCaughtUp() {
        ServerClock clock = new ServerClock();
        clock.reset(0);
        for (long time = 1; time <= 100; time++) clock.advance(time);
        // The server was busy with something else for four seconds.
        int shown = 100;
        for (long time = 20; time <= 100; time++) {
            int step = clock.advance(time);
            assertTrue(step >= 0 && step <= 1, "while the server catches up, the storms move by " + step + " ticks");
            shown += step;
        }
        assertTrue(shown < 125, "the storms did not wait: " + shown);
    }

    @Test
    void makesUpForAPauseOfThePlayer() {
        ServerClock clock = new ServerClock();
        clock.reset(0);
        assertEquals(1, clock.advance(1));
        assertEquals(400, clock.advance(401));
        assertEquals(1, clock.advance(402));
    }

    /** Right after joining the clock of the player shows nonsense until the server sets it. That is no journey through time. */
    @Test
    void aNewClockIsNoTimeTravel() {
        ServerClock clock = new ServerClock();
        clock.reset(3);
        assertTrue(clock.advance(7_000_000) <= 2);
        assertEquals(1, clock.advance(7_000_001));
        assertTrue(clock.advance(12) <= 2);
        assertEquals(1, clock.advance(13));
    }
}

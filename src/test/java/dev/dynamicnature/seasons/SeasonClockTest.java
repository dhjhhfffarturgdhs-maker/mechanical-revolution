package dev.dynamicnature.seasons;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SeasonClockTest {
    private static final long DAY = SeasonCalendar.TICKS_PER_DAY;

    @Test
    void followsTheDayAndSleeping() {
        SeasonClock clock = new SeasonClock(SeasonCalendar.DEFAULT, 0);
        clock.follow(1000, true);
        assertEquals(0L, clock.ticks());
        clock.follow(1020, true);
        assertEquals(20L, clock.ticks());
        // Sleeping: the time of day jumps to the next morning.
        clock.follow(DAY, true);
        assertEquals(DAY - 1000, clock.ticks());
    }

    @Test
    void addedDaysMoveTheYear() {
        SeasonClock clock = new SeasonClock(SeasonCalendar.DEFAULT, 0);
        clock.follow(1_000, true);
        // "/time add 5d", and the usual second until the clock looks again.
        clock.follow(1_020 + 5 * DAY, true);
        assertEquals(5 * DAY + 20, clock.ticks());
    }

    @Test
    void goingBackInTimeDoesNotChangeTheSeason() {
        SeasonClock clock = new SeasonClock(SeasonCalendar.DEFAULT, 5 * DAY);
        clock.follow(100_000, true);
        // "/time set day" jumps back to the first morning of the world.
        clock.follow(1_000, true);
        assertEquals(5 * DAY, clock.ticks());
        clock.follow(1_020, true);
        assertEquals(5 * DAY + 20, clock.ticks());
    }

    @Test
    void standsStillWhileSwitchedOff() {
        SeasonClock clock = new SeasonClock(SeasonCalendar.DEFAULT, 5 * DAY);
        clock.follow(0, false);
        clock.follow(10_000, false);
        assertEquals(5 * DAY, clock.ticks());
        clock.follow(10_020, true);
        assertEquals(5 * DAY + 20, clock.ticks());
    }

    @Test
    void newLengthsKeepTheDate() {
        SeasonClock clock = new SeasonClock(SeasonCalendar.DEFAULT, 0);
        clock.moveTo(Season.WINTER, 0.75);
        int year = clock.date().year();
        clock.useCalendar(new SeasonCalendar(5, 9, 30, 40, 0.2));
        assertEquals(Season.WINTER, clock.date().season());
        assertEquals(0.75, clock.date().progress(), 0.001);
        assertEquals(year, clock.date().year());
    }
}

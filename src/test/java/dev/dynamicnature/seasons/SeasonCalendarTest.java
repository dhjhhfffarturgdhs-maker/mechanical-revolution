package dev.dynamicnature.seasons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SeasonCalendarTest {
    private static final long DAY = SeasonCalendar.TICKS_PER_DAY;
    private static final SeasonCalendar UNEVEN = new SeasonCalendar(3, 10, 5, 20, 0.35);

    @Test
    void seasonsFollowEachOther() {
        SeasonCalendar calendar = SeasonCalendar.DEFAULT;
        assertEquals(Season.SPRING, calendar.dateAt(0).season());
        assertEquals(Season.SUMMER, calendar.dateAt(16 * DAY).season());
        assertEquals(Season.AUTUMN, calendar.dateAt(32 * DAY).season());
        assertEquals(Season.WINTER, calendar.dateAt(48 * DAY).season());
        assertEquals(Season.SPRING, calendar.dateAt(64 * DAY).season());
        assertEquals(1, calendar.dateAt(64 * DAY - 1).year());
        assertEquals(2, calendar.dateAt(64 * DAY).year());
    }

    @Test
    void everySeasonHasItsOwnLength() {
        assertEquals(38 * DAY, UNEVEN.ticksPerYear());
        assertEquals(Season.SPRING, UNEVEN.dateAt(3 * DAY - 1).season());
        assertEquals(Season.SUMMER, UNEVEN.dateAt(3 * DAY).season());
        assertEquals(Season.WINTER, UNEVEN.dateAt(18 * DAY).season());
        SeasonDate lastDay = UNEVEN.dateAt(38 * DAY - 1);
        assertEquals(20, lastDay.day());
        assertEquals(20, lastDay.daysInSeason());
    }

    @Test
    void oneSeasonTurnsSlowlyIntoTheNext() {
        for (SeasonCalendar calendar : new SeasonCalendar[] {SeasonCalendar.DEFAULT, UNEVEN}) {
            SeasonBlend last = calendar.dateAt(0).blend();
            for (long ticks = 100; ticks < calendar.ticksPerYear() * 2; ticks += 100) {
                SeasonBlend blend = calendar.dateAt(ticks).blend();
                double sum = 0.0;
                for (Season season : Season.values()) {
                    sum += blend.share(season);
                    assertTrue(Math.abs(blend.share(season) - last.share(season)) < 0.01, "season jumped at tick " + ticks);
                }
                assertEquals(1.0, sum, 1.0e-9);
                last = blend;
            }
        }
    }

    @Test
    void theMiddleOfASeasonIsPure() {
        for (Season season : Season.values()) {
            assertEquals(1.0, SeasonCalendar.DEFAULT.blendAt(season, 0.5).share(season), 1.0e-9);
        }
    }

    @Test
    void withoutTransitionTheSeasonChangesAtOnce() {
        SeasonCalendar sudden = new SeasonCalendar(4, 4, 4, 4, 0.0);
        assertEquals(1.0, sudden.dateAt(4 * DAY - 1).blend().spring(), 1.0e-9);
        assertEquals(1.0, sudden.dateAt(4 * DAY).blend().summer(), 1.0e-9);
    }

    @Test
    void movingToASeasonFindsTheRightPlace() {
        for (Season season : Season.values()) {
            for (double progress : new double[] {0.0, 0.25, 0.5, 0.99}) {
                SeasonDate date = UNEVEN.dateAt(UNEVEN.moveTo(50 * DAY, season, progress));
                assertEquals(season, date.season());
                assertEquals(progress, date.progress(), 0.001);
            }
        }
    }
}

package dev.dynamicnature.seasons;

/**
 * Counts the ticks of the year.
 *
 * <p>The clock follows the time of day of the world, so that sleeping through the night also moves the calendar by that
 * night. It deliberately does not read the season from the time of day directly: {@code /time set day} jumps back to
 * day zero, and that must not throw the world back into spring.</p>
 */
public final class SeasonClock {
    /** Larger jumps are commands, not sleeping, and are ignored. */
    private static final long LONGEST_NIGHT = SeasonCalendar.TICKS_PER_DAY;
    private static final long UNKNOWN = Long.MIN_VALUE;

    private SeasonCalendar calendar;
    private long ticks;
    private long lastDayTime = UNKNOWN;
    private SeasonDate date;

    public SeasonClock(SeasonCalendar calendar, long ticks) {
        this.calendar = calendar;
        this.ticks = Math.max(0L, ticks);
        this.date = calendar.dateAt(this.ticks);
    }

    /**
     * Follows the time of day of the world. Call it regularly, at least twice per Minecraft day.
     *
     * @param running {@code false} while the calendar is switched off in the settings
     */
    public void follow(long dayTime, boolean running) {
        if (running && lastDayTime != UNKNOWN) {
            long passed = dayTime - lastDayTime;
            if (passed > 0L && passed <= LONGEST_NIGHT) advance(passed);
        }
        lastDayTime = dayTime;
    }

    public void advance(long amount) {
        set(ticks + amount);
    }

    public void set(long newTicks) {
        ticks = Math.max(0L, newTicks);
        date = calendar.dateAt(ticks);
    }

    public void moveTo(Season season, double progress) {
        set(calendar.moveTo(ticks, season, progress));
    }

    /**
     * Uses new season lengths. The date stays the same: the third part of winter is still the third part of winter,
     * even if winter is now twice as long.
     */
    public void useCalendar(SeasonCalendar newCalendar) {
        if (newCalendar.equals(calendar)) return;
        SeasonDate before = date;
        calendar = newCalendar;
        set((before.year() - 1) * newCalendar.ticksPerYear() + newCalendar.tickInYear(before.season(), before.progress()));
    }

    public SeasonCalendar calendar() {
        return calendar;
    }

    public long ticks() {
        return ticks;
    }

    public SeasonDate date() {
        return date;
    }
}

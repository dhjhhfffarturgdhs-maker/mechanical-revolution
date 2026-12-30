package dev.dynamicnature.seasons;

import dev.dynamicnature.util.Maths;

/**
 * Turns a number of ticks into a date and back. The calendar itself never changes; the clock that counts the ticks is
 * {@link SeasonClock}.
 *
 * @param springDays length of spring in Minecraft days
 * @param summerDays length of summer in Minecraft days
 * @param autumnDays length of autumn in Minecraft days
 * @param winterDays length of winter in Minecraft days
 * @param transition share of a season that is spent blending with each neighbour, from 0 (sudden change) to 0.5
 */
public record SeasonCalendar(int springDays, int summerDays, int autumnDays, int winterDays, double transition) {
    /** One Minecraft day. */
    public static final long TICKS_PER_DAY = 24000L;

    public static final SeasonCalendar DEFAULT = new SeasonCalendar(16, 16, 16, 16, 0.35);

    public SeasonCalendar {
        springDays = Math.max(1, springDays);
        summerDays = Math.max(1, summerDays);
        autumnDays = Math.max(1, autumnDays);
        winterDays = Math.max(1, winterDays);
        transition = Maths.clamp(transition, 0.0, 0.5);
    }

    public int days(Season season) {
        return switch (season) {
            case SPRING -> springDays;
            case SUMMER -> summerDays;
            case AUTUMN -> autumnDays;
            case WINTER -> winterDays;
        };
    }

    public long ticks(Season season) {
        return days(season) * TICKS_PER_DAY;
    }

    public long ticksPerYear() {
        return (long) (springDays + summerDays + autumnDays + winterDays) * TICKS_PER_DAY;
    }

    /** The date after {@code ticks} ticks. Tick 0 is the first morning of spring in year 1. */
    public SeasonDate dateAt(long ticks) {
        long yearLength = ticksPerYear();
        long safeTicks = Math.max(0L, ticks);
        int year = (int) (safeTicks / yearLength) + 1;
        long rest = safeTicks % yearLength;

        Season season = Season.SPRING;
        while (rest >= ticks(season)) {
            rest -= ticks(season);
            season = season.next();
        }

        int day = (int) (rest / TICKS_PER_DAY) + 1;
        double progress = (double) rest / ticks(season);
        return new SeasonDate(year, season, day, days(season), progress, blendAt(season, progress));
    }

    /**
     * The shares of the seasons. Near the start of a season the previous one fades out from one half to nothing, near
     * the end the next one fades in from nothing to one half. Both sides meet at exactly one half, so there is no jump.
     */
    public SeasonBlend blendAt(Season season, double progress) {
        if (transition <= 0.0) return SeasonBlend.only(season);
        if (progress < transition) {
            double share = 1.0 - Maths.smooth(0.0, 1.0, 0.5 + 0.5 * progress / transition);
            return SeasonBlend.between(season, season.previous(), share);
        }
        if (progress > 1.0 - transition) {
            double share = Maths.smooth(0.0, 1.0, 0.5 * (progress - (1.0 - transition)) / transition);
            return SeasonBlend.between(season, season.next(), share);
        }
        return SeasonBlend.only(season);
    }

    /** The tick at which {@code season} reaches {@code progress}, counted from the start of the year. */
    public long tickInYear(Season season, double progress) {
        long ticks = 0L;
        for (Season earlier = Season.SPRING; earlier != season; earlier = earlier.next()) {
            ticks += ticks(earlier);
        }
        return ticks + (long) (Maths.clamp(progress, 0.0, 0.999) * ticks(season));
    }

    /** Moves the clock to a season but stays in the same year. Used by the {@code /dn season} command. */
    public long moveTo(long currentTicks, Season season, double progress) {
        long yearLength = ticksPerYear();
        return Math.max(0L, currentTicks) / yearLength * yearLength + tickInYear(season, progress);
    }
}

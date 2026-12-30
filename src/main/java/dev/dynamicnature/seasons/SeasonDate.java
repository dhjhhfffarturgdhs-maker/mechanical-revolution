package dev.dynamicnature.seasons;

/**
 * A readable date in the calendar of the world.
 *
 * @param year         the year, starting with 1
 * @param season       the current season
 * @param day          the day of the season, starting with 1
 * @param daysInSeason the length of this season
 * @param progress     how far the season has gone, from 0 (first morning) to 1 (last night)
 * @param blend        the shares of the seasons, see {@link SeasonBlend}
 */
public record SeasonDate(int year, Season season, int day, int daysInSeason, double progress, SeasonBlend blend) {
    /** Early, middle or late part of the season. */
    public Phase phase() {
        if (progress < 1.0 / 3.0) return Phase.EARLY;
        return progress < 2.0 / 3.0 ? Phase.MIDDLE : Phase.LATE;
    }

    public enum Phase {
        EARLY("early"),
        MIDDLE("middle"),
        LATE("late");

        private final String id;

        Phase(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }
}

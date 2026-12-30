package dev.dynamicnature.seasons;

/**
 * The season settings.
 *
 * @param enabled  {@code false} stops the calendar; the current season then lasts forever
 * @param calendar lengths of the seasons
 * @param start    season in which a new world begins
 * @param crops    whether crops grow more slowly in the cold and in a drought
 */
public record SeasonRules(boolean enabled, SeasonCalendar calendar, Season start, boolean crops) {
    public static final SeasonRules DEFAULT = new SeasonRules(true, SeasonCalendar.DEFAULT, Season.SPRING, true);
}

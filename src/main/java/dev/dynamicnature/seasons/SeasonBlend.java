package dev.dynamicnature.seasons;

/**
 * How much of each season is "in the air" right now. The four shares always add up to 1.
 *
 * <p>In the middle of summer the blend is {@code (0, 1, 0, 0)}. On the border to autumn it is {@code (0, 0.5, 0.5, 0)}.
 * Colours, temperatures and weather chances are all mixed with these shares, and that is what makes the seasons
 * change slowly instead of overnight.</p>
 */
public record SeasonBlend(double spring, double summer, double autumn, double winter) {
    public static SeasonBlend only(Season season) {
        return new SeasonBlend(
                season == Season.SPRING ? 1.0 : 0.0,
                season == Season.SUMMER ? 1.0 : 0.0,
                season == Season.AUTUMN ? 1.0 : 0.0,
                season == Season.WINTER ? 1.0 : 0.0);
    }

    /** The current season with a share of {@code otherShare} taken by a neighbouring season. */
    public static SeasonBlend between(Season current, Season other, double otherShare) {
        double[] shares = new double[4];
        shares[current.ordinal()] += 1.0 - otherShare;
        shares[other.ordinal()] += otherShare;
        return new SeasonBlend(shares[0], shares[1], shares[2], shares[3]);
    }

    public double share(Season season) {
        return switch (season) {
            case SPRING -> spring;
            case SUMMER -> summer;
            case AUTUMN -> autumn;
            case WINTER -> winter;
        };
    }

    /** Mixes one value per season according to the shares. */
    public double mix(double springValue, double summerValue, double autumnValue, double winterValue) {
        return spring * springValue + summer * summerValue + autumn * autumnValue + winter * winterValue;
    }
}

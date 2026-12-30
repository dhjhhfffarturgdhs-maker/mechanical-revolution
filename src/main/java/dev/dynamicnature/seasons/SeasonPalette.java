package dev.dynamicnature.seasons;

import dev.dynamicnature.util.Colors;
import dev.dynamicnature.util.Maths;

/**
 * Calculates the colour of leaves and grass. Pure maths; the connection to the game is
 * {@link dev.dynamicnature.rendering.SeasonalFoliage}.
 *
 * <p>To change the look of a season, change the colours below. To add an effect, blend one more colour in.</p>
 */
public final class SeasonPalette {
    private static final int FRESH_GREEN = 0xFF86CE4C;
    private static final int DRY_LEAVES = 0xFFA3984C;
    private static final int DRY_GRASS = 0xFFC2B45F;
    private static final int BARE_BRANCHES = 0xFF7C6B57;
    private static final int WINTER_GRASS = 0xFFA6A17C;
    private static final int AUTUMN_GRASS = 0xFFB39C4F;
    private static final int SNOW = 0xFFECF1F5;

    /** Autumn leaves from early to late: yellow, orange, red, brown. */
    private static final int[] AUTUMN = {0xFFFFD23C, 0xFFFF9A2E, 0xFFE8502A, 0xFFB86A32};

    private SeasonPalette() {}

    /**
     * What the season does to plants in one region.
     *
     * @param blend       shares of the seasons
     * @param seasonality how strongly the region feels seasons, see {@link dev.dynamicnature.weather.ClimateZone}
     * @param drought     0 to 1
     * @param snow        how much snow lies on the leaves, 0 to 1
     */
    public record Mood(SeasonBlend blend, double seasonality, double drought, double snow) {
        /** In regions where the seasons are weak, plants do not follow them at all. */
        double strength() {
            return Maths.smooth(0.40, 0.75, seasonality);
        }
    }

    /**
     * Leaves of trees that lose them in winter.
     *
     * @param color     the normal colour of the leaves
     * @param variation from 0 to 1, different for every tree, so that a forest becomes colourful
     * @param birch     birches turn yellow, never red
     */
    public static int leaves(int color, Mood mood, double variation, boolean birch) {
        SeasonBlend season = mood.blend();
        double strength = mood.strength();
        int result = Colors.lerpRgb(0.30 * season.spring() * strength, color, FRESH_GREEN);
        result = Colors.lerpRgb(0.45 * mood.drought() * (1.0 - season.winter()), result, DRY_LEAVES);
        result = Colors.lerpRgb(0.92 * Math.min(1.0, season.autumn() * 1.25) * strength, result,
                autumn(birch ? variation * 0.35 : variation));
        result = Colors.lerpRgb(0.70 * season.winter() * strength, result, BARE_BRANCHES);
        return Colors.lerpRgb(0.75 * mood.snow(), result, SNOW);
    }

    /** Spruces, jungle trees and other leaves that stay green. Only snow changes them. */
    public static int evergreen(int color, Mood mood) {
        int result = Colors.desaturate(color, 0.15 * mood.blend().winter() * mood.strength());
        return Colors.lerpRgb(0.60 * mood.snow(), result, SNOW);
    }

    public static int grass(int color, Mood mood) {
        SeasonBlend season = mood.blend();
        double strength = mood.strength();
        int result = Colors.lerpRgb(0.22 * season.spring() * strength, color, FRESH_GREEN);
        result = Colors.lerpRgb(0.65 * mood.drought() * (1.0 - season.winter()), result, DRY_GRASS);
        result = Colors.lerpRgb(0.50 * season.autumn() * strength, result, AUTUMN_GRASS);
        return Colors.lerpRgb(0.60 * season.winter() * strength, result, WINTER_GRASS);
    }

    private static int autumn(double variation) {
        double position = Maths.clamp01(variation) * (AUTUMN.length - 1);
        int index = Math.min((int) position, AUTUMN.length - 2);
        return Colors.lerpRgb(position - index, AUTUMN[index], AUTUMN[index + 1]);
    }
}

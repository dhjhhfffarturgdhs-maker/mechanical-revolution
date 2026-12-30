package dev.dynamicnature.rendering;

import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.util.Colors;
import dev.dynamicnature.util.Maths;

/**
 * Mixes the colours of sky, fog and clouds. Pure colour maths without any Minecraft class.
 *
 * <p>All tints are scaled with the brightness of the original colour. Otherwise a sand storm at midnight would glow.</p>
 */
public final class SkyPalette {
    private static final int STORM_GREEN = 0xFF55645A;
    private static final int SAND = 0xFFCDA871;
    private static final int MIST = 0xFFC9CDD2;
    private static final int SNOW_AIR = 0xFFE3E8EE;
    private static final int WINTER_SKY = 0xFFB9CBDD;
    private static final int HEAT_AIR = 0xFFE2D6B8;
    private static final int TORNADO_HORIZON = 0xFF9FA58F;
    private static final double DAYLIGHT_LUMINANCE = 175.0;

    private SkyPalette() {}

    /** What the weather does to the colours; all values from 0 to 1. */
    public record Mood(double darkness, double storm, double fog, double snow, double dust, double heat, double tornado) {
        Mood withDarkness(double other) {
            return new Mood(other, storm, fog, snow, dust, heat, tornado);
        }
    }

    public static int sky(int color, Mood mood, SeasonBlend season) {
        double light = light(color);
        int result = Colors.lerpRgb(0.20 * season.winter(), color, tint(WINTER_SKY, light));
        result = Colors.desaturate(result, 0.10 * season.autumn());
        result = Colors.lerpRgb(0.22 * mood.heat(), result, tint(HEAT_AIR, light));
        result = clouded(result, mood, light);
        result = Colors.lerpRgb(0.80 * mood.fog(), result, tint(mood.snow() > 0.3 ? SNOW_AIR : MIST, light * overcast(mood)));
        return Colors.lerpRgb(0.75 * mood.dust(), result, tint(SAND, light * 0.8));
    }

    public static int fog(int color, Mood mood, SeasonBlend season) {
        double light = light(color);
        int result = Colors.lerpRgb(0.10 * season.winter(), color, tint(WINTER_SKY, light));
        result = clouded(result, mood, light);
        result = Colors.lerpRgb(0.65 * mood.fog(), result, tint(MIST, light * overcast(mood)));
        result = Colors.lerpRgb(0.60 * mood.snow(), result, tint(SNOW_AIR, light * overcast(mood)));
        // Behind a tornado the horizon is strangely bright, and the funnel stands dark in front of it.
        result = Colors.lerpRgb(0.85 * Maths.clamp01(mood.tornado() * 1.6), result, tint(TORNADO_HORIZON, light * 0.85));
        return Colors.lerpRgb(0.85 * mood.dust(), result, tint(SAND, light * 0.85));
    }

    /** Storm clouds are darker and also denser than fair weather clouds. */
    public static int clouds(int color, Mood mood) {
        int dark = Colors.scaleRgb(color, 1.0 - 0.66 * mood.darkness());
        dark = Colors.lerpRgb(0.30 * mood.tornado(), dark, tint(STORM_GREEN, light(color) * 0.6));
        double alpha = Maths.lerp(Maths.clamp01(mood.darkness() * 1.3), Colors.alpha(color), 255.0);
        return Colors.argb(alpha, Colors.red(dark), Colors.green(dark), Colors.blue(dark));
    }

    /** Share of the daylight that still reaches the ground. */
    public static double daylight(Mood mood) {
        return 1.0 - 0.36 * mood.darkness() - 0.12 * mood.tornado() - 0.10 * mood.dust();
    }

    private static int clouded(int color, Mood mood, double light) {
        int result = Colors.desaturate(color, 0.80 * mood.darkness());
        result = Colors.scaleRgb(result, 1.0 - 0.58 * mood.darkness());
        // The greenish light below a supercell is real, and everybody who has seen it remembers it.
        double eerie = 0.45 * mood.storm() * mood.darkness() + 0.35 * mood.tornado();
        return Colors.lerpRgb(Maths.clamp01(eerie), result, tint(STORM_GREEN, light * 0.55));
    }

    private static double overcast(Mood mood) {
        return 1.0 - 0.42 * mood.darkness();
    }

    private static double light(int color) {
        return Maths.clamp01(Colors.luminance(color) / DAYLIGHT_LUMINANCE);
    }

    private static int tint(int color, double light) {
        return Colors.scaleRgb(color, Maths.clamp01(light));
    }
}

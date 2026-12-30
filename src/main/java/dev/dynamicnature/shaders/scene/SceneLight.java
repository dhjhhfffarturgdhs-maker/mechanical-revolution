package dev.dynamicnature.shaders.scene;

import dev.dynamicnature.util.Maths;
import org.joml.Vector3f;

/**
 * Where the light comes from, how strong it is and which colour it has.
 *
 * @param direction from the ground towards the light that throws the shadows
 * @param strength  how clearly shadows are visible: 0 on a dull day, 1 in bright sunshine, about 0.3 under the moon
 * @param color     colour of the direct light, around 1
 * @param sun       from the ground towards the sun or, at night, the moon, exactly where Minecraft draws it
 * @param day       0 at night, 1 by day, in between at dusk
 */
record SceneLight(Vector3f direction, double strength, Vector3f color, Vector3f sun, double day) {
    /** Below this height above the horizon the light throws no shadow, because the shadows would become endless. */
    private static final double LOWEST = 0.05;
    private static final double MOON_STRENGTH = 0.34;
    private static final Vector3f NOON = new Vector3f(1.06F, 1.00F, 0.90F);
    private static final Vector3f SUNSET = new Vector3f(1.38F, 0.74F, 0.36F);
    private static final Vector3f MOON = new Vector3f(0.62F, 0.78F, 1.12F);

    /**
     * Computes the light of this moment.
     *
     * @param sunDegrees  angle of the sun as Minecraft counts it: 0 is noon, 90 is sunset
     * @param moonDegrees the same for the moon
     * @param tilt        how far the light at noon comes from the south, in radians, see {@link #tilt}
     * @param overcast    0 for a clear sky, 1 if clouds or fog hide the sun
     */
    static SceneLight of(double sunDegrees, double moonDegrees, double tilt, double overcast) {
        Vector3f sun = celestial(sunDegrees, 0.0);
        Vector3f moon = celestial(moonDegrees, 0.0);
        double day = Maths.smooth(-0.14, 0.10, sun.y);
        double clear = 1.0 - Maths.clamp01(overcast);
        if (sun.y > 0.0F) {
            double strength = Maths.smooth(LOWEST, 0.22, sun.y) * clear;
            Vector3f color = new Vector3f(SUNSET).lerp(NOON, (float) Maths.smooth(0.05, 0.50, sun.y));
            return new SceneLight(celestial(sunDegrees, tilt), strength, color, sun, day);
        }
        double strength = Maths.smooth(LOWEST, 0.30, moon.y) * clear * MOON_STRENGTH * (1.0 - day);
        return new SceneLight(celestial(moonDegrees, tilt), strength, new Vector3f(MOON), moon, day);
    }

    /**
     * The sun of Minecraft passes exactly overhead, so that at noon no wall would have a shadow. The light therefore
     * comes a little from the south, more in winter than in summer. At sunrise and sunset there is no difference.
     */
    static double tilt(double winter, double summer) {
        return Math.toRadians(22.0 + 8.0 * winter - 6.0 * summer);
    }

    /** The same rotations that Minecraft uses to draw the sun, plus the tilt to the south (+Z). */
    static Vector3f celestial(double degrees, double tilt) {
        double angle = Math.toRadians(degrees);
        double height = Math.cos(angle);
        return new Vector3f((float) -Math.sin(angle), (float) (height * Math.cos(tilt)), (float) (height * Math.sin(tilt))).normalize();
    }

    /** How much clouds, fog, dust and falling water hide the sun, from 0 to 1. */
    static double overcast(double darkness, double precipitation, double fog, double dust) {
        double clear = (1.0 - Maths.smooth(0.15, 0.70, darkness)) * (1.0 - 0.92 * Maths.smooth(0.05, 0.55, precipitation))
                * (1.0 - 0.80 * Maths.smooth(0.20, 0.90, fog)) * (1.0 - 0.75 * dust);
        return 1.0 - clear;
    }
}

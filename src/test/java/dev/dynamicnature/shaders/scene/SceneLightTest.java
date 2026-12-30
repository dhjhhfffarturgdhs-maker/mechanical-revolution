package dev.dynamicnature.shaders.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SceneLightTest {
    private static SceneLight at(double sunDegrees) {
        return SceneLight.of(sunDegrees, sunDegrees + 180.0, SceneLight.tilt(0.0, 0.0), 0.0);
    }

    @Test
    void theSunRisesInTheEastAndSetsInTheWest() {
        assertTrue(SceneLight.celestial(-89.0, 0.0).x > 0.99F, "sunrise is east");
        assertTrue(SceneLight.celestial(0.0, 0.0).y > 0.99F, "noon is above");
        assertTrue(SceneLight.celestial(89.0, 0.0).x < -0.99F, "sunset is west");
    }

    @Test
    void atTheHorizonTheLightComesExactlyFromTheVisibleSun() {
        for (double degrees : new double[] {-88.0, 88.0}) {
            SceneLight light = at(degrees);
            assertTrue(light.direction().distance(light.sun()) < 0.03F, "the tilt must vanish at " + degrees);
        }
        assertTrue(at(0.0).direction().z > 0.2F, "at noon the light comes a little from the south");
    }

    @Test
    void winterShadowsAreLongerThanSummerShadows() {
        double winter = SceneLight.celestial(0.0, SceneLight.tilt(1.0, 0.0)).y;
        double summer = SceneLight.celestial(0.0, SceneLight.tilt(0.0, 1.0)).y;
        assertTrue(winter < summer - 0.05, "winter " + winter + ", summer " + summer);
    }

    @Test
    void shadowsNeverJump() {
        SceneLight before = at(-180.0);
        for (double degrees = -179.9; degrees <= 180.0; degrees += 0.1) {
            SceneLight now = at(degrees);
            assertTrue(Math.abs(now.strength() - before.strength()) < 0.03, "strength jumps at " + degrees);
            Vector3f turned = new Vector3f(now.direction()).sub(before.direction());
            // The sun hands over to the moon. Nobody may see it, so there must be no shadow at that moment.
            if (turned.length() > 0.01F) assertEquals(0.0, Math.max(now.strength(), before.strength()), 1.0e-9);
            before = now;
        }
    }

    @Test
    void cloudsAndFogTakeTheShadowsAway() {
        assertEquals(1.0, at(0.0).strength(), 1.0e-9);
        assertEquals(0.0, SceneLight.overcast(0.0, 0.0, 0.0, 0.0), 1.0e-9);
        assertEquals(1.0, SceneLight.overcast(1.0, 0.0, 0.0, 0.0), 1.0e-9);
        assertTrue(SceneLight.overcast(0.0, 0.8, 0.0, 0.0) > 0.9, "heavy rain");
        assertEquals(0.0, SceneLight.of(0.0, 180.0, 0.4, 1.0).strength(), 1.0e-9);
    }

    @Test
    void moonlightIsWeak() {
        double moon = at(180.0).strength();
        assertTrue(moon > 0.1 && moon < 0.5, "moon " + moon);
        assertEquals(0.0, at(180.0).day(), 1.0e-9);
        assertEquals(1.0, at(0.0).day(), 1.0e-9);
    }
}

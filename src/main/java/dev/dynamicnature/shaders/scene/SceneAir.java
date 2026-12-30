package dev.dynamicnature.shaders.scene;

import dev.dynamicnature.rendering.SkyPalette.Mood;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.util.Maths;

/**
 * What hangs in the air: clouds, mist, and sometimes a rainbow or northern lights. All values from 0 to 1.
 *
 * @param clouds  share of the sky that is covered
 * @param tower   how high the clouds pile up, 1 in a severe storm
 * @param mist    ground mist
 * @param rainbow visible opposite the sun, when it shines again while the ground is still wet
 * @param aurora  northern lights in clear winter nights
 */
record SceneAir(double clouds, double tower, double mist, double rainbow, double aurora) {
    private static final long CLOUD_SEED = 0xC10D5L;
    private static final long AURORA_SEED = 0xA0A0AL;
    private static final int DAY = 24_000;

    /**
     * @param mood     what the weather does to the sky
     * @param rain     rain at the camera
     * @param season   shares of the seasons
     * @param light    the light of this moment
     * @param wetness  how wet the ground is, see {@link GroundWater}
     * @param humidity of the biome
     * @param celsius  of the open air
     * @param wind     in metres per second
     * @param gameTime ticks since the world was made; all players see the same clouds because of it
     */
    static SceneAir of(Mood mood, double rain, SeasonBlend season, SceneLight light, double wetness, double humidity,
                       double celsius, double wind, long gameTime) {
        double falling = Maths.clamp01(rain + mood.snow());
        double fair = (0.26 + 0.30 * Maths.noise(CLOUD_SEED, gameTime / 9000.0, 0.5) + 0.07 * season.autumn()) * (1.0 - 0.55 * mood.heat());
        double clouds = Maths.lerp(Maths.smooth(0.04, 0.55, mood.darkness()), fair, 1.0);
        clouds = Math.max(clouds, 0.94 * Maths.smooth(0.0, 0.30, falling));
        double tower = Maths.clamp01(0.75 * mood.storm() + 0.45 * Maths.smooth(0.35, 0.95, mood.darkness()) + 0.5 * mood.tornado());

        double still = 1.0 - 0.75 * Maths.smooth(5.0, 15.0, wind);
        double damp = season.mix(0.75, 0.32, 1.0, 0.42) * Maths.smooth(0.10, 0.60, humidity);
        double steam = 0.40 * wetness * light.strength() * (light.day() > 0.5 ? 1.0 : 0.0) * (1.0 - falling);
        double mist = 0.62 * dawn(light) * damp * still + 0.16 * (1.0 - light.day()) * damp * still
                + 0.85 * mood.fog() + 0.24 * falling + steam;

        double lowSun = light.day() * (1.0 - Maths.smooth(0.50, 0.68, light.sun().y));
        double rainbow = Maths.smooth(0.12, 0.40, wetness) * (1.0 - Maths.smooth(0.05, 0.40, rain)) * light.strength() * lowSun * (1.0 - mood.snow());
        return new SceneAir(Maths.clamp01(clouds), tower, Maths.clamp01(mist), Maths.clamp01(rainbow),
                aurora(season, light, clouds, celsius, gameTime));
    }

    /** 1 shortly after sunrise, when mist lies in the valleys. The sun rises in the east (+X). */
    private static double dawn(SceneLight light) {
        if (light.sun().x <= 0.0F || light.day() < 0.02) return 0.0;
        return light.day() * (1.0 - Maths.smooth(0.18, 0.62, light.sun().y));
    }

    /** Not every winter night has northern lights, and none has them from dusk till dawn. */
    private static double aurora(SeasonBlend season, SceneLight light, double clouds, double celsius, long gameTime) {
        double cold = Maths.smooth(2.0, -10.0, celsius) * (0.35 + 0.65 * season.winter());
        if (cold <= 0.0 || light.day() > 0.35) return 0.0;
        long night = Math.floorDiv(gameTime + DAY / 4, DAY);
        double luck = Maths.smooth(0.42, 0.62, Maths.hash01(AURORA_SEED, (int) night, 0));
        double waves = 0.35 + 0.65 * Maths.noise(AURORA_SEED, gameTime / 700.0, 3.5);
        return Maths.clamp01(cold * luck * waves * (1.0 - light.day() / 0.35) * (1.0 - Maths.smooth(0.55, 0.90, clouds)));
    }
}

package dev.dynamicnature.configuration;

import java.util.Locale;

/**
 * All settings that only change what one player sees and hears. Like {@link NatureSettings}, the object is replaced as
 * a whole when the file changes.
 *
 * @param particleDensity     multiplies the number of particles
 * @param maxParticles        most new particles per tick, whatever happens
 * @param effectDistance      distance in blocks in which particles appear
 * @param fallingLeaves       leaves fall from trees
 * @param windParticles       dust, grass and snow fly in strong wind
 * @param rainSplashes        drops splash on the ground
 * @param stormClouds         dark cloud banks above storms and tornadoes
 * @param slantedRain         rain and snow lean with the wind
 * @param fog                 multiplies the thickness of the fog
 * @param skyColors           weather and seasons tint sky, clouds and light
 * @param foliageColors       leaves and grass change with the seasons
 * @param leaningPlants       grass, flowers and crops lean with the wind
 * @param cameraShake         shaking near a tornado, 0 switches it off
 * @param volume              multiplies all sounds of the mod
 * @param hud                 whether the display is shown
 * @param hudCorner           corner of the screen for the display
 * @param hudX                distance from that corner
 * @param hudY                distance from that corner
 * @param fahrenheit          show degrees Fahrenheit instead of Celsius
 * @param hudSeason           show the date
 * @param hudWeather          show the weather and the wind
 * @param adaptive            create fewer particles while the frame rate is low
 * @param targetFps           frame rate the adaptive mode tries to keep
 * @param recolorPerTick      chunk sections that are redrawn per tick when leaves change colour
 * @param shaders             how to behave together with a shader mod
 * @param scene               the shaders that belong to this mod
 */
public record ClientSettings(
        double particleDensity, int maxParticles, int effectDistance, boolean fallingLeaves, boolean windParticles,
        boolean rainSplashes, boolean stormClouds, boolean slantedRain, double fog, boolean skyColors,
        boolean foliageColors, boolean leaningPlants, double cameraShake, double volume, boolean hud, Corner hudCorner,
        int hudX, int hudY, boolean fahrenheit, boolean hudSeason, boolean hudWeather, boolean adaptive, int targetFps,
        int recolorPerTick, Shaders shaders, SceneSettings scene) {

    public static final ClientSettings DEFAULT = new ClientSettings(
            1.0, 160, 40, true, true, true, true, true, 1.0, true, true, true, 0.5, 1.0, true, Corner.TOP_LEFT, 6, 6,
            false, true, true, true, 45, 6, Shaders.AUTOMATIC, SceneSettings.DEFAULT);

    private static volatile ClientSettings current = DEFAULT;

    public static ClientSettings get() {
        return current;
    }

    static void set(ClientSettings settings) {
        current = settings;
    }

    public enum Corner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT;

        public boolean right() {
            return this == TOP_RIGHT || this == BOTTOM_RIGHT;
        }

        public boolean bottom() {
            return this == BOTTOM_LEFT || this == BOTTOM_RIGHT;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Shaders {
        /** Uses the simple, compatible effects while a shader pack is active, and all effects otherwise. */
        AUTOMATIC,
        /** Always uses the simple effects, for shader mods that cannot be detected. */
        COMPATIBLE,
        /** Always uses all effects, even with a shader pack. */
        ALL_EFFECTS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}

package dev.dynamicnature.configuration;

import dev.dynamicnature.configuration.ConfigFile.Choice;
import dev.dynamicnature.configuration.ConfigFile.Decimal;
import dev.dynamicnature.configuration.ConfigFile.Flag;
import dev.dynamicnature.configuration.ConfigFile.Whole;

/** The file {@code config/dynamicnature-client.toml}: picture, sound and display of one player. */
public final class ClientConfig {
    private static final ConfigFile.Builder BUILDER = new ConfigFile.Builder();
    private static final String KEY = "config.dynamicnature.client.";

    static {
        BUILDER.section("effects", "What you see and hear", KEY);
    }

    public static final Decimal PARTICLE_DENSITY = BUILDER.number("particleDensity", "Multiplies the number of particles", 1.0, 0.0, 2.0);
    public static final Whole MAX_PARTICLES = BUILDER.number("maxParticles", "Most new particles per tick", 160, 0, 600);
    public static final Whole EFFECT_DISTANCE = BUILDER.number("effectDistance", "Distance in blocks in which particles appear", 40, 12, 96);
    public static final Flag FALLING_LEAVES = BUILDER.flag("fallingLeaves", "Leaves fall from trees", true);
    public static final Flag WIND_PARTICLES = BUILDER.flag("windParticles", "Dust, grass and snow fly in strong wind", true);
    public static final Flag RAIN_SPLASHES = BUILDER.flag("rainSplashes", "Rain drops splash on the ground", true);
    public static final Flag STORM_CLOUDS = BUILDER.flag("stormClouds", "Dark cloud banks above storms and tornadoes", true);
    public static final Flag SLANTED_RAIN = BUILDER.flag("slantedRain", "Rain and snow lean with the wind", true);
    public static final Decimal FOG = BUILDER.number("fog", "Multiplies the thickness of the fog. 0 = no fog from this mod", 1.0, 0.0, 1.5);
    public static final Flag SKY_COLORS = BUILDER.flag("skyColors", "Weather and seasons tint sky, clouds and light", true);
    public static final Flag FOLIAGE_COLORS = BUILDER.flag("foliageColors", "Leaves and grass change with the seasons", true);
    public static final Flag LEANING_PLANTS = BUILDER.flag("leaningPlants", "Grass, flowers and crops lean with the wind", true);
    public static final Decimal CAMERA_SHAKE = BUILDER.number("cameraShake", "Shaking near a tornado. 0 = off", 0.5, 0.0, 1.0);
    public static final Decimal VOLUME = BUILDER.number("volume", "Multiplies the volume of all sounds of this mod", 1.0, 0.0, 1.5);

    static {
        BUILDER.section("hud", "The display with thermometer, date and weather", KEY);
    }

    public static final Flag HUD = BUILDER.flag("hud", "Show the display", true);
    public static final Choice<ClientSettings.Corner> HUD_CORNER = BUILDER.choice("hudCorner",
            "Corner of the screen", ClientSettings.Corner.TOP_LEFT);
    public static final Whole HUD_X = BUILDER.number("hudX", "Distance from the side", 6, 0, 400);
    public static final Whole HUD_Y = BUILDER.number("hudY", "Distance from the top or bottom", 6, 0, 400);
    public static final Flag FAHRENHEIT = BUILDER.flag("fahrenheit", "Show degrees Fahrenheit instead of Celsius", false);
    public static final Flag HUD_SEASON = BUILDER.flag("hudSeason", "Show the date", true);
    public static final Flag HUD_WEATHER = BUILDER.flag("hudWeather", "Show the weather and the wind", true);

    static {
        BUILDER.section("scene", "The shaders that belong to this mod. They need no other mod", KEY);
    }

    public static final Choice<SceneQuality> SCENE_QUALITY = BUILDER.choice("sceneQuality",
            "How detailed the shaders are. Lower is faster", SceneQuality.MEDIUM);
    public static final Flag SCENE_SHADOWS = BUILDER.flag("sceneShadows", "Blocks and leaves throw shadows", true);
    public static final Flag SCENE_WATER = BUILDER.flag("sceneWater", "Water and puddles mirror the world", true);
    public static final Flag SCENE_CLOUDS = BUILDER.flag("sceneClouds", "Soft clouds that follow the weather, instead of Minecraft's flat ones", true);
    public static final Decimal SCENE_MIST = BUILDER.number("sceneMist", "Multiplies ground mist and light shafts. 0 = off", 1.0, 0.0, 2.0);
    public static final Decimal SCENE_GLOW = BUILDER.number("sceneGlow", "Multiplies the glow around bright things. 0 = off", 1.0, 0.0, 2.0);
    public static final Decimal SCENE_COLORS = BUILDER.number("sceneColors", "How strongly season and weather colour the picture. 0 = not at all", 1.0, 0.0, 1.5);
    public static final Flag SCENE_LENS = BUILDER.flag("sceneLens", "Rain drops in the view and shimmering air in the heat", true);

    static {
        BUILDER.section("performance", "Frame rate and shader mods", KEY);
    }

    public static final Flag ADAPTIVE = BUILDER.flag("adaptiveParticles", "Create fewer particles while the frame rate is low", true);
    public static final Whole TARGET_FPS = BUILDER.number("targetFps", "Frame rate the adaptive mode tries to keep", 45, 20, 144);
    public static final Whole RECOLOR_PER_TICK = BUILDER.number("recolorPerTick",
            "Chunk sections redrawn per tick while leaves change colour or plants lean. Lower is smoother", 6, 1, 64);
    public static final Choice<ClientSettings.Shaders> SHADERS = BUILDER.choice("shaders",
            "AUTOMATIC = simple effects while a shader pack is active, COMPATIBLE = always simple, ALL_EFFECTS = always everything", ClientSettings.Shaders.AUTOMATIC);

    public static final ConfigFile FILE = BUILDER.build();

    private ClientConfig() {}

    static ClientSettings read() {
        return new ClientSettings(
                PARTICLE_DENSITY.get(), MAX_PARTICLES.get(), EFFECT_DISTANCE.get(), FALLING_LEAVES.get(),
                WIND_PARTICLES.get(), RAIN_SPLASHES.get(), STORM_CLOUDS.get(), SLANTED_RAIN.get(), FOG.get(),
                SKY_COLORS.get(), FOLIAGE_COLORS.get(), LEANING_PLANTS.get(), CAMERA_SHAKE.get(), VOLUME.get(), HUD.get(), HUD_CORNER.get(),
                HUD_X.get(), HUD_Y.get(), FAHRENHEIT.get(), HUD_SEASON.get(), HUD_WEATHER.get(), ADAPTIVE.get(),
                TARGET_FPS.get(), RECOLOR_PER_TICK.get(), SHADERS.get(),
                new SceneSettings(SCENE_QUALITY.get(), SCENE_SHADOWS.get(), SCENE_WATER.get(), SCENE_CLOUDS.get(), SCENE_MIST.get(),
                        SCENE_GLOW.get(), SCENE_COLORS.get(), SCENE_LENS.get()));
    }
}

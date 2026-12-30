package dev.dynamicnature.shaders.scene;

import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.configuration.SceneSettings;
import dev.dynamicnature.rendering.AtmosphereLayers;
import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.rendering.LocalWeather;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.rendering.SkyPalette.Mood;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.shaders.scene.SceneFrame.Row;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Looks at the world and the weather, and translates them into the numbers that the shaders need. */
final class SceneObserver {
    private static final double CLOUD_SPEED = 1.7;
    private static final double MIST_AT_GROUND = 0.014;
    private static final double MIST_THINNING = 1.0 / 11.0;
    private static final int LOOK_AROUND = 40;
    private static final int HOUR = 20 * 3600;

    private final GroundWater puddles = new GroundWater();
    private double driftX;
    private double driftZ;
    private double driftBeforeX;
    private double driftBeforeZ;
    private double valley = Double.NaN;
    private double valleyTarget;
    private double celsius = ClimateZone.TEMPERATE.celsius();
    private double humidity = ClimateZone.TEMPERATE.humidity();
    private int ticks;
    private SceneLight light = SceneLight.of(0.0, 180.0, 0.0, 0.0);

    /** The light of the last picture. */
    SceneLight light() {
        return light;
    }

    void forget() {
        puddles.clear();
        valley = Double.NaN;
    }

    /** Everything that changes slowly is computed once per tick. */
    void tick(ClientLevel level, Vec3 camera) {
        LocalWeather weather = ClientNature.get().weather();
        BlockPos pos = BlockPos.containing(camera);
        if (ticks++ % 20 == 0 || Double.isNaN(valley)) lookAround(level, pos);
        valley = Double.isNaN(valley) ? valleyTarget : Maths.approach(valley, valleyTarget, 0.15);

        double rain = rain(level, weather, 1.0F);
        puddles.tick(rain, weather.get(Value.SNOW), weather.get(Value.HEAT), light.strength() * light.day(), weather.windSpeed());
        driftBeforeX = driftX;
        driftBeforeZ = driftZ;
        // Even on a calm day the clouds move a little.
        driftX -= (weather.get(Value.WIND_X) * CLOUD_SPEED + 0.4) / 20.0;
        driftZ -= weather.get(Value.WIND_Z) * CLOUD_SPEED / 20.0;
    }

    private void lookAround(ClientLevel level, BlockPos pos) {
        ClimateZone zone = LocalClimate.zone(level, pos);
        SeasonBlend season = ClientNature.get().snapshot().date().blend();
        celsius = LocalClimate.openAir(level, pos, zone, season);
        humidity = zone.humidity();
        // Mist collects in the lowest place nearby.
        int lowest = Integer.MAX_VALUE;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                lowest = Math.min(lowest, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX() + x * LOOK_AROUND, pos.getZ() + z * LOOK_AROUND));
            }
        }
        valleyTarget = lowest;
    }

    /** Computes the light and writes all numbers except those of the shadow maps. */
    void observe(SceneFrame frame, Minecraft minecraft, ClientLevel level, CameraRenderState eyes, float partialTick, SceneSettings settings) {
        ClientNature nature = ClientNature.get();
        LocalWeather weather = nature.weather();
        SeasonBlend season = nature.snapshot().date().blend();
        Mood mood = AtmosphereLayers.mood();
        Camera camera = minecraft.gameRenderer.getMainCamera();
        EnvironmentAttributeProbe probe = camera.attributeProbe();
        boolean sky = hasSky(level);
        double rain = sky ? rain(level, weather, partialTick) : 0.0;
        double wetness = puddles.amount(partialTick);
        double hidden = SceneLight.overcast(mood.darkness(), rain + mood.snow(), mood.fog(), mood.dust());

        light = SceneLight.of(probe.getValue(EnvironmentAttributes.SUN_ANGLE, partialTick), probe.getValue(EnvironmentAttributes.MOON_ANGLE, partialTick),
                SceneLight.tilt(season.winter(), season.summer()), hidden);
        SceneAir air = SceneAir.of(mood, rain, season, light, wetness, humidity, celsius, weather.windSpeed(), level.getGameTime());

        Vec3 position = eyes.pos;
        double viewDistance = minecraft.options.getEffectiveRenderDistance() * 16.0;
        double shine = sky ? 1.0 : 0.0;
        frame.cameraToWorld.rotation(eyes.orientation);
        frame.set(Row.CAMERA_POSITION, SceneFrame.wrap(position.x), position.y, SceneFrame.wrap(position.z), viewDistance);
        frame.set(Row.LIGHT_DIRECTION, light.direction(), light.strength() * shine);
        frame.set(Row.LIGHT_COLOR, light.color(), sky ? light.day() : 0.5);
        double halo = (light.day() > 0.02 ? 1.0 : 0.25) * (1.0 - 0.9 * hidden) * shine;
        frame.set(Row.SUN_DIRECTION, light.sun(), light.sun().y > -0.05F ? halo : 0.0);
        frame.setColor(Row.SKY_COLOR, probe.getValue(EnvironmentAttributes.SKY_COLOR, partialTick), hidden);
        frame.setColor(Row.CLOUD_COLOR, probe.getValue(EnvironmentAttributes.CLOUD_COLOR, partialTick), sky && settings.clouds() ? air.clouds() : 0.0);
        frame.set(Row.CLOUD_LAYER, probe.getValue(EnvironmentAttributes.CLOUD_HEIGHT, partialTick), Maths.lerp(air.tower(), 46.0, 96.0),
                SceneFrame.wrap(Maths.lerp(partialTick, driftBeforeX, driftX)), SceneFrame.wrap(Maths.lerp(partialTick, driftBeforeZ, driftZ)));

        frame.set(Row.AIR, rain, mood.snow(), mood.fog(), mood.dust());
        frame.set(Row.STORM, mood.darkness(), mood.storm(), mood.heat(), mood.tornado());
        frame.set(Row.SEASON, season.spring(), season.summer(), season.autumn(), season.winter());
        frame.set(Row.GROUND, wetness * shine, Maths.smooth(1.5, -3.0, celsius) * shine, air.rainbow() * shine, air.aurora() * shine);
        double surface = weather.get(Value.SURFACE, partialTick);
        boolean active = nature.isActive();
        double mist = sky ? air.mist() * MIST_AT_GROUND * settings.mist() * (active ? surface : 1.0) : 0.0;
        frame.set(Row.MIST, mist, valley, MIST_THINNING, Math.min(settings.mist(), 1.5) * shine);

        frame.set(Row.CLOCK, (level.getGameTime() % HOUR + partialTick) / 20.0, 0.0, 0.0, 0.0);
        frame.set(Row.PLACE, medium(camera), active ? weather.get(Value.OUTDOORS, partialTick) : 1.0, active ? surface : 1.0, shine);
        frame.set(Row.EFFECTS, settings.water() ? 1.0 : 0.0, settings.glow(), settings.colors(), settings.lens() ? 1.0 : 0.0);
    }

    /** Fills in what is known about the two shadow maps. A map that is missing gets the size 0. */
    static void describeMaps(SceneFrame frame, Vec3 camera, ShadowMap sun, ShadowMap roofs, double ready, SceneQuality quality) {
        ShadowView sunView = sun.view();
        ShadowView roofView = roofs.view();
        if (sunView != null) frame.sunMap.set(sunView.toMap(camera.x, camera.y, camera.z));
        if (roofView != null) frame.skyMap.set(roofView.toMap(camera.x, camera.y, camera.z));
        frame.set(Row.SHADOWS, sun.pixelSize(), quality.shadowRadius(), roofView == null ? 0.0 : roofs.pixelSize(), sunView == null ? 0.0 : ready);
    }

    /** Only the normal world has a sun. In the Nether and the End, only glow and colours are drawn. */
    static boolean hasSky(ClientLevel level) {
        return level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD;
    }

    /** Without the mod on the server, Minecraft's own rain is used. */
    private static double rain(ClientLevel level, LocalWeather weather, float partialTick) {
        return ClientNature.get().isActive() ? weather.get(Value.RAIN, partialTick) : level.getRainLevel(partialTick);
    }

    /** What is in front of the eyes: 0 air, 1 water, 2 lava, 3 anything else that should stay as it is. */
    private static int medium(Camera camera) {
        if (camera.entity() instanceof LivingEntity viewer && (viewer.hasEffect(MobEffects.BLINDNESS) || viewer.hasEffect(MobEffects.DARKNESS))) return 3;
        return switch (camera.getFluidInCamera()) {
            case WATER -> 1;
            case LAVA -> 2;
            case POWDER_SNOW -> 3;
            default -> 0;
        };
    }
}

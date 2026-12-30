package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.particles.NatureParticles;
import dev.dynamicnature.particles.ParticleBudget;
import dev.dynamicnature.particles.WeatherParticle;
import dev.dynamicnature.registry.ModParticles;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.shaders.ShaderSupport;
import dev.dynamicnature.shaders.scene.SceneShaders;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.util.Colors;
import dev.dynamicnature.util.Maths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Falling leaves, dust, blown snow, splashes, mist and storm clouds.
 *
 * <p>The principle is always the same: every tick, try a few random places around the camera. If a place fits (there is
 * a leaf above air, or loose snow in the wind), one particle appears there. Nothing is searched and nothing is stored.</p>
 */
final class AmbientEffects {
    private static final double CLOUD_RADIUS = 120.0;
    private static final double CLOUD_HEIGHT = 68.0;

    private AmbientEffects() {}

    static void tick(Minecraft minecraft, ClientLevel level, Vec3 camera) {
        ClientNature nature = ClientNature.get();
        if (!nature.isActive()) return;
        ClientSettings settings = ClientSettings.get();
        LocalWeather weather = nature.weather();
        RandomSource random = level.getRandom();
        // Deep in a cave there is neither wind nor rain.
        if (weather.get(Value.SURFACE) < 0.35) return;

        if (settings.fallingLeaves()) leaves(minecraft, level, camera, nature, random);
        if (settings.windParticles()) wind(level, camera, weather, random);
        if (settings.rainSplashes()) rain(level, camera, weather, random);
        // The built-in shaders draw the whole storm sky, so the single clouds would only be in the way.
        boolean simpleSky = ShaderSupport.useCompatibleEffects() || SceneShaders.drawsClouds();
        if (settings.stormClouds() && !simpleSky) clouds(minecraft, level, camera, weather, random);
    }

    private static void leaves(Minecraft minecraft, ClientLevel level, Vec3 camera, ClientNature nature, RandomSource random) {
        SeasonBlend season = nature.snapshot().date().blend();
        LocalWeather weather = nature.weather();
        double seasonal = season.mix(0.05, 0.04, 1.0, 0.03);
        double torn = Maths.smooth(10.0, 28.0, weather.windSpeed()) * season.mix(0.5, 0.5, 1.2, 0.2);
        int attempts = attempts(70.0 * Math.max(0.25, seasonal), random);
        int radius = Math.min(28, ClientSettings.get().effectDistance());
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = BlockPos.containing(
                    camera.x + (random.nextDouble() * 2.0 - 1.0) * radius,
                    camera.y + random.nextDouble() * 22.0 - 5.0,
                    camera.z + (random.nextDouble() * 2.0 - 1.0) * radius);
            BlockState state = level.getBlockState(pos);
            if (!state.is(BlockTags.LEAVES) || !level.getBlockState(pos.below()).isAir()) continue;

            double seasonality = LocalClimate.zone(level, pos).seasonality();
            double chance = Maths.lerp(Maths.smooth(0.40, 0.75, seasonality), 0.04, seasonal) + torn;
            // Needles do not fall like leaves.
            if (state.is(Blocks.SPRUCE_LEAVES)) chance *= 0.08;
            if (random.nextDouble() > chance) continue;
            WeatherParticle leaf = NatureParticles.spawn(ModParticles.LEAF,
                    pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble());
            if (leaf != null) leaf.color(leafColor(minecraft, level, pos, state, random));
        }
    }

    private static int leafColor(Minecraft minecraft, ClientLevel level, BlockPos pos, BlockState state, RandomSource random) {
        int color = minecraft.getBlockColors().getColor(state, level, pos, 0);
        // Cherry and azalea leaves have no tint. The colour of the block on a map is a good replacement.
        if (color == -1) color = state.getMapColor(level, pos).col | 0xFF000000;
        return Colors.scaleRgb(color, 0.80 + random.nextDouble() * 0.30);
    }

    private static void wind(ClientLevel level, Vec3 camera, LocalWeather weather, RandomSource random) {
        double speed = weather.windSpeed();
        double strength = Maths.smooth(9.0, 26.0, speed);
        double dust = weather.get(Value.DUST);
        boolean wet = weather.get(Value.RAIN) > 0.1;
        if (wet || strength <= 0.0 && dust <= 0.05) return;

        int radius = Math.min(26, ClientSettings.get().effectDistance());
        // Particles start on the side the wind comes from, so that they fly past the camera.
        double upwindX = speed > 0.1 ? -weather.get(Value.WIND_X) / speed * radius * 0.4 : 0.0;
        double upwindZ = speed > 0.1 ? -weather.get(Value.WIND_Z) / speed * radius * 0.4 : 0.0;
        int attempts = attempts(9.0 * strength + 26.0 * dust, random);
        for (int i = 0; i < attempts; i++) {
            double x = camera.x + upwindX + (random.nextDouble() * 2.0 - 1.0) * radius;
            double z = camera.z + upwindZ + (random.nextDouble() * 2.0 - 1.0) * radius;
            BlockPos above = surface(level, x, z);
            if (Math.abs(above.getY() - camera.y) > 24.0) continue;

            BlockState top = level.getBlockState(above);
            BlockState ground = level.getBlockState(above.below());
            boolean snowy = top.is(Blocks.SNOW) || ground.is(BlockTags.SNOW);
            if (snowy) {
                WeatherParticle snow = NatureParticles.spawn(ModParticles.SNOW_DRIFT, x, above.getY() + 0.2 + random.nextDouble() * 1.8, z);
                if (snow != null) snow.color(0xFFF2F6FA);
            } else if (isLoose(ground) || ground.is(BlockTags.DIRT) && random.nextInt(8) == 0) {
                double height = random.nextDouble() * (1.0 + 7.0 * dust);
                WeatherParticle grain = NatureParticles.spawn(ModParticles.DUST, x, above.getY() + 0.1 + height, z);
                if (grain != null) grain.color(Colors.scaleRgb(ground.getMapColor(level, above.below()).col | 0xFF000000, 0.92)).opacity(0.25 + 0.35 * dust);
            }
        }
    }

    private static boolean isLoose(BlockState ground) {
        return ground.is(BlockTags.SAND) || ground.is(Blocks.GRAVEL) || ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT)
                || ground.is(Blocks.DIRT_PATH) || ground.is(Blocks.FARMLAND);
    }

    private static void rain(ClientLevel level, Vec3 camera, LocalWeather weather, RandomSource random) {
        double rain = weather.get(Value.RAIN);
        double heavy = Maths.smooth(0.35, 1.0, rain);
        if (heavy <= 0.0) return;

        int splashes = attempts(22.0 * heavy, random);
        for (int i = 0; i < splashes; i++) {
            double x = camera.x + gaussian(random) * 9.0;
            double z = camera.z + gaussian(random) * 9.0;
            BlockPos above = surface(level, x, z);
            if (Math.abs(above.getY() - camera.y) < 12.0) NatureParticles.spawn(ModParticles.SPLASH, x, above.getY() + 0.05, z);
        }
        // The built-in shaders have mist of their own.
        if (SceneShaders.isActive()) return;
        int mist = attempts(1.4 * Maths.smooth(0.7, 1.0, rain), random);
        for (int i = 0; i < mist; i++) {
            double x = camera.x + (random.nextDouble() * 2.0 - 1.0) * 22.0;
            double z = camera.z + (random.nextDouble() * 2.0 - 1.0) * 22.0;
            BlockPos above = surface(level, x, z);
            if (Math.abs(above.getY() - camera.y) > 16.0) continue;
            WeatherParticle cloud = NatureParticles.spawn(ModParticles.MIST, x, above.getY() + 0.8, z);
            if (cloud != null) cloud.color(0xFFB4BEC8);
        }
    }

    /** Large, dark, soft clouds that drift below the normal ones while a storm is near. */
    private static void clouds(Minecraft minecraft, ClientLevel level, Vec3 camera, LocalWeather weather, RandomSource random) {
        // Near a tornado there are fewer, because they must not hide it.
        double amount = Maths.smooth(0.45, 0.95, weather.get(Value.DARKNESS)) * (1.0 - 0.6 * weather.get(Value.TORNADO));
        // For a moment lightning makes the sky white. Clouds of that colour would stay for half a minute.
        if (amount <= 0.0 || level.getSkyFlashTime() > 0) return;
        int sky = skyColor(minecraft);
        int attempts = attempts(0.55 * amount, random);
        for (int i = 0; i < attempts; i++) {
            double angle = random.nextDouble() * Maths.TWO_PI;
            double distance = Math.sqrt(random.nextDouble()) * CLOUD_RADIUS;
            double base = Math.max(camera.y + CLOUD_HEIGHT * 0.7, level.getSeaLevel() + CLOUD_HEIGHT);
            WeatherParticle cloud = NatureParticles.spawn(ModParticles.STORM_CLOUD,
                    camera.x + Math.cos(angle) * distance, base + random.nextDouble() * 14.0, camera.z + Math.sin(angle) * distance);
            // Some are a little lighter than the sky, most are darker.
            if (cloud != null) cloud.color(Colors.scaleRgb(sky, 0.68 + random.nextDouble() * 0.54)).opacity(0.35 + 0.30 * amount);
        }
    }

    /** The colour of the sky at this moment, with weather and time of day. */
    static int skyColor(Minecraft minecraft) {
        return minecraft.gameRenderer.getMainCamera().attributeProbe().getValue(EnvironmentAttributes.SKY_COLOR, 1.0F);
    }

    private static BlockPos surface(ClientLevel level, double x, double z) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        return new BlockPos(blockX, level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ), blockZ);
    }

    /** Turns an average such as 0.3 into whole numbers: mostly 0, but 1 in three of ten ticks. */
    static int attempts(double average, RandomSource random) {
        double scaled = average * ParticleBudget.density();
        int whole = (int) scaled;
        return random.nextDouble() < scaled - whole ? whole + 1 : whole;
    }

    private static double gaussian(RandomSource random) {
        return Maths.clamp(random.nextGaussian(), -2.0, 2.0);
    }
}

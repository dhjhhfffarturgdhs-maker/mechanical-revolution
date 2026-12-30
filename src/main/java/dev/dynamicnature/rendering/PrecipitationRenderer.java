package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.shaders.ShaderSupport;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.Precipitation;
import dev.dynamicnature.weather.WindGusts;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.WeatherRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Replaces Minecraft's drawing of rain and snow, see {@code prepare} in {@link ClientEvents}.
 *
 * <p>Differences to vanilla: the season decides between rain and snow, heavy weather has more strips, snow drifts, and
 * everything leans with the wind. The strips themselves are still drawn by vanilla, so shader mods recognise them.</p>
 */
public final class PrecipitationRenderer extends WeatherEffectRenderer {
    /** Fall speed of rain in metres per second as far as the slope is concerned. Slower than real, because it looks better. */
    private static final double RAIN_FALL = 17.0;
    private static final double SNOW_FALL = 11.0;
    private static final double STEEPEST = 1.15;
    /** Heavy rain in Minecraft's strong blue looks like a neon sign. */
    private static final int RAIN_TINT = 0xFFEDF0BE;
    private static final int WHITE = 0xFFFFFFFF;

    private final KindCache kinds = new KindCache();
    private float slopeX;
    private float slopeZ;

    @Override
    public void extractRenderState(Level level, int ticks, float partialTick, Vec3 camera, WeatherRenderState state) {
        ClientNature nature = ClientNature.get();
        slopeX = 0.0F;
        slopeZ = 0.0F;
        if (!nature.isActive()) {
            super.extractRenderState(level, ticks, partialTick, camera, state);
            return;
        }
        LocalWeather weather = nature.weather();
        state.intensity = (float) weather.precipitation(partialTick);
        if (state.intensity <= 0.0F) return;

        state.radius = Minecraft.getInstance().options.weatherRadius().get();
        lean(level, weather, partialTick);

        boolean dense = state.intensity > 0.7F && !ShaderSupport.useCompatibleEffects() && ClientSettings.get().particleDensity() > 0.5;
        int cameraX = Mth.floor(camera.x);
        int cameraY = Mth.floor(camera.y);
        int cameraZ = Mth.floor(camera.z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = cameraZ - state.radius; z <= cameraZ + state.radius; z++) {
            for (int x = cameraX - state.radius; x <= cameraX + state.radius; x++) {
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                int bottom = Math.max(cameraY - state.radius, ground);
                int top = Math.max(cameraY + state.radius, ground);
                if (top == bottom) continue;

                Precipitation kind = kinds.at(level, nature.snapshot(), x, Math.max(cameraY, ground), z, ticks);
                if (kind == Precipitation.NONE) continue;
                int light = LevelRenderer.getLightColor(level, pos.set(x, Math.max(cameraY, ground), z));
                addStrip(state, kind, x, bottom, top, z, light, ticks, partialTick, 0);
                if (dense) addStrip(state, kind, x, bottom, top, z, light, ticks, partialTick, 1);
            }
        }
    }

    private void lean(Level level, LocalWeather weather, float partialTick) {
        if (!ClientSettings.get().slantedRain()) return;
        double fall = weather.get(Value.SNOW) > weather.get(Value.RAIN) ? SNOW_FALL : RAIN_FALL;
        double gust = WindGusts.factor((level.getGameTime() + partialTick) / 20.0);
        // Below a roof the strips outside must not lean into the room.
        double factor = gust / fall * Maths.lerp(weather.get(Value.OUTDOORS, partialTick), 0.25, 1.0);
        double x = weather.get(Value.WIND_X, partialTick) * factor;
        double z = weather.get(Value.WIND_Z, partialTick) * factor;
        double steepness = Math.hypot(x, z);
        double limit = steepness > STEEPEST ? STEEPEST / steepness : 1.0;
        slopeX = (float) (x * limit);
        slopeZ = (float) (z * limit);
    }

    /** One strip of falling rain or snow. Every column has its own speed and phase, so that no pattern is visible. */
    private static void addStrip(WeatherRenderState state, Precipitation kind, int x, int bottom, int top, int z, int light,
                                 int ticks, float partialTick, int layer) {
        double chance = Maths.hash01(0x5EED + layer, x, z);
        double other = Maths.hash01(0xF1A + layer, x, z);
        double time = (ticks & 0xFFFF) + partialTick;
        if (kind == Precipitation.RAIN) {
            double fall = -(time * (0.105 + 0.045 * chance) + other * 32.0) % 32.0;
            state.rainColumns.add(new ColumnInstance(x, z, bottom, top, (float) other, (float) fall, light));
        } else {
            double fall = -(time * (0.007 + 0.010 * chance) + other * 32.0) % 32.0;
            double drift = other + Math.sin(time * 0.012 + chance * 6.28) * 0.35;
            state.snowColumns.add(new ColumnInstance(x, z, bottom, top, (float) drift, (float) fall, light));
        }
    }

    @Override
    public void render(MultiBufferSource buffers, Vec3 camera, WeatherRenderState state) {
        if (!ClientNature.get().isActive()) {
            super.render(buffers, camera, state);
            return;
        }
        int tint = state.snowColumns.isEmpty() ? RAIN_TINT : WHITE;
        super.render(type -> new SlantedVertices(buffers.getBuffer(type), slopeX, slopeZ, tint), camera, state);
    }

    /** Vanilla makes the drops on the ground and the sound of rain here. Both are wrong in snow and below a dry storm cloud. */
    @Override
    public void tickRainParticles(ClientLevel level, Camera camera, int ticks, ParticleStatus status, int radius) {
        ClientNature nature = ClientNature.get();
        double rain = nature.weather().get(Value.RAIN);
        if (nature.isActive() && (rain < 0.05 || nature.weather().get(Value.SNOW) > rain)) return;
        super.tickRainParticles(level, camera, ticks, status, radius);
    }

    /**
     * Remembers for about 4000 columns whether it rains or snows there. Without it, every frame would look up the biome
     * and the temperature of hundreds of columns.
     */
    private static final class KindCache {
        private static final int SIZE = 64;
        private static final int VALID_TICKS = 40;

        private final long[] keys = new long[SIZE * SIZE];
        private final int[] expires = new int[SIZE * SIZE];
        private final Precipitation[] kinds = new Precipitation[SIZE * SIZE];

        Precipitation at(Level level, NatureSnapshot nature, int x, int y, int z, int ticks) {
            int index = (x & SIZE - 1) + (z & SIZE - 1) * SIZE;
            long key = (long) x << 32 | z & 0xFFFFFFFFL;
            if (kinds[index] != null && keys[index] == key && expires[index] - ticks > 0) return kinds[index];

            BlockPos pos = new BlockPos(x, y, z);
            ClimateZone zone = LocalClimate.zone(level, pos);
            double celsius = LocalClimate.openAir(level, pos, zone, nature.date().blend());
            kinds[index] = nature.sample(zone, celsius, x, z).kind();
            keys[index] = key;
            // Different columns expire at different moments, so the work is spread over many frames.
            expires[index] = ticks + VALID_TICKS + (int) (Maths.hash01(1L, x, z) * VALID_TICKS);
            return kinds[index];
        }
    }
}

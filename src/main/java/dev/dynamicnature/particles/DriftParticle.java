package dev.dynamicnature.particles;

import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.rendering.LocalWeather;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.shaders.ShaderSupport;
import dev.dynamicnature.shaders.scene.SceneShaders;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Everything that is simply carried by the wind: dust, blown snow, mist and storm clouds. */
public final class DriftParticle extends WeatherParticle {
    /** Block light and sky light at their brightest. */
    private static final int FULL_LIGHT = 0xF000F0;
    /** Ticks a cloud has left when shaders begin to paint the sky, or when the storm is over. */
    private static final int LEAVING = 40;
    private static final double FAIR_WEATHER = 0.30;

    /** Share of the wind speed the particle reaches. Clouds are slow, dust is fast. */
    private final double drift;
    private final double lift;
    private final float spin;
    private boolean cloud;
    private @Nullable SingleQuadParticle.Layer layer;
    private @Nullable Entity center;
    private double turn;

    private DriftParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite, double drift, double lift, float spin) {
        super(level, x, y, z, sprite);
        this.drift = drift / 20.0;
        this.lift = lift;
        this.spin = (random.nextFloat() - 0.5F) * spin;
        hasPhysics = false;
        roll = random.nextFloat() * 6.28F;
        oRoll = roll;
    }

    static DriftParticle dust(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        DriftParticle particle = new DriftParticle(level, x, y, z, sprite, 0.75, 0.004, 0.10F);
        particle.size(0.5 + particle.random.nextFloat() * 1.1).lasting(26 + particle.random.nextInt(24)).opacity(0.35).fading(6, 14);
        particle.layer = SoftLayers.MIST;
        return particle;
    }

    static DriftParticle snow(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        DriftParticle particle = new DriftParticle(level, x, y, z, sprite, 0.80, -0.012, 0.05F);
        particle.size(0.5 + particle.random.nextFloat() * 1.3).lasting(24 + particle.random.nextInt(22)).opacity(0.45).fading(5, 12);
        return particle;
    }

    static DriftParticle mist(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        DriftParticle particle = new DriftParticle(level, x, y, z, sprite, 0.45, 0.003, 0.01F);
        particle.size(2.5 + particle.random.nextFloat() * 3.0).lasting(60 + particle.random.nextInt(50)).opacity(0.14).fading(20, 30);
        particle.layer = SoftLayers.MIST;
        return particle;
    }

    static DriftParticle cloud(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        DriftParticle particle = new DriftParticle(level, x, y, z, sprite, 0.30, 0.0, 0.002F);
        particle.size(30.0 + particle.random.nextFloat() * 26.0).lasting(360 + particle.random.nextInt(240)).opacity(0.62).fading(90, 110);
        particle.cloud = true;
        particle.layer = SoftLayers.STORM_CLOUD;
        return particle;
    }

    /**
     * Lets the particle circle around something instead of flying away with the wind.
     *
     * @param newTurn angle per tick in radians, counter-clockwise as seen from above
     */
    public DriftParticle orbiting(Entity newCenter, double newTurn) {
        center = newCenter;
        turn = newTurn;
        return this;
    }

    private void orbit(Entity around) {
        double dx = x - around.getX();
        double dz = z - around.getZ();
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        // The way to the next point of the circle, plus the way the centre itself has moved.
        xd = dx * cos + dz * sin - dx + around.getX() - around.xo;
        zd = dz * cos - dx * sin - dz + around.getZ() - around.zo;
    }

    @Override
    public ParticleRenderType getGroup() {
        return cloud ? LargeParticleGroup.TYPE : super.getGroup();
    }

    @Override
    public SingleQuadParticle.Layer getLayer() {
        // Shader packs of other mods only know the ways of drawing that Minecraft has itself.
        return layer != null && !ShaderSupport.isShaderPackActive() ? layer : super.getLayer();
    }

    /** Clouds already have the colour of the sky around them, which knows whether it is day or night. */
    @Override
    protected int getLightColor(float partialTick) {
        return cloud ? FULL_LIGHT : super.getLightColor(partialTick);
    }

    private static boolean isOutOfPlace() {
        return SceneShaders.drawsClouds() || ShaderSupport.useCompatibleEffects()
                || ClientNature.get().weather().get(Value.DARKNESS) < FAIR_WEATHER;
    }

    @Override
    public void tick() {
        oRoll = roll;
        if (cloud && isOutOfPlace()) age = Math.max(age, lifetime - LEAVING);
        super.tick();
        if (center != null && !center.isRemoved()) {
            orbit(center);
            return;
        }
        LocalWeather weather = ClientNature.get().weather();
        followWind(weather.get(Value.WIND_X) * drift, lift, weather.get(Value.WIND_Z) * drift, 0.12);
        roll += spin;
    }
}

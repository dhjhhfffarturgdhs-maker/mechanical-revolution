package dev.dynamicnature.particles;

import dev.dynamicnature.util.Colors;
import dev.dynamicnature.util.Maths;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Base of all particles of this mod: a small picture that always faces the camera, fades in and out softly, and can be
 * coloured, sized and pushed by whoever creates it.
 */
public abstract class WeatherParticle extends SingleQuadParticle {
    private float peakAlpha = 1.0F;
    private int fadeIn = 4;
    private int fadeOut = 10;

    protected WeatherParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        // The vanilla constructor adds random movement. Here everything is set on purpose.
        xd = 0.0;
        yd = 0.0;
        zd = 0.0;
        gravity = 0.0F;
        friction = 0.98F;
        alpha = 0.0F;
    }

    public final WeatherParticle color(int rgb) {
        setColor(Colors.red(rgb) / 255.0F, Colors.green(rgb) / 255.0F, Colors.blue(rgb) / 255.0F);
        return this;
    }

    /** @param blocks width and height of the picture */
    public final WeatherParticle size(double blocks) {
        quadSize = (float) (blocks * 0.5);
        return this;
    }

    public final WeatherParticle lasting(int ticks) {
        setLifetime(Math.max(2, ticks));
        return this;
    }

    public final WeatherParticle opacity(double value) {
        peakAlpha = (float) Maths.clamp01(value);
        return this;
    }

    public final WeatherParticle fading(int inTicks, int outTicks) {
        fadeIn = Math.max(1, inTicks);
        fadeOut = Math.max(1, outTicks);
        return this;
    }

    /** @param vx speed in blocks per tick */
    public final WeatherParticle moving(double vx, double vy, double vz) {
        setParticleSpeed(vx, vy, vz);
        return this;
    }

    @Override
    public void tick() {
        super.tick();
        float in = Math.min(1.0F, (float) age / fadeIn);
        float out = Math.min(1.0F, (float) (lifetime - age) / fadeOut);
        alpha = peakAlpha * Math.max(0.0F, Math.min(in, out));
    }

    /** Lets the particle approach the speed of the wind. {@code grip} is the share per tick. */
    protected final void followWind(double windX, double windY, double windZ, double grip) {
        xd += (windX - xd) * grip;
        yd += (windY - yd) * grip;
        zd += (windZ - zd) * grip;
    }

    @Override
    public SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }
}

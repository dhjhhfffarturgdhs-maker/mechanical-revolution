package dev.dynamicnature.particles;

import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.rendering.LocalWeather;
import dev.dynamicnature.rendering.LocalWeather.Value;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** A leaf that sways down, is carried away by the wind, and lies on the ground for a moment before it disappears. */
public final class LeafParticle extends WeatherParticle {
    private final float swayPhase;
    private final float swaySpeed;
    private final float spin;

    LeafParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        size(0.16 + random.nextFloat() * 0.10);
        lasting(160 + random.nextInt(120));
        fading(3, 24);
        hasPhysics = true;
        friction = 0.96F;
        swayPhase = random.nextFloat() * 6.28F;
        swaySpeed = 0.10F + random.nextFloat() * 0.08F;
        spin = (random.nextFloat() - 0.5F) * 0.22F;
        roll = random.nextFloat() * 6.28F;
        oRoll = roll;
    }

    @Override
    public void tick() {
        oRoll = roll;
        super.tick();
        if (onGround) {
            xd *= 0.6;
            zd *= 0.6;
            return;
        }
        LocalWeather weather = ClientNature.get().weather();
        double sway = Math.sin(age * swaySpeed + swayPhase) * 0.035;
        // Metres per second become blocks per tick; a leaf does not quite reach the speed of the wind.
        followWind(weather.get(Value.WIND_X) * 0.032 + sway, -0.055, weather.get(Value.WIND_Z) * 0.032 + sway * 0.6, 0.08);
        roll += spin * (1.0F + (float) weather.windSpeed() * 0.08F);
    }

    /** Leaves have hard edges, so they can use the faster layer without transparency sorting. */
    @Override
    public SingleQuadParticle.Layer getLayer() {
        return alpha >= 1.0F ? SingleQuadParticle.Layer.OPAQUE : SingleQuadParticle.Layer.TRANSLUCENT;
    }
}

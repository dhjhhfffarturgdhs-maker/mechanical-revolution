package dev.dynamicnature.particles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** A drop that jumps up where heavy rain hits the ground. */
public final class SplashParticle extends WeatherParticle {
    SplashParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        size(0.10 + random.nextFloat() * 0.12);
        lasting(7 + random.nextInt(6));
        opacity(0.65);
        fading(1, 4);
        color(0xFFB9CDE6);
        moving((random.nextFloat() - 0.5) * 0.09, 0.09 + random.nextFloat() * 0.07, (random.nextFloat() - 0.5) * 0.09);
        gravity = 0.55F;
        hasPhysics = false;
    }
}

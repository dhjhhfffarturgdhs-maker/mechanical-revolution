package dev.dynamicnature.particles;

import dev.dynamicnature.tornado.TornadoEntity;
import dev.dynamicnature.tornado.TornadoField;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.Nullable;

/**
 * Dust and debris that a tornado whirls around. Every particle asks the wind formula of its tornado where to go, the
 * same formula that throws cows through the air.
 */
public final class VortexParticle extends WeatherParticle {
    private static final double FASTEST = 1.4;

    private @Nullable TornadoEntity tornado;
    private double grip = 0.25;

    VortexParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        hasPhysics = false;
        friction = 1.0F;
        lasting(50 + random.nextInt(50));
        size(0.35 + random.nextFloat() * 0.5);
        opacity(0.9);
        roll = random.nextFloat() * 6.28F;
        oRoll = roll;
    }

    /** @param newGrip how quickly the particle follows the wind; heavy debris follows more slowly than dust */
    public VortexParticle around(TornadoEntity newTornado, double newGrip) {
        tornado = newTornado;
        grip = newGrip;
        return this;
    }

    @Override
    public void tick() {
        oRoll = roll;
        super.tick();
        roll += 0.18F;
        TornadoEntity source = tornado;
        if (source == null || source.isRemoved()) {
            // The tornado is gone: everything rains down.
            yd -= 0.04;
            return;
        }
        TornadoField.Flow wind = source.windAt(x, y, z);
        double speed = Math.sqrt(wind.x() * wind.x() + wind.y() * wind.y() + wind.z() * wind.z());
        if (speed < 1.0) return;
        double toTicks = Math.min(1.0 / 20.0, FASTEST / speed);
        followWind(wind.x() * toTicks, wind.y() * toTicks * 0.8, wind.z() * toTicks, grip);
    }
}

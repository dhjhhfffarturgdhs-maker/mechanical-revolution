package dev.dynamicnature.particles;

import dev.dynamicnature.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/** Connects the particle types with their classes, and creates particles within the budget. */
public final class NatureParticles {
    private NatureParticles() {}

    /** Builds one particle at a position with a picture. */
    @FunctionalInterface
    private interface Factory {
        WeatherParticle create(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite);
    }

    public static void register() {
        LargeParticleGroup.register();
        ParticleFactoryRegistry registry = ParticleFactoryRegistry.getInstance();
        registry.register(ModParticles.LEAF, provider(LeafParticle::new));
        registry.register(ModParticles.DUST, provider(DriftParticle::dust));
        registry.register(ModParticles.SNOW_DRIFT, provider(DriftParticle::snow));
        registry.register(ModParticles.MIST, provider(DriftParticle::mist));
        registry.register(ModParticles.STORM_CLOUD, provider(DriftParticle::cloud));
        registry.register(ModParticles.SPLASH, provider(SplashParticle::new));
        registry.register(ModParticles.DEBRIS, provider(VortexParticle::new));
    }

    /** Every particle gets a random picture from the list in its JSON file. */
    private static ParticleFactoryRegistry.PendingParticleFactory<SimpleParticleType> provider(Factory factory) {
        return sprites -> new ParticleProvider<>() {
            @Override
            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                           double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
                WeatherParticle particle = factory.create(level, x, y, z, sprites.get(random));
                // Without a wish for the speed, the particle keeps the movement from its own constructor.
                boolean wish = xSpeed != 0.0 || ySpeed != 0.0 || zSpeed != 0.0;
                return wish ? particle.moving(xSpeed, ySpeed, zSpeed) : particle;
            }
        };
    }

    /**
     * Creates a particle if the budget of this tick allows it.
     *
     * @return the particle, to change its colour or size, or {@code null} if there is no room for it
     */
    public static @Nullable WeatherParticle spawn(SimpleParticleType type, double x, double y, double z) {
        if (!ParticleBudget.take()) return null;
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(type, x, y, z, 0.0, 0.0, 0.0);
        return particle instanceof WeatherParticle weather ? weather : null;
    }
}

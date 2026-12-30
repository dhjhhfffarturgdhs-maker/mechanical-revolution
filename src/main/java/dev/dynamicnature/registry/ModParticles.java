package dev.dynamicnature.registry;

import dev.dynamicnature.DynamicNature;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * All particles of the mod. How they look and move is written in the {@code particles} package, their pictures are
 * listed in {@code assets/dynamicnature/particles}.
 */
public final class ModParticles {
    public static final SimpleParticleType LEAF = register("leaf");
    public static final SimpleParticleType DUST = register("dust");
    public static final SimpleParticleType DEBRIS = register("debris");
    public static final SimpleParticleType SNOW_DRIFT = register("snow_drift");
    public static final SimpleParticleType SPLASH = register("splash");
    public static final SimpleParticleType MIST = register("mist");
    public static final SimpleParticleType STORM_CLOUD = register("storm_cloud");

    private ModParticles() {}

    /** Loads this class, see {@link ModSounds#register()}. */
    public static void register() {}

    private static SimpleParticleType register(String name) {
        // "true" lets the particle appear beyond 32 blocks. The mod limits distance and number itself.
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, DynamicNature.id(name), FabricParticleTypes.simple(true));
    }
}

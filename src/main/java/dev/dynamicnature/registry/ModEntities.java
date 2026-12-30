package dev.dynamicnature.registry;

import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.tornado.TornadoEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** All entities of the mod. */
public final class ModEntities {
    public static final EntityType<TornadoEntity> TORNADO = register("tornado",
            EntityType.Builder.<TornadoEntity>of(TornadoEntity::new, MobCategory.MISC)
                    .sized(4.0F, 8.0F)
                    .fireImmune()
                    // Visible from up to 24 chunks, position sent every second tick.
                    .clientTrackingRange(24)
                    .updateInterval(2));

    private ModEntities() {}

    /** Loads this class, see {@link ModSounds#register()}. */
    public static void register() {}

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, DynamicNature.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }
}

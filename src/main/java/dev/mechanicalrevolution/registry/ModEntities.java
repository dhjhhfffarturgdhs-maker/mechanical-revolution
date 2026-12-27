package dev.mechanicalrevolution.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricTrackedDataRegistry;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.entity.AircraftEntity;
import dev.mechanicalrevolution.entity.ContraptionEntity;
import dev.mechanicalrevolution.entity.SeatEntity;
import dev.mechanicalrevolution.entity.TrainEntity;
import dev.mechanicalrevolution.entity.WeldEntity;
import dev.mechanicalrevolution.motion.MovingStructure;

/** Types of all entities. */
public final class ModEntities {
	/** Sends the blocks of a moving structure together with the entity. */
	public static final EntityDataSerializer<MovingStructure> STRUCTURE_DATA = EntityDataSerializer
			.forValueType(MovingStructure.STREAM_CODEC);
	/** Moving structures calculate their position on both sides, so it never has to be sent. */
	private static final int NEVER = Integer.MAX_VALUE;

	public static final EntityType<WeldEntity> WELD = register("weld",
			EntityType.Builder.<WeldEntity>of(WeldEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6)
					.updateInterval(NEVER).fireImmune());
	public static final EntityType<ContraptionEntity> CONTRAPTION = register("contraption",
			EntityType.Builder.<ContraptionEntity>of(ContraptionEntity::new, MobCategory.MISC).sized(1, 1).clientTrackingRange(10)
					.updateInterval(NEVER).fireImmune());
	public static final EntityType<AircraftEntity> AIRCRAFT = register("aircraft",
			EntityType.Builder.<AircraftEntity>of(AircraftEntity::new, MobCategory.MISC).sized(1, 1).clientTrackingRange(20)
					.updateInterval(NEVER).fireImmune());
	public static final EntityType<TrainEntity> TRAIN = register("train",
			EntityType.Builder.<TrainEntity>of(TrainEntity::new, MobCategory.MISC).sized(1, 1).clientTrackingRange(20)
					.updateInterval(NEVER).fireImmune());
	/** Belongs to a train, which saves it and makes it anew. */
	public static final EntityType<TrainEntity> WAGON = register("wagon",
			EntityType.Builder.<TrainEntity>of(TrainEntity::new, MobCategory.MISC).sized(1, 1).clientTrackingRange(20)
					.updateInterval(NEVER).fireImmune().noSave());
	/** Always made anew by whatever carries it. It can be saved nevertheless, because the game lets nobody sit on anything else. */
	public static final EntityType<SeatEntity> SEAT = register("seat",
			EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.9F, 1.0F).clientTrackingRange(20)
					.updateInterval(NEVER).fireImmune());

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MechanicalRevolution.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void initialize() {
		FabricTrackedDataRegistry.register(MechanicalRevolution.id("structure"), STRUCTURE_DATA);
	}
}

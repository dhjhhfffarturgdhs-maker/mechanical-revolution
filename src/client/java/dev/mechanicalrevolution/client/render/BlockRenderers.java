package dev.mechanicalrevolution.client.render;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Connects block entities with their renderers. */
public final class BlockRenderers {
	private BlockRenderers() {
	}

	public static void initialize() {
		KineticLayouts.initialize();
		movingParts(ModBlockEntities.AXLE_PART);
		movingParts(ModBlockEntities.SWITCHED_AXLE);
		movingParts(ModBlockEntities.SPEED_CONTROLLER);
		movingParts(ModBlockEntities.ROTATION_SENSOR);
		movingParts(ModBlockEntities.HAND_CRANK);
		movingParts(ModBlockEntities.WATER_WHEEL);
		movingParts(ModBlockEntities.WINDMILL);
		movingParts(ModBlockEntities.STEAM_ENGINE);
		movingParts(ModBlockEntities.COMBUSTION_ENGINE);
		movingParts(ModBlockEntities.ELECTRIC_MOTOR);
		movingParts(ModBlockEntities.GENERATOR);
		movingParts(ModBlockEntities.CREATIVE_MOTOR);
	}

	private static <T extends BlockEntity> void movingParts(BlockEntityType<T> type) {
		BlockEntityRenderers.register(type, context -> new MovingPartRenderer<>());
	}
}

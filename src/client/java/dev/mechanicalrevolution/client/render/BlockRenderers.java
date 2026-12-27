package dev.mechanicalrevolution.client.render;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModEntities;

/** Connects block entities and entities with their renderers. */
public final class BlockRenderers {
	private BlockRenderers() {
	}

	public static void initialize() {
		KineticLayouts.initialize();
		MachineLayouts.initialize();
		LogisticsLayouts.initialize();
		MotionLayouts.initialize();
		AviationLayouts.initialize();
		DeviceLayouts.initialize();
		ElectricLayouts.initialize();
		movingParts(ModBlockEntities.AXLE_PART);
		movingParts(ModBlockEntities.SWITCHED_AXLE);
		movingParts(ModBlockEntities.SPEED_CONTROLLER);
		movingParts(ModBlockEntities.ROTATION_SENSOR);
		movingParts(ModBlockEntities.SEQUENCER);
		movingParts(ModBlockEntities.FILLER);
		movingParts(ModBlockEntities.ASSEMBLER);
		largeParts(ModBlockEntities.BUILDER);
		movingParts(ModBlockEntities.HAND_CRANK);
		largeParts(ModBlockEntities.WATER_WHEEL);
		largeParts(ModBlockEntities.WINDMILL);
		movingParts(ModBlockEntities.STEAM_ENGINE);
		movingParts(ModBlockEntities.COMBUSTION_ENGINE);
		movingParts(ModBlockEntities.ELECTRIC_MOTOR);
		movingParts(ModBlockEntities.GENERATOR);
		largeParts(ModBlockEntities.SOLAR_PANEL);
		largeParts(ModBlockEntities.INSULATOR);
		movingParts(ModBlockEntities.CAMERA);
		largeParts(ModBlockEntities.MONITOR);
		movingParts(ModBlockEntities.CREATIVE_MOTOR);
		movingParts(ModBlockEntities.PRESS);
		movingParts(ModBlockEntities.SAW);
		movingParts(ModBlockEntities.MIXER);
		movingParts(ModBlockEntities.CRUSHER);
		movingParts(ModBlockEntities.INDUSTRIAL_FURNACE);
		movingParts(ModBlockEntities.WASHING_MACHINE);
		movingParts(ModBlockEntities.CENTRIFUGE);
		movingParts(ModBlockEntities.METAL_FORMER);
		movingParts(ModBlockEntities.INDUSTRIAL_GRINDER);
		movingParts(ModBlockEntities.MECHANICAL_CRAFTER);
		movingParts(ModBlockEntities.DRILL);
		movingParts(ModBlockEntities.HARVESTER);
		movingParts(ModBlockEntities.DEPLOYER);
		movingParts(ModBlockEntities.FAN);
		movingParts(ModBlockEntities.CONVEYOR);
		movingParts(ModBlockEntities.JUNCTION);
		movingParts(ModBlockEntities.TRANSFER);
		movingParts(ModBlockEntities.CRATE);
		movingParts(ModBlockEntities.CATAPULT);
		movingParts(ModBlockEntities.SHOWN);
		movingParts(ModBlockEntities.DISPLAY_BOARD);
		movingParts(ModBlockEntities.PACKER);
		largeParts(ModBlockEntities.MECHANICAL_ARM);
		movingParts(ModBlockEntities.PIPE);
		movingParts(ModBlockEntities.MECHANICAL_PUMP);
		movingParts(ModBlockEntities.TANK);
		movingParts(ModBlockEntities.ROTARY_BEARING);
		largeParts(ModBlockEntities.LINEAR_MOVER);
		largeParts(ModBlockEntities.AIRCRAFT_PART);
		EntityRendererRegistry.register(ModEntities.WELD, InvisibleRenderer::new);
		EntityRendererRegistry.register(ModEntities.SEAT, InvisibleRenderer::new);
		EntityRendererRegistry.register(ModEntities.AIRCRAFT, ContraptionRenderer::new);
		EntityRendererRegistry.register(ModEntities.TRAIN, ContraptionRenderer::new);
		EntityRendererRegistry.register(ModEntities.WAGON, ContraptionRenderer::new);
		EntityRendererRegistry.register(ModEntities.CONTRAPTION, ContraptionRenderer::new);
	}

	private static <T extends BlockEntity> void movingParts(BlockEntityType<T> type) {
		BlockEntityRenderers.register(type, context -> new MovingPartRenderer<>(false));
	}

	/** For blocks whose parts are several blocks long. */
	private static <T extends BlockEntity> void largeParts(BlockEntityType<T> type) {
		BlockEntityRenderers.register(type, context -> new MovingPartRenderer<>(true));
	}
}

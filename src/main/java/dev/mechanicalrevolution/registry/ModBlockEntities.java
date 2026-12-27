package dev.mechanicalrevolution.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.BrakeBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.RotationSensorBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.SpeedControllerBlockEntity;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CombustionEngineBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.blockentity.power.ElectricMotorBlockEntity;
import dev.mechanicalrevolution.blockentity.power.GeneratorBlockEntity;
import dev.mechanicalrevolution.blockentity.power.HandCrankBlockEntity;
import dev.mechanicalrevolution.blockentity.power.SteamBoilerBlockEntity;
import dev.mechanicalrevolution.blockentity.power.SteamEngineBlockEntity;
import dev.mechanicalrevolution.blockentity.power.WaterWheelBlockEntity;
import dev.mechanicalrevolution.blockentity.power.WindmillBlockEntity;

/** Types of all block entities. */
public final class ModBlockEntities {
	/** Shafts, gears and other parts without behaviour of their own. */
	public static final BlockEntityType<KineticBlockEntity> AXLE_PART = register("axle_part",
			(pos, state) -> new KineticBlockEntity(ModBlockEntities.AXLE_PART, pos, state),
			ModBlocks.WOODEN_SHAFT, ModBlocks.WOODEN_SMALL_COGWHEEL, ModBlocks.WOODEN_COGWHEEL, ModBlocks.WOODEN_LARGE_COGWHEEL,
			ModBlocks.STEEL_SHAFT, ModBlocks.STEEL_SMALL_COGWHEEL, ModBlocks.STEEL_COGWHEEL, ModBlocks.STEEL_LARGE_COGWHEEL,
			ModBlocks.CHAIN_DRIVE, ModBlocks.FLYWHEEL, ModBlocks.GEARBOX, ModBlocks.ANGLE_GEARBOX);
	public static final BlockEntityType<BrakeBlockEntity> SWITCHED_AXLE = register("switched_axle", BrakeBlockEntity::new,
			ModBlocks.CLUTCH, ModBlocks.REVERSER, ModBlocks.BRAKE);
	public static final BlockEntityType<SpeedControllerBlockEntity> SPEED_CONTROLLER = register("speed_controller",
			SpeedControllerBlockEntity::new, ModBlocks.SPEED_CONTROLLER);
	public static final BlockEntityType<RotationSensorBlockEntity> ROTATION_SENSOR = register("rotation_sensor",
			RotationSensorBlockEntity::new, ModBlocks.ROTATION_SENSOR);

	public static final BlockEntityType<HandCrankBlockEntity> HAND_CRANK = register("hand_crank", HandCrankBlockEntity::new,
			ModBlocks.HAND_CRANK);
	public static final BlockEntityType<WaterWheelBlockEntity> WATER_WHEEL = register("water_wheel",
			WaterWheelBlockEntity::new, ModBlocks.WATER_WHEEL);
	public static final BlockEntityType<WindmillBlockEntity> WINDMILL = register("windmill", WindmillBlockEntity::new,
			ModBlocks.WINDMILL);
	public static final BlockEntityType<SteamBoilerBlockEntity> STEAM_BOILER = register("steam_boiler",
			SteamBoilerBlockEntity::new, ModBlocks.STEAM_BOILER);
	public static final BlockEntityType<SteamEngineBlockEntity> STEAM_ENGINE = register("steam_engine",
			SteamEngineBlockEntity::new, ModBlocks.STEAM_ENGINE);
	public static final BlockEntityType<CombustionEngineBlockEntity> COMBUSTION_ENGINE = register("combustion_engine",
			CombustionEngineBlockEntity::new, ModBlocks.COMBUSTION_ENGINE);
	public static final BlockEntityType<ElectricMotorBlockEntity> ELECTRIC_MOTOR = register("electric_motor",
			ElectricMotorBlockEntity::new, ModBlocks.ELECTRIC_MOTOR);
	public static final BlockEntityType<GeneratorBlockEntity> GENERATOR = register("generator", GeneratorBlockEntity::new,
			ModBlocks.GENERATOR);
	public static final BlockEntityType<AccumulatorBlockEntity> ACCUMULATOR = register("accumulator",
			AccumulatorBlockEntity::new, ModBlocks.ACCUMULATOR);
	public static final BlockEntityType<CreativeMotorBlockEntity> CREATIVE_MOTOR = register("creative_motor",
			CreativeMotorBlockEntity::new, ModBlocks.CREATIVE_MOTOR);

	private ModBlockEntities() {
	}

	private static <T extends BlockEntity> BlockEntityType<T> register(String name,
			FabricBlockEntityTypeBuilder.Factory<? extends T> factory, Block... blocks) {
		return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MechanicalRevolution.id(name),
				FabricBlockEntityTypeBuilder.<T>create(factory, blocks).build());
	}

	/** Registers everything above and lets pipes and pumps reach the tanks. */
	public static void initialize() {
		FluidStorage.SIDED.registerForBlockEntity((engine, side) -> engine.tank(), COMBUSTION_ENGINE);
		FluidStorage.SIDED.registerForBlockEntity((boiler, side) -> boiler.waterInlet(), STEAM_BOILER);
	}
}

package dev.mechanicalrevolution.registry;

import java.util.concurrent.atomic.AtomicReference;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.ElectricLampBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.MonitorBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.SolarBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.BrakeBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.RotationSensorBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.SequencerBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.SpeedControllerBlockEntity;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.PipeBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.PumpBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ArmBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.CatapultBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ChuteBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ContainerBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ConveyorBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ConveyorStorage;
import dev.mechanicalrevolution.blockentity.logistics.CrateBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.JunctionBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.TransferBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.AssemblerBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.BuilderBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.CrafterBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.DeployerBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.DrillBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.ElectricFurnaceBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.FanBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.FillerBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.FurnaceBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.HarvesterBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.ProcessingBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.SawBlockEntity;
import dev.mechanicalrevolution.blockentity.motion.BearingBlockEntity;
import dev.mechanicalrevolution.blockentity.motion.LinearMoverBlockEntity;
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
import dev.mechanicalrevolution.blockentity.rail.StationBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.ContentSensorBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.DisplayBoardBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.RadioLinkBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.ShownBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.TimerRelayBlockEntity;
import dev.mechanicalrevolution.blockentity.warehouse.PackerBlockEntity;
import dev.mechanicalrevolution.blockentity.warehouse.StockTerminalBlockEntity;
import dev.mechanicalrevolution.machine.MachineKind;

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
	public static final BlockEntityType<SequencerBlockEntity> SEQUENCER = register("sequencer", SequencerBlockEntity::new, ModBlocks.SEQUENCER);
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
	/** Solar panels of all kinds. */
	public static final BlockEntityType<SolarBlockEntity> SOLAR_PANEL = register("solar_panel", SolarBlockEntity::new,
			ModBlocks.SOLAR_PANEL, ModBlocks.SOLAR_TRACKER);
	public static final BlockEntityType<InsulatorBlockEntity> INSULATOR = register("insulator", InsulatorBlockEntity::new,
			ModBlocks.INSULATOR);
	public static final BlockEntityType<ElectricLampBlockEntity> ELECTRIC_LAMP = register("electric_lamp", ElectricLampBlockEntity::new,
			ModBlocks.ELECTRIC_LAMP);
	public static final BlockEntityType<CameraBlockEntity> CAMERA = register("camera", CameraBlockEntity::new, ModBlocks.CAMERA);
	public static final BlockEntityType<MonitorBlockEntity> MONITOR = register("monitor", MonitorBlockEntity::new, ModBlocks.MONITOR);
	public static final BlockEntityType<CreativeMotorBlockEntity> CREATIVE_MOTOR = register("creative_motor",
			CreativeMotorBlockEntity::new, ModBlocks.CREATIVE_MOTOR);

	public static final BlockEntityType<ProcessingBlockEntity> PRESS = processing(MachineKind.PRESS, ModBlocks.PRESS);
	public static final BlockEntityType<SawBlockEntity> SAW = register("saw", SawBlockEntity::new, ModBlocks.SAW);
	public static final BlockEntityType<ProcessingBlockEntity> MIXER = processing(MachineKind.MIXER, ModBlocks.MIXER);
	public static final BlockEntityType<ProcessingBlockEntity> CRUSHER = processing(MachineKind.CRUSHER, ModBlocks.CRUSHER);
	public static final BlockEntityType<FurnaceBlockEntity> INDUSTRIAL_FURNACE = register("industrial_furnace",
			FurnaceBlockEntity::new, ModBlocks.INDUSTRIAL_FURNACE);
	public static final BlockEntityType<ElectricFurnaceBlockEntity> ELECTRIC_FURNACE = register("electric_furnace",
			ElectricFurnaceBlockEntity::new, ModBlocks.ELECTRIC_FURNACE);
	public static final BlockEntityType<ProcessingBlockEntity> WASHING_MACHINE = processing(MachineKind.WASHER,
			ModBlocks.WASHING_MACHINE);
	public static final BlockEntityType<ProcessingBlockEntity> CENTRIFUGE = processing(MachineKind.CENTRIFUGE,
			ModBlocks.CENTRIFUGE);
	public static final BlockEntityType<ProcessingBlockEntity> METAL_FORMER = processing(MachineKind.FORMER,
			ModBlocks.METAL_FORMER);
	public static final BlockEntityType<ProcessingBlockEntity> INDUSTRIAL_GRINDER = processing(MachineKind.GRINDER,
			ModBlocks.INDUSTRIAL_GRINDER);
	public static final BlockEntityType<CrafterBlockEntity> MECHANICAL_CRAFTER = register("mechanical_crafter",
			CrafterBlockEntity::new, ModBlocks.MECHANICAL_CRAFTER);
	public static final BlockEntityType<FillerBlockEntity> FILLER = register("filler", FillerBlockEntity::new, ModBlocks.FILLER);
	public static final BlockEntityType<AssemblerBlockEntity> ASSEMBLER = register("assembler", AssemblerBlockEntity::new, ModBlocks.ASSEMBLER);
	public static final BlockEntityType<DrillBlockEntity> DRILL = register("drill", DrillBlockEntity::new, ModBlocks.DRILL);
	public static final BlockEntityType<HarvesterBlockEntity> HARVESTER = register("harvester", HarvesterBlockEntity::new,
			ModBlocks.HARVESTER);
	public static final BlockEntityType<DeployerBlockEntity> DEPLOYER = register("deployer", DeployerBlockEntity::new,
			ModBlocks.DEPLOYER);
	public static final BlockEntityType<BuilderBlockEntity> BUILDER = register("builder", BuilderBlockEntity::new, ModBlocks.BUILDER);
	public static final BlockEntityType<FanBlockEntity> FAN = register("fan", FanBlockEntity::new, ModBlocks.FAN);

	public static final BlockEntityType<ConveyorBlockEntity> CONVEYOR = register("conveyor",
			(pos, state) -> new ConveyorBlockEntity(ModBlockEntities.CONVEYOR, pos, state), ModBlocks.CONVEYOR);
	public static final BlockEntityType<JunctionBlockEntity> JUNCTION = register("junction", JunctionBlockEntity::new,
			ModBlocks.SPLITTER, ModBlocks.MERGER, ModBlocks.SORTER);
	public static final BlockEntityType<TransferBlockEntity> TRANSFER = register("transfer", TransferBlockEntity::new,
			ModBlocks.LOADER, ModBlocks.UNLOADER, ModBlocks.COLLECTOR);
	public static final BlockEntityType<CrateBlockEntity> CRATE = register("crate", CrateBlockEntity::new, ModBlocks.CRATE);
	public static final BlockEntityType<ContainerBlockEntity> STEEL_CONTAINER = register("steel_container", ContainerBlockEntity::new,
			ModBlocks.STEEL_CONTAINER);
	public static final BlockEntityType<ChuteBlockEntity> CHUTE = register("chute", ChuteBlockEntity::new, ModBlocks.CHUTE);
	public static final BlockEntityType<CatapultBlockEntity> CATAPULT = register("catapult", CatapultBlockEntity::new, ModBlocks.CATAPULT);
	public static final BlockEntityType<ArmBlockEntity> MECHANICAL_ARM = register("mechanical_arm", ArmBlockEntity::new,
			ModBlocks.MECHANICAL_ARM);
	public static final BlockEntityType<PackerBlockEntity> PACKER = register("packer", PackerBlockEntity::new, ModBlocks.PACKER);
	public static final BlockEntityType<StockTerminalBlockEntity> STOCK_TERMINAL = register("stock_terminal", StockTerminalBlockEntity::new,
			ModBlocks.STOCK_TERMINAL);
	public static final BlockEntityType<PipeBlockEntity> PIPE = register("pipe", PipeBlockEntity::new, ModBlocks.FLUID_PIPE,
			ModBlocks.VALVE, ModBlocks.FLUID_FILTER);
	public static final BlockEntityType<PumpBlockEntity> MECHANICAL_PUMP = register("mechanical_pump", PumpBlockEntity::new,
			ModBlocks.MECHANICAL_PUMP);
	public static final BlockEntityType<TankBlockEntity> TANK = register("tank", TankBlockEntity::new, ModBlocks.FLUID_TANK,
			ModBlocks.DRUM, ModBlocks.FLUID_DISTRIBUTOR, ModBlocks.AIRCRAFT_TANK);

	public static final BlockEntityType<BearingBlockEntity> ROTARY_BEARING = register("rotary_bearing", BearingBlockEntity::new,
			ModBlocks.ROTARY_BEARING);
	public static final BlockEntityType<LinearMoverBlockEntity> LINEAR_MOVER = register("linear_mover", LinearMoverBlockEntity::new,
			ModBlocks.LINEAR_ACTUATOR, ModBlocks.WINCH);

	public static final BlockEntityType<RadioLinkBlockEntity> RADIO_LINK = register("radio_link", RadioLinkBlockEntity::new,
			ModBlocks.RADIO_LINK);
	public static final BlockEntityType<TimerRelayBlockEntity> TIMER_RELAY = register("timer_relay", TimerRelayBlockEntity::new,
			ModBlocks.TIMER_RELAY);
	public static final BlockEntityType<ContentSensorBlockEntity> CONTENT_SENSOR = register("content_sensor", ContentSensorBlockEntity::new,
			ModBlocks.CONTENT_SENSOR);
	/** Levers, which only need their handle drawn on them. */
	public static final BlockEntityType<ShownBlockEntity> SHOWN = register("shown", ShownBlockEntity::new, ModBlocks.SMOOTH_LEVER);
	public static final BlockEntityType<DisplayBoardBlockEntity> DISPLAY_BOARD = register("display_board", DisplayBoardBlockEntity::new,
			ModBlocks.DISPLAY_BOARD);

	/** Propellers, rotors, flaps and wheels. */
	public static final BlockEntityType<AircraftPartBlockEntity> AIRCRAFT_PART = register("aircraft_part", AircraftPartBlockEntity::new,
			ModBlocks.AILERON, ModBlocks.ELEVATOR, ModBlocks.RUDDER, ModBlocks.PROPELLER, ModBlocks.LARGE_PROPELLER, ModBlocks.MAIN_ROTOR,
			ModBlocks.LARGE_MAIN_ROTOR, ModBlocks.TAIL_ROTOR, ModBlocks.LANDING_GEAR, ModBlocks.DRIVE_WHEEL, ModBlocks.RAIL_BOGIE);
	public static final BlockEntityType<StationBlockEntity> TRAIN_STATION = register("train_station", StationBlockEntity::new,
			ModBlocks.TRAIN_STATION);

	private ModBlockEntities() {
	}

	/** A machine that needs nothing but its recipes. */
	private static BlockEntityType<ProcessingBlockEntity> processing(MachineKind kind, Block block) {
		AtomicReference<BlockEntityType<ProcessingBlockEntity>> type = new AtomicReference<>();
		type.set(register(kind.id(), (pos, state) -> new ProcessingBlockEntity(type.get(), pos, state, kind), block));
		return type.get();
	}

	private static <T extends BlockEntity> BlockEntityType<T> register(String name,
			FabricBlockEntityTypeBuilder.Factory<? extends T> factory, Block... blocks) {
		return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MechanicalRevolution.id(name),
				FabricBlockEntityTypeBuilder.<T>create(factory, blocks).build());
	}

	private static Storage<ItemVariant> beltStorage(ConveyorBlockEntity belt, @Nullable Direction side) {
		return new ConveyorStorage(belt, side == null ? Direction.UP : side);
	}

	/** Registers everything above and lets pipes and pumps reach the tanks. */
	public static void initialize() {
		FluidStorage.SIDED.registerForBlockEntity((engine, side) -> engine.tank(), COMBUSTION_ENGINE);
		FluidStorage.SIDED.registerForBlockEntity((boiler, side) -> boiler.waterInlet(), STEAM_BOILER);
		FluidStorage.SIDED.registerForBlockEntity((machine, side) -> machine.fluidStorage(), MIXER);
		FluidStorage.SIDED.registerForBlockEntity((machine, side) -> machine.fluidStorage(), WASHING_MACHINE);
		FluidStorage.SIDED.registerForBlockEntity((machine, side) -> machine.fluidStorage(), CENTRIFUGE);
		FluidStorage.SIDED.registerForBlockEntity((machine, side) -> machine.fluidStorage(), FILLER);
		FluidStorage.SIDED.registerForBlockEntity((tank, side) -> tank.tank(), TANK);
		ItemStorage.SIDED.registerForBlockEntity((crate, side) -> crate.content(), CRATE);
		ItemStorage.SIDED.registerForBlockEntity((chute, side) -> chute.content(), CHUTE);
		ItemStorage.SIDED.registerForBlockEntity((packer, side) -> packer.box(), PACKER);
		ItemStorage.SIDED.registerForBlockEntity(ModBlockEntities::beltStorage, CONVEYOR);
		ItemStorage.SIDED.registerForBlockEntity(ModBlockEntities::beltStorage, JUNCTION);
	}
}

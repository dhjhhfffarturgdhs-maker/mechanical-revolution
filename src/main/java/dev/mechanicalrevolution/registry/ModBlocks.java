package dev.mechanicalrevolution.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.block.IndustrialLampBlock;
import dev.mechanicalrevolution.block.MovingPartBlock;
import dev.mechanicalrevolution.block.PowerCableBlock;
import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.SteelGrateBlock;
import dev.mechanicalrevolution.block.SteelTrussBlock;
import dev.mechanicalrevolution.block.aviation.AircraftPartBlock;
import dev.mechanicalrevolution.block.aviation.AircraftTankBlock;
import dev.mechanicalrevolution.block.aviation.CockpitBlock;
import dev.mechanicalrevolution.block.aviation.DirectedPartBlock;
import dev.mechanicalrevolution.block.aviation.EngineBlock;
import dev.mechanicalrevolution.block.aviation.HingedPartBlock;
import dev.mechanicalrevolution.block.aviation.HubBlock;
import dev.mechanicalrevolution.block.aviation.SeatBlock;
import dev.mechanicalrevolution.block.electric.AccumulatorBlock;
import dev.mechanicalrevolution.block.electric.CameraBlock;
import dev.mechanicalrevolution.block.electric.ElectricFurnaceBlock;
import dev.mechanicalrevolution.block.electric.ElectricLampBlock;
import dev.mechanicalrevolution.block.electric.Electronics;
import dev.mechanicalrevolution.block.electric.InsulatorBlock;
import dev.mechanicalrevolution.block.electric.MonitorBlock;
import dev.mechanicalrevolution.block.electric.SolarBlock;
import dev.mechanicalrevolution.block.fluid.PipeBlock;
import dev.mechanicalrevolution.block.fluid.PumpBlock;
import dev.mechanicalrevolution.block.kinetic.AngleGearboxBlock;
import dev.mechanicalrevolution.block.kinetic.AxlePartBlock;
import dev.mechanicalrevolution.block.kinetic.GearboxBlock;
import dev.mechanicalrevolution.block.kinetic.KineticBlock;
import dev.mechanicalrevolution.block.kinetic.MachineBlock;
import dev.mechanicalrevolution.block.kinetic.RotationSensorBlock;
import dev.mechanicalrevolution.block.kinetic.SequencerBlock;
import dev.mechanicalrevolution.block.kinetic.SwitchedAxleBlock;
import dev.mechanicalrevolution.block.kinetic.WaterWheelBlock;
import dev.mechanicalrevolution.block.logistics.ChuteBlock;
import dev.mechanicalrevolution.block.logistics.ContainerBlock;
import dev.mechanicalrevolution.block.logistics.ConveyorBlock;
import dev.mechanicalrevolution.block.logistics.CrateBlock;
import dev.mechanicalrevolution.block.logistics.JunctionBlock;
import dev.mechanicalrevolution.block.logistics.TransferBlock;
import dev.mechanicalrevolution.block.motion.LiftCallerBlock;
import dev.mechanicalrevolution.block.motion.MoverBlock;
import dev.mechanicalrevolution.block.rail.StationBlock;
import dev.mechanicalrevolution.block.redstone.ContentSensorBlock;
import dev.mechanicalrevolution.block.redstone.DisplayBoardBlock;
import dev.mechanicalrevolution.block.redstone.RadioLinkBlock;
import dev.mechanicalrevolution.block.redstone.SmoothLeverBlock;
import dev.mechanicalrevolution.block.redstone.TimerRelayBlock;
import dev.mechanicalrevolution.block.redstone.ToggleLatchBlock;
import dev.mechanicalrevolution.block.warehouse.PackerBlock;
import dev.mechanicalrevolution.block.warehouse.StockTerminalBlock;
import dev.mechanicalrevolution.item.ArmItem;
import dev.mechanicalrevolution.kinetic.GearSize;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/** All blocks together with their items. The order below is the order in the creative inventory. */
public final class ModBlocks {
	private static final List<Block> ALL = new ArrayList<>();

	public static final Block ZINC_ORE = register("zinc_ore", ore(MapColor.STONE, SoundType.STONE, 3.0F));
	public static final Block DEEPSLATE_ZINC_ORE = register("deepslate_zinc_ore",
			ore(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 4.5F));
	public static final Block BAUXITE_ORE = register("bauxite_ore", ore(MapColor.STONE, SoundType.STONE, 3.0F));
	public static final Block RAW_ZINC_BLOCK = register("raw_zinc_block", ore(MapColor.CLAY, SoundType.STONE, 5.0F));
	public static final Block RAW_BAUXITE_BLOCK = register("raw_bauxite_block",
			ore(MapColor.TERRACOTTA_ORANGE, SoundType.STONE, 5.0F));

	public static final Block ZINC_BLOCK = register("zinc_block", metal(MapColor.CLAY));
	public static final Block BRASS_BLOCK = register("brass_block", metal(MapColor.GOLD));
	public static final Block STEEL_BLOCK = register("steel_block", metal(MapColor.COLOR_GRAY));
	public static final Block DURALUMIN_BLOCK = register("duralumin_block", metal(MapColor.COLOR_LIGHT_BLUE));

	public static final Block TIMBER_CASING = register("timber_casing", BlockBehaviour.Properties.of()
			.mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD));
	public static final Block COPPER_CASING = register("copper_casing", casing(MapColor.COLOR_ORANGE));
	public static final Block STEEL_CASING = register("steel_casing", casing(MapColor.COLOR_GRAY));
	public static final Block BRASS_CASING = register("brass_casing", casing(MapColor.GOLD));

	public static final Block RIVETED_STEEL = register("riveted_steel", BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_GRAY).strength(4.0F, 14.0F).sound(SoundType.METAL));
	public static final Block CORRUGATED_STEEL = register("corrugated_steel", RotatedPillarBlock::new,
			sheet(MapColor.METAL));
	public static final Block HAZARD_BLOCK = register("hazard_block", sheet(MapColor.COLOR_YELLOW));
	public static final Block DURALUMIN_PANEL = register("duralumin_panel", sheet(MapColor.COLOR_LIGHT_BLUE));
	public static final Block STEEL_GRATE = register("steel_grate", SteelGrateBlock::new,
			sheet(MapColor.METAL).noOcclusion());
	public static final Block STEEL_TRUSS = register("steel_truss", SteelTrussBlock::new,
			sheet(MapColor.METAL).noOcclusion());
	public static final Block INDUSTRIAL_LAMP = register("industrial_lamp", IndustrialLampBlock::new,
			sheet(MapColor.METAL).strength(1.0F, 3.0F).noOcclusion().lightLevel(IndustrialLampBlock::lightLevel));

	// Rotation
	private static final MechanicalSpec WOODEN = new MechanicalSpec(0.2, 0.4, 0.0, 256, 1500);

	public static final Block WOODEN_SHAFT = axlePart("wooden_shaft", true, AxlePartBlock.Design.shaft(WOODEN));
	public static final Block WOODEN_SMALL_COGWHEEL = gear("wooden_small_cogwheel", true, GearSize.SMALL);
	public static final Block WOODEN_COGWHEEL = gear("wooden_cogwheel", true, GearSize.MEDIUM);
	public static final Block WOODEN_LARGE_COGWHEEL = gear("wooden_large_cogwheel", true, GearSize.LARGE);
	public static final Block STEEL_SHAFT = axlePart("steel_shaft", false,
			AxlePartBlock.Design.shaft(KineticBlock.steel(0.4, 0.2)));
	public static final Block STEEL_SMALL_COGWHEEL = gear("steel_small_cogwheel", false, GearSize.SMALL);
	public static final Block STEEL_COGWHEEL = gear("steel_cogwheel", false, GearSize.MEDIUM);
	public static final Block STEEL_LARGE_COGWHEEL = gear("steel_large_cogwheel", false, GearSize.LARGE);
	public static final Block CHAIN_DRIVE = axlePart("chain_drive", false,
			new AxlePartBlock.Design(KineticBlock.steel(0.8, 0.5), null, true, 8));
	public static final Block FLYWHEEL = axlePart("flywheel", false,
			new AxlePartBlock.Design(KineticBlock.steel(120, 0.8), null, false, 8));
	public static final Block GEARBOX = register("gearbox",
			properties -> new GearboxBlock(properties, () -> ModBlockEntities.AXLE_PART), machine());
	public static final Block ANGLE_GEARBOX = register("angle_gearbox",
			properties -> new AngleGearboxBlock(properties, () -> ModBlockEntities.AXLE_PART), machine());
	public static final Block CLUTCH = switched("clutch", SwitchedAxleBlock.Kind.CLUTCH);
	public static final Block REVERSER = switched("reverser", SwitchedAxleBlock.Kind.REVERSER);
	public static final Block BRAKE = switched("brake", SwitchedAxleBlock.Kind.BRAKE);
	public static final Block SPEED_CONTROLLER = machine("speed_controller", () -> ModBlockEntities.SPEED_CONTROLLER,
			MachineBlock.Design.of(2.0, 1.5, MachineBlock.Axle.THROUGH));
	public static final Block SEQUENCER = register("sequencer", properties -> new SequencerBlock(properties, () -> ModBlockEntities.SEQUENCER,
			MachineBlock.Design.of(1.5, 0.6, MachineBlock.Axle.THROUGH)), machine());
	public static final Block ROTATION_SENSOR = register("rotation_sensor", properties -> new RotationSensorBlock(properties,
			() -> ModBlockEntities.ROTATION_SENSOR, MachineBlock.Design.of(0.5, 0.3, MachineBlock.Axle.THROUGH)), machine());

	// Power
	public static final Block HAND_CRANK = machine("hand_crank", () -> ModBlockEntities.HAND_CRANK,
			MachineBlock.Design.of(0.5, 0.3, MachineBlock.Axle.BACK));
	public static final Block WATER_WHEEL = register("water_wheel", properties -> new WaterWheelBlock(properties,
			() -> ModBlockEntities.WATER_WHEEL), machine());
	public static final Block WINDMILL = machine("windmill", () -> ModBlockEntities.WINDMILL,
			MachineBlock.Design.of(60, 3.0, MachineBlock.Axle.BACK).upright());
	public static final Block STEAM_BOILER = machine("steam_boiler", () -> ModBlockEntities.STEAM_BOILER,
			MachineBlock.Design.of(1, 0, MachineBlock.Axle.NONE).upright());
	public static final Block STEAM_ENGINE = machine("steam_engine", () -> ModBlockEntities.STEAM_ENGINE,
			MachineBlock.Design.of(25, 4.0, MachineBlock.Axle.CROSS).upright());
	public static final Block COMBUSTION_ENGINE = machine("combustion_engine", () -> ModBlockEntities.COMBUSTION_ENGINE,
			MachineBlock.Design.of(3.0, 3.0, MachineBlock.Axle.FRONT));
	public static final Block ELECTRIC_MOTOR = machine("electric_motor", () -> ModBlockEntities.ELECTRIC_MOTOR,
			MachineBlock.Design.of(1.5, 0.5, MachineBlock.Axle.FRONT));
	public static final Block GENERATOR = machine("generator", () -> ModBlockEntities.GENERATOR,
			MachineBlock.Design.of(3.0, 1.0, MachineBlock.Axle.FRONT));
	public static final Block ACCUMULATOR = register("accumulator", properties -> new AccumulatorBlock(properties,
			() -> ModBlockEntities.ACCUMULATOR), machine());
	public static final Block SOLAR_PANEL = solar("solar_panel", SolarBlock.Kind.PANEL);
	public static final Block SOLAR_TRACKER = solar("solar_tracker", SolarBlock.Kind.TRACKER);
	public static final Block POWER_CABLE = register("power_cable", PowerCableBlock::new,
			sheet(MapColor.COLOR_BLACK).strength(0.6F, 3.0F).noOcclusion());
	public static final Block INSULATOR = register("insulator", properties -> new InsulatorBlock(properties,
			() -> ModBlockEntities.INSULATOR), device());
	public static final Block ELECTRIC_LAMP = register("electric_lamp", properties -> new ElectricLampBlock(properties,
			() -> ModBlockEntities.ELECTRIC_LAMP), device().lightLevel(ElectricLampBlock::lightLevel));
	public static final Block CAMERA = register("camera", properties -> new CameraBlock(properties, () -> ModBlockEntities.CAMERA), device());
	public static final Block MONITOR = register("monitor", properties -> new MonitorBlock(properties, () -> ModBlockEntities.MONITOR),
			machine().lightLevel(state -> state.getValue(Electronics.RUNNING) ? 6 : 0));
	public static final Block CREATIVE_MOTOR = machine("creative_motor", () -> ModBlockEntities.CREATIVE_MOTOR,
			MachineBlock.Design.of(1.0, 0.1, MachineBlock.Axle.THROUGH));

	// Machines
	public static final Block PRESS = crossMachine("press", () -> ModBlockEntities.PRESS);
	public static final Block SAW = crossMachine("saw", () -> ModBlockEntities.SAW);
	public static final Block MIXER = crossMachine("mixer", () -> ModBlockEntities.MIXER);
	public static final Block CRUSHER = crossMachine("crusher", () -> ModBlockEntities.CRUSHER);
	public static final Block INDUSTRIAL_FURNACE = crossMachine("industrial_furnace", () -> ModBlockEntities.INDUSTRIAL_FURNACE);
	public static final Block ELECTRIC_FURNACE = register("electric_furnace", properties -> new ElectricFurnaceBlock(properties,
			() -> ModBlockEntities.ELECTRIC_FURNACE), machine().lightLevel(ElectricFurnaceBlock::lightLevel));
	public static final Block WASHING_MACHINE = crossMachine("washing_machine", () -> ModBlockEntities.WASHING_MACHINE);
	public static final Block CENTRIFUGE = crossMachine("centrifuge", () -> ModBlockEntities.CENTRIFUGE);
	public static final Block METAL_FORMER = crossMachine("metal_former", () -> ModBlockEntities.METAL_FORMER);
	public static final Block INDUSTRIAL_GRINDER = crossMachine("industrial_grinder", () -> ModBlockEntities.INDUSTRIAL_GRINDER);
	public static final Block FILLER = crossMachine("filler", () -> ModBlockEntities.FILLER);
	public static final Block ASSEMBLER = crossMachine("assembler", () -> ModBlockEntities.ASSEMBLER);
	public static final Block MECHANICAL_CRAFTER = crossMachine("mechanical_crafter", () -> ModBlockEntities.MECHANICAL_CRAFTER);
	public static final Block DRILL = machine("drill", () -> ModBlockEntities.DRILL,
			MachineBlock.Design.of(3, 1.0, MachineBlock.Axle.BACK));
	public static final Block HARVESTER = machine("harvester", () -> ModBlockEntities.HARVESTER,
			MachineBlock.Design.of(4, 1.0, MachineBlock.Axle.CROSS).upright());
	public static final Block DEPLOYER = machine("deployer", () -> ModBlockEntities.DEPLOYER,
			MachineBlock.Design.of(2, 0.8, MachineBlock.Axle.BACK));
	public static final Block BUILDER = machine("builder", () -> ModBlockEntities.BUILDER,
			MachineBlock.Design.of(3, 1.0, MachineBlock.Axle.CROSS).upright().withAnimation());
	public static final Block FAN = machine("fan", () -> ModBlockEntities.FAN,
			MachineBlock.Design.of(4, 0.5, MachineBlock.Axle.BACK).withAnimation());

	// Redstone
	public static final Block RADIO_LINK = register("radio_link", properties -> new RadioLinkBlock(properties,
			() -> ModBlockEntities.RADIO_LINK), device());
	public static final Block TIMER_RELAY = register("timer_relay", TimerRelayBlock::new, device());
	public static final Block TOGGLE_LATCH = register("toggle_latch", ToggleLatchBlock::new, device());
	public static final Block CONTENT_SENSOR = register("content_sensor", ContentSensorBlock::new, device());
	public static final Block SMOOTH_LEVER = register("smooth_lever", properties -> new SmoothLeverBlock(properties,
			() -> ModBlockEntities.SHOWN), device());
	public static final Block DISPLAY_BOARD = register("display_board", properties -> new DisplayBoardBlock(properties,
			() -> ModBlockEntities.DISPLAY_BOARD), device());

	// Conveyors and automation
	public static final Block CONVEYOR = register("conveyor",
			properties -> new ConveyorBlock(properties, () -> ModBlockEntities.CONVEYOR), machine());
	public static final Block SPLITTER = junction("splitter", JunctionBlock.Kind.SPLITTER);
	public static final Block MERGER = junction("merger", JunctionBlock.Kind.MERGER);
	public static final Block SORTER = junction("sorter", JunctionBlock.Kind.SORTER);
	public static final Block LOADER = transfer("loader", TransferBlock.Kind.LOADER);
	public static final Block UNLOADER = transfer("unloader", TransferBlock.Kind.UNLOADER);
	public static final Block COLLECTOR = transfer("collector", TransferBlock.Kind.COLLECTOR);
	public static final Block CRATE = register("crate", properties -> new CrateBlock(properties, () -> ModBlockEntities.CRATE),
			wooden().strength(2.5F, 6.0F));
	public static final Block STEEL_CONTAINER = register("steel_container", properties -> new ContainerBlock(properties,
			() -> ModBlockEntities.STEEL_CONTAINER), machine());
	public static final Block CHUTE = register("chute", properties -> new ChuteBlock(properties, () -> ModBlockEntities.CHUTE), machine());
	public static final Block CATAPULT = machine("catapult", () -> ModBlockEntities.CATAPULT,
			MachineBlock.Design.of(3, 1.0, MachineBlock.Axle.CROSS).upright().withAnimation());
	public static final Block MECHANICAL_ARM = register("mechanical_arm", properties -> new MachineBlock(properties,
			() -> ModBlockEntities.MECHANICAL_ARM, MachineBlock.Design.of(3, 1.0, MachineBlock.Axle.CROSS).upright().withAnimation()),
			machine(), ArmItem::new);
	public static final Block PACKER = register("packer", properties -> new PackerBlock(properties, () -> ModBlockEntities.PACKER), machine());
	public static final Block STOCK_TERMINAL = register("stock_terminal", properties -> new StockTerminalBlock(properties,
			() -> ModBlockEntities.STOCK_TERMINAL), machine());

	// Liquids
	public static final Block FLUID_PIPE = pipe("fluid_pipe", PipeBlock.Kind.PLAIN);
	public static final Block VALVE = pipe("valve", PipeBlock.Kind.VALVE);
	public static final Block FLUID_FILTER = pipe("fluid_filter", PipeBlock.Kind.FILTER);
	public static final Block MECHANICAL_PUMP = register("mechanical_pump",
			properties -> new PumpBlock(properties, () -> ModBlockEntities.MECHANICAL_PUMP), machine());
	public static final Block FLUID_TANK = tank("fluid_tank");
	public static final Block DRUM = tank("drum");
	public static final Block FLUID_DISTRIBUTOR = tank("fluid_distributor");

	// Moving structures
	public static final Block ROTARY_BEARING = mover("rotary_bearing", () -> ModBlockEntities.ROTARY_BEARING,
			MachineBlock.Design.of(8, 1.5, MachineBlock.Axle.BACK));
	public static final Block LINEAR_ACTUATOR = mover("linear_actuator", () -> ModBlockEntities.LINEAR_MOVER,
			MachineBlock.Design.of(6, 1.5, MachineBlock.Axle.CROSS));
	public static final Block WINCH = mover("winch", () -> ModBlockEntities.LINEAR_MOVER,
			MachineBlock.Design.of(6, 1.5, MachineBlock.Axle.CROSS).upright());
	public static final Block LIFT_CALLER = register("lift_caller", LiftCallerBlock::new, sheet(MapColor.GOLD).strength(2.0F, 6.0F));

	// Aircraft
	public static final Block AIRFRAME = register("airframe", properties -> new AircraftPartBlock(properties, PartKind.AIRFRAME), hull());
	public static final Block AIRFRAME_STAIRS = register("airframe_stairs",
			properties -> new StairBlock(AIRFRAME.defaultBlockState(), properties), hull());
	public static final Block AIRFRAME_SLAB = register("airframe_slab", SlabBlock::new, hull());
	public static final Block AIRCRAFT_WINDOW = register("aircraft_window", TransparentBlock::new,
			hull().sound(SoundType.GLASS).noOcclusion());
	public static final Block COCKPIT = register("cockpit", CockpitBlock::new, hull().noOcclusion());
	public static final Block PASSENGER_SEAT = register("passenger_seat", SeatBlock::new, hull().sound(SoundType.WOOL).noOcclusion());
	public static final Block WING = directed("wing", PartKind.WING, Block.box(0, 6, 0, 16, 10, 16));
	public static final Block AILERON = hinged("aileron", PartKind.AILERON, Block.box(0, 6, 0, 16, 10, 16));
	public static final Block TAILPLANE = directed("tailplane", PartKind.TAILPLANE, Block.box(0, 6.5, 0, 16, 9.5, 16));
	public static final Block ELEVATOR = hinged("elevator", PartKind.ELEVATOR, Block.box(0, 6.5, 0, 16, 9.5, 16));
	public static final Block TAIL_FIN = directed("tail_fin", PartKind.TAIL_FIN, Block.box(6.5, 0, 0, 9.5, 16, 16));
	public static final Block RUDDER = hinged("rudder", PartKind.RUDDER, Block.box(6.5, 0, 0, 9.5, 16, 16));
	public static final Block PISTON_ENGINE = register("piston_engine", properties -> new EngineBlock(properties, PartKind.PISTON_ENGINE),
			machine());
	public static final Block TURBINE_ENGINE = register("turbine_engine", properties -> new EngineBlock(properties, PartKind.TURBINE_ENGINE),
			machine());
	public static final Block PROPELLER = hub("propeller", PartKind.PROPELLER);
	public static final Block LARGE_PROPELLER = hub("large_propeller", PartKind.LARGE_PROPELLER);
	public static final Block MAIN_ROTOR = hub("main_rotor", PartKind.MAIN_ROTOR);
	public static final Block LARGE_MAIN_ROTOR = hub("large_main_rotor", PartKind.LARGE_MAIN_ROTOR);
	public static final Block TAIL_ROTOR = hub("tail_rotor", PartKind.TAIL_ROTOR);
	public static final Block LANDING_GEAR = hinged("landing_gear", PartKind.LANDING_GEAR, Block.box(5, 0, 3, 11, 16, 13));
	public static final Block DRIVE_WHEEL = hinged("drive_wheel", PartKind.DRIVE_WHEEL, Block.box(2, 0, 0, 14, 16, 16));
	public static final Block RAIL_BOGIE = hinged("rail_bogie", PartKind.RAIL_BOGIE, Block.box(1, 0, 1, 15, 6, 15));
	public static final Block COUPLER = directed("coupler", PartKind.COUPLER, Block.box(4, 4, 0, 12, 12, 16));
	public static final Block TRAIN_STATION = register("train_station", properties -> new StationBlock(properties,
			() -> ModBlockEntities.TRAIN_STATION), BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL)
					.lightLevel(state -> state.getValue(StationBlock.LIT) ? 7 : 0));
	public static final Block LANDING_SKID = directed("landing_skid", PartKind.LANDING_SKID, Block.box(6, 0, 0, 10, 16, 16));
	public static final Block PONTOON = directed("pontoon", PartKind.PONTOON, Block.box(2, 0, 0, 14, 16, 16));
	public static final Block AIRCRAFT_TANK = register("aircraft_tank", AircraftTankBlock::new, hull().noOcclusion());
	public static final Block ENVELOPE = envelope("envelope", MapColor.WOOL);
	public static final Block RED_ENVELOPE = envelope("red_envelope", MapColor.COLOR_RED);
	public static final Block YELLOW_ENVELOPE = envelope("yellow_envelope", MapColor.COLOR_YELLOW);
	public static final Block BLUE_ENVELOPE = envelope("blue_envelope", MapColor.COLOR_BLUE);

	/** Holds the models of all moving parts. Has no item and never exists in a world. */
	public static final Block MOVING_PART = registerWithoutItem("moving_part", MovingPartBlock::new,
			BlockBehaviour.Properties.of().noOcclusion().noLootTable());

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties machine() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 6.0F).sound(SoundType.METAL)
				.noOcclusion();
	}

	private static BlockBehaviour.Properties device() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0F, 3.0F).sound(SoundType.METAL).noOcclusion();
	}

	private static BlockBehaviour.Properties wooden() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3.0F).sound(SoundType.WOOD).noOcclusion();
	}

	private static BlockBehaviour.Properties hull() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.2F, 4.0F).sound(SoundType.METAL);
	}

	private static Block directed(String name, PartKind kind, VoxelShape shape) {
		return register(name, properties -> new DirectedPartBlock(properties, kind, shape), hull().noOcclusion());
	}

	private static Block hinged(String name, PartKind kind, VoxelShape shape) {
		return register(name, properties -> new HingedPartBlock(properties, kind, shape), hull().noOcclusion());
	}

	private static Block hub(String name, PartKind kind) {
		return register(name, properties -> new HubBlock(properties, kind), hull().noOcclusion());
	}

	private static Block envelope(String name, MapColor colour) {
		return register(name, properties -> new AircraftPartBlock(properties, PartKind.ENVELOPE),
				BlockBehaviour.Properties.of().mapColor(colour).strength(0.5F, 1.0F).sound(SoundType.WOOL).ignitedByLava());
	}

	private static Block axlePart(String name, boolean wood, AxlePartBlock.Design design) {
		return register(name, properties -> new AxlePartBlock(properties, () -> ModBlockEntities.AXLE_PART, design),
				wood ? wooden() : machine());
	}

	private static Block gear(String name, boolean wood, GearSize size) {
		// Bigger wheels are much heavier at the rim, so inertia grows with the fourth power of the radius.
		double scale = Math.pow(size.radius() / 0.5, 3.5);
		MechanicalSpec spec = wood ? new MechanicalSpec(0.3 * scale, 0.5 + 0.2 * size.radius(), 0.0, 256, 1500)
				: KineticBlock.steel(0.6 * scale, 0.3 + 0.1 * size.radius());
		return axlePart(name, wood, AxlePartBlock.Design.gear(spec, size));
	}

	private static Block switched(String name, SwitchedAxleBlock.Kind kind) {
		return register(name, properties -> new SwitchedAxleBlock(properties, () -> ModBlockEntities.SWITCHED_AXLE, kind),
				machine());
	}

	private static Block mover(String name, Supplier<BlockEntityType<?>> type, MachineBlock.Design design) {
		return register(name, properties -> new MoverBlock(properties, type, design.withAnimation()), machine());
	}

	private static Block junction(String name, JunctionBlock.Kind kind) {
		return register(name, properties -> new JunctionBlock(properties, () -> ModBlockEntities.JUNCTION, kind), machine());
	}

	private static Block transfer(String name, TransferBlock.Kind kind) {
		return register(name, properties -> new TransferBlock(properties, () -> ModBlockEntities.TRANSFER, kind), machine());
	}

	private static Block solar(String name, SolarBlock.Kind kind) {
		return register(name, properties -> new SolarBlock(properties, () -> ModBlockEntities.SOLAR_PANEL, kind), machine());
	}

	private static Block pipe(String name, PipeBlock.Kind kind) {
		return register(name, properties -> new PipeBlock(properties, () -> ModBlockEntities.PIPE, kind), machine());
	}

	private static Block tank(String name) {
		return register(name, properties -> new SimpleEntityBlock(properties, () -> ModBlockEntities.TANK), machine());
	}

	/** A machine with its shaft running from left to right, so that a row of them shares one line. */
	private static Block crossMachine(String name, Supplier<BlockEntityType<?>> type) {
		return machine(name, type, MachineBlock.Design.of(5, 1.5, MachineBlock.Axle.CROSS).upright());
	}

	private static Block machine(String name, Supplier<BlockEntityType<?>> type, MachineBlock.Design design) {
		return register(name, properties -> new MachineBlock(properties, type, design), machine());
	}

	private static BlockBehaviour.Properties ore(MapColor colour, SoundType sound, float hardness) {
		return BlockBehaviour.Properties.of().mapColor(colour).requiresCorrectToolForDrops().strength(hardness, 3.0F)
				.sound(sound);
	}

	private static BlockBehaviour.Properties metal(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).requiresCorrectToolForDrops().strength(5.0F, 6.0F)
				.sound(SoundType.METAL);
	}

	private static BlockBehaviour.Properties casing(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(3.0F, 6.0F).sound(SoundType.METAL);
	}

	private static BlockBehaviour.Properties sheet(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(2.0F, 6.0F).sound(SoundType.METAL);
	}

	private static Block register(String name, BlockBehaviour.Properties properties) {
		return register(name, Block::new, properties);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		return register(name, factory, properties, BlockItem::new);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties, BiFunction<Block, Item.Properties, Item> itemFactory) {
		Block block = registerWithItem(name, factory, properties, itemFactory);
		ALL.add(block);
		return block;
	}

	static Block registerWithItem(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties, BiFunction<Block, Item.Properties, Item> itemFactory) {
		Block block = registerWithoutItem(name, factory, properties);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, MechanicalRevolution.id(name));
		Item.Properties itemProperties = new Item.Properties().setId(itemKey).useBlockDescriptionPrefix();
		Registry.register(BuiltInRegistries.ITEM, itemKey, itemFactory.apply(block, itemProperties));
		return block;
	}

	private static Block registerWithoutItem(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MechanicalRevolution.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	/** All machines and materials that players can have as an item. Decoration is listed in {@link DecorBlocks}. */
	public static List<Block> all() {
		return Collections.unmodifiableList(ALL);
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}

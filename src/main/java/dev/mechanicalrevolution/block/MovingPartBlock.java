package dev.mechanicalrevolution.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Carries the models of everything that moves. Renderers pick a state of this block, place it with the right angle and draw
 * it like an ordinary block, which keeps moving parts in step with resource packs and lighting.
 */
public class MovingPartBlock extends Block {
	/** Models that can be turned or shifted. Axles point up, everything with a front side looks south. */
	public enum Part implements StringRepresentable {
		WOODEN_SHAFT, WOODEN_SMALL_COGWHEEL, WOODEN_COGWHEEL, WOODEN_LARGE_COGWHEEL,
		STEEL_SHAFT, STEEL_SMALL_COGWHEEL, STEEL_COGWHEEL, STEEL_LARGE_COGWHEEL,
		CHAIN_SPROCKET, CHAIN, FLYWHEEL, HALF_SHAFT, SHAFT_STUB, CRANK, WATER_WHEEL, WINDMILL_HUB, SAIL, PISTON, CRANK_DISC,
		PRESS_HEAD, SAW_BLADE, WHISK, ROLLER, IMPELLER, DRUM, BOWL, FORMING_ROLL, GRINDSTONE, CRAFTING_HAND, REEL, DRILL_HEAD,
		FAN_BLADES, HAND,
		BELT_ROLLER, SLAT, ARM_BASE, ARM_BEAM, ARM_CLAW,
		LIQUID_WATER, LIQUID_LAVA, LIQUID_BIOFUEL, LIQUID_LUBRICANT, LIQUID_OTHER,
		BEARING_PLATE, PISTON_ROD, PUSHER, ROPE, HOOK,
		PROPELLER, LARGE_PROPELLER, ROTOR_HUB, ROTOR_BLADE, TAIL_ROTOR, AILERON_FLAP, ELEVATOR_FLAP, RUDDER_FLAP, WHEEL, DRIVE_WHEEL,
		SMOOTH_HANDLE, CATAPULT_ARM, BOGIE_FRAME, RAIL_WHEELS,
		PROGRAM_DRUM, NOZZLE, BUILDER_HEAD, PARCEL, SPINDLE,
		SOLAR_WING, WIRE, CAMERA_HEAD;

		private final String name = name().toLowerCase(java.util.Locale.ROOT);

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

	public MovingPartBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PART, Part.WOODEN_SHAFT));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}
}

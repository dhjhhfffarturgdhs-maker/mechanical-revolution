package dev.mechanicalrevolution.client.render;

import org.joml.Matrix4f;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.block.kinetic.AngleGearboxBlock;
import dev.mechanicalrevolution.block.kinetic.AxlePartBlock;
import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.block.kinetic.GearboxBlock;
import dev.mechanicalrevolution.block.kinetic.MachineBlock;
import dev.mechanicalrevolution.block.kinetic.SwitchedAxleBlock;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.SequencerBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.SpeedControllerBlockEntity;
import dev.mechanicalrevolution.blockentity.power.WindmillBlockEntity;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Moving parts of shafts, gears, controls and engines. */
final class KineticLayouts {
	private static final double SPROCKET_RADIUS = 5.0 / 16;
	private static final double CHAIN_PITCH = 4.0 / 16;

	private KineticLayouts() {
	}

	static void initialize() {
		axlePart(ModBlocks.WOODEN_SHAFT, Part.WOODEN_SHAFT);
		axlePart(ModBlocks.WOODEN_SMALL_COGWHEEL, Part.WOODEN_SMALL_COGWHEEL);
		axlePart(ModBlocks.WOODEN_COGWHEEL, Part.WOODEN_COGWHEEL);
		axlePart(ModBlocks.WOODEN_LARGE_COGWHEEL, Part.WOODEN_LARGE_COGWHEEL);
		axlePart(ModBlocks.STEEL_SHAFT, Part.STEEL_SHAFT);
		axlePart(ModBlocks.STEEL_SMALL_COGWHEEL, Part.STEEL_SMALL_COGWHEEL);
		axlePart(ModBlocks.STEEL_COGWHEEL, Part.STEEL_COGWHEEL);
		axlePart(ModBlocks.STEEL_LARGE_COGWHEEL, Part.STEEL_LARGE_COGWHEEL);
		axlePart(ModBlocks.FLYWHEEL, Part.FLYWHEEL);
		axlePart(ModBlocks.WATER_WHEEL, Part.WATER_WHEEL);
		MovingPartRenderer.setLayout(KineticLayouts::chainDrive, ModBlocks.CHAIN_DRIVE);

		MovingPartRenderer.<KineticBlockEntity>setLayout((block, partial, parts) -> throughAxle(block, partial, parts,
				GearboxBlock.ratio(block.getBlockState())), ModBlocks.GEARBOX);
		MovingPartRenderer.<SpeedControllerBlockEntity>setLayout((block, partial, parts) -> throughAxle(block, partial, parts,
				block.ratio()), ModBlocks.SPEED_CONTROLLER);
		MovingPartRenderer.setLayout(KineticLayouts::sequencer, ModBlocks.SEQUENCER);
		MovingPartRenderer.<KineticBlockEntity>setLayout((block, partial, parts) -> throughAxle(block, partial, parts,
				SwitchedAxleBlock.frontRatio(block.getBlockState())), ModBlocks.CLUTCH, ModBlocks.REVERSER, ModBlocks.BRAKE);
		MovingPartRenderer.setLayout(KineticLayouts::angleGearbox, ModBlocks.ANGLE_GEARBOX);
		MovingPartRenderer.setLayout(KineticLayouts::axleEnds, ModBlocks.ROTATION_SENSOR, ModBlocks.COMBUSTION_ENGINE,
				ModBlocks.ELECTRIC_MOTOR, ModBlocks.GENERATOR, ModBlocks.CREATIVE_MOTOR);

		MovingPartRenderer.<KineticBlockEntity>setLayout((block, partial, parts) -> {
			Direction front = front(block);
			parts.spin(Part.CRANK, front, ClientKinetics.angle(block, partial));
			parts.spin(Part.HALF_SHAFT, front.getOpposite(), ClientKinetics.angle(block, partial));
		}, ModBlocks.HAND_CRANK);
		MovingPartRenderer.setLayout(KineticLayouts::windmill, ModBlocks.WINDMILL);
		MovingPartRenderer.setLayout(KineticLayouts::steamEngine, ModBlocks.STEAM_ENGINE);
	}

	static Direction front(KineticBlockEntity block) {
		return block.getBlockState().getValue(FacingKineticBlock.FACING);
	}

	private static void axlePart(Block block, Part part) {
		MovingPartRenderer.<KineticBlockEntity>setLayout((entity, partial, parts) -> {
			Direction.Axis axis = entity.getBlockState().getValue(AxlePartBlock.AXIS);
			parts.spin(part, Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE),
					ClientKinetics.angle(entity, partial) + toothShift(entity));
		}, block);
	}

	/**
	 * Meshing gears always turn against each other. Moving all wheels of one direction by half a tooth therefore makes teeth
	 * and gaps meet everywhere, whatever the player builds.
	 */
	private static double toothShift(KineticBlockEntity block) {
		if (block.factor() >= 0 || !(block.getBlockState().getBlock() instanceof AxlePartBlock part)
				|| part.design().gear() == null) {
			return 0.0;
		}

		return Math.PI / part.design().gear().teeth();
	}

	private static void chainDrive(KineticBlockEntity block, float partial, PartCollector parts) {
		Direction.Axis axis = block.getBlockState().getValue(AxlePartBlock.AXIS);
		double angle = ClientKinetics.angle(block, partial);
		parts.spin(Part.CHAIN_SPROCKET, Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE), angle);

		for (Direction side : Direction.values()) {
			if (side.getAxis() == axis || side.getAxisDirection() == Direction.AxisDirection.NEGATIVE) {
				continue;
			}

			BlockState neighbour = parts.neighbour(block, side);

			if (!neighbour.is(ModBlocks.CHAIN_DRIVE) || neighbour.getValue(AxlePartBlock.AXIS) != axis) {
				continue;
			}

			// The two runs of the chain move in opposite directions at the speed of the sprocket's rim.
			for (int run = -1; run <= 1; run += 2) {
				Direction.Axis sideways = third(axis, side.getAxis());
				double sense = cross(axis, sideways, side.getAxis()) * run;
				double shift = Math.IEEEremainder(angle * SPROCKET_RADIUS * sense, CHAIN_PITCH);
				Matrix4f pose = PartCollector.centred();
				translate(pose, side.getAxis(), shift);
				translate(pose, sideways, run * SPROCKET_RADIUS);
				parts.add(Part.CHAIN, PartCollector.uncentred(pose.mul(chainOrientation(side.getAxis(), axis))));
			}
		}
	}

	/** The chain model runs upwards and its links lie flat towards the axle, which points south in the model. */
	private static Matrix4f chainOrientation(Direction.Axis along, Direction.Axis axle) {
		Matrix4f rotation = PartCollector.towards(Direction.fromAxisAndDirection(along, Direction.AxisDirection.POSITIVE));
		boolean flat = switch (along) {
			case Y -> axle == Direction.Axis.Z;
			case X -> axle == Direction.Axis.Z;
			case Z -> axle == Direction.Axis.Y;
		};
		return flat ? rotation : rotation.rotateY((float) (Math.PI / 2));
	}

	private static Direction.Axis third(Direction.Axis first, Direction.Axis second) {
		for (Direction.Axis axis : Direction.Axis.values()) {
			if (axis != first && axis != second) {
				return axis;
			}
		}

		throw new IllegalArgumentException("Axes have to be different");
	}

	/** 1 if turning around the first axis moves a point on the second axis towards the third one, otherwise -1. */
	private static int cross(Direction.Axis around, Direction.Axis point, Direction.Axis towards) {
		return Math.floorMod(point.ordinal() - around.ordinal(), 3) == 1
				&& Math.floorMod(towards.ordinal() - point.ordinal(), 3) == 1 ? 1 : -1;
	}

	private static void translate(Matrix4f pose, Direction.Axis axis, double distance) {
		pose.translate(axis == Direction.Axis.X ? (float) distance : 0, axis == Direction.Axis.Y ? (float) distance : 0,
				axis == Direction.Axis.Z ? (float) distance : 0);
	}

	private static void throughAxle(KineticBlockEntity block, float partial, PartCollector parts, double ratio) {
		Direction front = front(block);
		double angle = ClientKinetics.angle(block, partial);
		parts.spin(Part.HALF_SHAFT, front.getOpposite(), angle);
		parts.spin(Part.HALF_SHAFT, front, angle * ratio);
	}

	/** The shaft end at the back follows the drive even while it is not connected. */
	private static void sequencer(SequencerBlockEntity block, float partial, PartCollector parts) {
		Direction front = front(block);
		Direction side = front.getAxis().isVertical() ? Direction.EAST : front.getClockWise();
		double angle = ClientKinetics.angle(block, partial);
		boolean separate = block.ratio() == 0 && block.getLevel() != null
				&& block.getLevel().getBlockEntity(block.getBlockPos().relative(front.getOpposite())) instanceof KineticBlockEntity;
		parts.spin(Part.HALF_SHAFT, front, angle);
		parts.spin(Part.HALF_SHAFT, front.getOpposite(), separate ? ClientKinetics.angle((KineticBlockEntity) block.getLevel().getBlockEntity(
				block.getBlockPos().relative(front.getOpposite())), partial) : angle * Math.signum(block.ratio() == 0 ? 1 : block.ratio()));
		parts.spin(Part.PROGRAM_DRUM, side, 2 * Math.PI * block.glideDrum());
	}

	private static void angleGearbox(KineticBlockEntity block, float partial, PartCollector parts) {
		double angle = ClientKinetics.angle(block, partial);
		AngleGearboxBlock.forEachEnd(block.getBlockState(), (side, gain) -> parts.spin(Part.HALF_SHAFT, side, angle * gain));
	}

	/** The visible shaft ends of a machine. */
	static void axleEnds(KineticBlockEntity block, float partial, PartCollector parts) {
		if (!(block.getBlockState().getBlock() instanceof MachineBlock machine)) {
			return;
		}

		Direction side = machine.axleDirection(block.getBlockState());
		double angle = ClientKinetics.angle(block, partial);

		switch (machine.axle()) {
			case NONE -> {
			}
			case FRONT, BACK -> parts.spin(Part.HALF_SHAFT, side, angle);
			case THROUGH, CROSS, VERTICAL -> parts.spin(Part.STEEL_SHAFT, side, angle);
		}
	}

	private static void windmill(WindmillBlockEntity block, float partial, PartCollector parts) {
		Direction front = front(block);
		double angle = ClientKinetics.angle(block, partial);
		parts.spin(Part.WINDMILL_HUB, front, angle);
		parts.spin(Part.HALF_SHAFT, front.getOpposite(), angle);

		for (int sail = 0; sail < block.sails(); sail++) {
			double own = PartCollector.around(front, angle) + sail * 2 * Math.PI / block.sails();
			Matrix4f pose = PartCollector.centred().mul(PartCollector.front(front)).rotateZ((float) (own % (2 * Math.PI)));
			// One sail is five blocks long, more than a single model may measure.
			pose.translate(0, 0, 0.35F).scale(2.0F, 2.0F, 1.0F);
			parts.add(Part.SAIL, PartCollector.uncentred(pose));
		}
	}

	private static void steamEngine(KineticBlockEntity block, float partial, PartCollector parts) {
		axleEnds(block, partial, parts);
		Direction side = ((MachineBlock) block.getBlockState().getBlock()).axleDirection(block.getBlockState());
		double angle = ClientKinetics.angle(block, partial);
		float stroke = (float) Math.sin(angle) * 2.5F / 16;
		parts.add(Part.PISTON, new Matrix4f().translation(0, stroke, 0));
		Matrix4f wheel = PartCollector.turn(PartCollector.centred(), side.getAxis(), angle).mul(PartCollector.towards(side));
		parts.add(Part.CRANK_DISC, PartCollector.uncentred(wheel));
	}
}

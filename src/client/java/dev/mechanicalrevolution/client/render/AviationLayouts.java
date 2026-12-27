package dev.mechanicalrevolution.client.render;

import org.joml.Matrix4f;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

import dev.mechanicalrevolution.aviation.Blueprint;
import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.block.aviation.DirectedPartBlock;
import dev.mechanicalrevolution.block.aviation.EngineBlock;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Propellers, rotors, flaps and wheels, both on parked blocks and in the air. */
final class AviationLayouts {
	private AviationLayouts() {
	}

	static void initialize() {
		propeller(ModBlocks.PROPELLER, Part.PROPELLER);
		propeller(ModBlocks.LARGE_PROPELLER, Part.LARGE_PROPELLER);
		propeller(ModBlocks.TAIL_ROTOR, Part.TAIL_ROTOR);
		rotor(ModBlocks.MAIN_ROTOR, PartKind.MAIN_ROTOR, 3);
		rotor(ModBlocks.LARGE_MAIN_ROTOR, PartKind.LARGE_MAIN_ROTOR, 4);
		// Hinges run across the block, those of rudders stand upright.
		flap(ModBlocks.AILERON, Part.AILERON_FLAP, 1.5F / 16, false);
		flap(ModBlocks.ELEVATOR, Part.ELEVATOR_FLAP, -1.5F / 16, false);
		flap(ModBlocks.RUDDER, Part.RUDDER_FLAP, -1.5F / 16, true);
		flap(ModBlocks.LANDING_GEAR, Part.WHEEL, 0, false);
		MovingPartRenderer.<AircraftPartBlockEntity>setLayout((entity, partial, parts) ->
				parts.add(Part.DRIVE_WHEEL, PartCollector.uncentred(PartCollector.centred()
						.mul(PartCollector.front(entity.getBlockState().getValue(DirectedPartBlock.FACING)))
						// Stands on the lower edge of its block and leaves some room below the arch.
						.translate(0, -0.8F / 16, 0).rotateY(entity.steering(partial)).rotateX(entity.angle(partial)))), ModBlocks.DRIVE_WHEEL);
		MovingPartRenderer.setLayout(AviationLayouts::bogie, ModBlocks.RAIL_BOGIE);
	}

	/** The frame turns below the car, and two axles roll in it. Everything hangs down to the rails one block below. */
	private static void bogie(AircraftPartBlockEntity entity, float partial, PartCollector parts) {
		Matrix4f frame = PartCollector.centred().mul(PartCollector.front(entity.getBlockState().getValue(DirectedPartBlock.FACING)))
				.rotateY(entity.steering(partial));
		parts.add(Part.BOGIE_FRAME, PartCollector.uncentred(new Matrix4f(frame)));

		for (int axle = -1; axle <= 1; axle += 2) {
			parts.add(Part.RAIL_WHEELS, PartCollector.uncentred(new Matrix4f(frame).translate(0, -18.0F / 16, axle * 6.0F / 16)
					.rotateX(entity.angle(partial))));
		}
	}

	private static void propeller(Block block, Part part) {
		MovingPartRenderer.<AircraftPartBlockEntity>setLayout((entity, partial, parts) ->
				parts.spin(part, entity.getBlockState().getValue(EngineBlock.FACING), entity.angle(partial)), block);
	}

	private static void rotor(Block block, PartKind kind, int blades) {
		float radius = (float) Blueprint.rotorRadius(kind);
		MovingPartRenderer.<AircraftPartBlockEntity>setLayout((entity, partial, parts) -> {
			float angle = entity.angle(partial);
			parts.spin(Part.ROTOR_HUB, Direction.UP, angle);

			for (int blade = 0; blade < blades; blade++) {
				// The model of a blade is one block long, from the middle of the block to the south.
				Matrix4f pose = PartCollector.centred().rotateY((float) (angle + blade * 2 * Math.PI / blades)).scale(1, 1, radius);
				parts.add(Part.ROTOR_BLADE, PartCollector.uncentred(pose));
			}
		}, block);
	}

	/**
	 * @param hinge distance of the hinge behind the middle of the block
	 */
	private static void flap(Block block, Part part, float hinge, boolean upright) {
		MovingPartRenderer.<AircraftPartBlockEntity>setLayout((entity, partial, parts) -> {
			Direction front = entity.getBlockState().getValue(DirectedPartBlock.FACING);
			float angle = entity.angle(partial);
			Matrix4f pose = PartCollector.centred().mul(PartCollector.front(front));

			// Wheels turn around the middle of their tyre, which sits lower than the middle of the block.
			if (part == Part.WHEEL) {
				pose.translate(0, -4.5F / 16, 0).rotateX(angle);
			} else {
				pose.translate(0, 0, -hinge).rotate(-angle, upright ? 0 : 1, upright ? 1 : 0, 0);
			}

			parts.add(part, PartCollector.uncentred(pose));
		}, block);
	}
}

package dev.mechanicalrevolution.client.render;

import org.joml.Matrix4f;

import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.blockentity.motion.BearingBlockEntity;
import dev.mechanicalrevolution.blockentity.motion.LinearMoverBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Moving parts of bearings, actuators and winches. */
final class MotionLayouts {
	private MotionLayouts() {
	}

	static void initialize() {
		MovingPartRenderer.<BearingBlockEntity>setLayout((bearing, partial, parts) -> {
			KineticLayouts.axleEnds(bearing, partial, parts);
			parts.spin(Part.BEARING_PLATE, KineticLayouts.front(bearing), bearing.position(partial));
		}, ModBlocks.ROTARY_BEARING);
		MovingPartRenderer.<LinearMoverBlockEntity>setLayout((mover, partial, parts) -> {
			KineticLayouts.axleEnds(mover, partial, parts);
			float way = (float) mover.position(partial);
			Matrix4f front = PartCollector.centred().mul(PartCollector.towards(mover.way()));
			// Rod and rope are one block long in the model and start in the middle of the block.
			parts.add(mover.isWinch() ? Part.ROPE : Part.PISTON_ROD,
					PartCollector.uncentred(new Matrix4f(front).scale(1, way + 0.5F, 1)));
			parts.add(mover.isWinch() ? Part.HOOK : Part.PUSHER, PartCollector.uncentred(front.translate(0, way, 0)));
		}, ModBlocks.LINEAR_ACTUATOR, ModBlocks.WINCH);
	}
}

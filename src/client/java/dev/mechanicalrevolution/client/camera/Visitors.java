package dev.mechanicalrevolution.client.camera;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.camera.Creatures;
import dev.mechanicalrevolution.camera.Guest;
import dev.mechanicalrevolution.camera.RayTracer;
import dev.mechanicalrevolution.camera.Structure;
import dev.mechanicalrevolution.entity.FrameEntity;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;

/** Everything in front of a camera that is not made of ordinary blocks. */
final class Visitors {
	private static final int MOST = 64;
	/** Things below this size cannot be recognised. */
	private static final double SMALLEST = 0.2;
	private static final double STEP = 0.5;

	private Visitors() {
	}

	static List<Guest> near(ClientLevel level, BodyShop shop, LevelScenery scenery, Vec3 eye) {
		List<Guest> result = new ArrayList<>();

		for (Entity entity : level.entitiesForRendering()) {
			double reach = RayTracer.RANGE + entity.getBbWidth();

			if (result.size() < MOST && !entity.isInvisible() && !entity.isSpectator() && entity.distanceToSqr(eye) < reach * reach) {
				BlockPos pos = entity.blockPosition();
				int light = scenery.light(pos.getX(), pos.getY(), pos.getZ());

				if (entity instanceof FrameEntity frame) {
					result.add(structure(level, shop, frame, light));
				} else if (entity.getBbWidth() >= SMALLEST && entity.getBbHeight() >= SMALLEST) {
					addFigure(result, entity, light);
				}
			}
		}

		return result;
	}

	private static void addFigure(List<Guest> result, Entity entity, int light) {
		var kind = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		boolean living = entity instanceof LivingEntity;

		if (!living && kind.getNamespace().equals(MechanicalRevolution.MOD_ID)) {
			// Seats and welds are helpers without a shape of their own.
			return;
		}

		boolean walks = Math.abs(entity.getX() - entity.xo) + Math.abs(entity.getZ() - entity.zo) > 0.01;
		double stride = walks ? STEP * Math.sin(entity.tickCount * 0.6) : 0;
		result.add(Creatures.figure(kind.getPath(), living, entity.getBbWidth(), entity.getBbHeight(), entity.getX(), entity.getY(), entity.getZ(),
				entity.getYRot(), stride, light));
	}

	/** A train, an aircraft or a lift, block by block. */
	private static Guest structure(ClientLevel level, BodyShop shop, FrameEntity entity, int light) {
		MovingStructure structure = entity.structure();
		MovingFrame frame = entity.frame();
		BlockPos low = structure.min();
		BlockPos high = structure.max();
		BlockPos place = entity.blockPosition();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		return new Structure((x, y, z) -> {
			MovingStructure.Part part = structure.part(pos.set(x, y, z));
			return part == null ? null : shop.body(part.state(), level, place);
		}, new int[] {low.getX(), low.getY(), low.getZ()}, new int[] {high.getX(), high.getY(), high.getZ()}, frame.pivot(), frame.position(), frame.rotation(),
				light);
	}
}

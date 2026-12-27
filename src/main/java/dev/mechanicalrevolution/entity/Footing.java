package dev.mechanicalrevolution.entity;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Helps creatures onto blocks that have just appeared around their feet. */
public final class Footing {
	/** Nobody is lifted further than this, in blocks. */
	private static final double HIGHEST = 0.7;

	private Footing() {
	}

	/**
	 * Lifts a creature out of the blocks in which its feet are stuck. The game would let it fall through them, even if it is only
	 * a hair too deep.
	 *
	 * @return whether it was stuck and stands on top now
	 */
	public static boolean find(Entity entity) {
		AABB body = entity.getBoundingBox();
		double top = body.minY;

		for (VoxelShape shape : entity.level().getBlockCollisions(entity, body)) {
			top = Math.max(top, shape.max(Direction.Axis.Y));
		}

		double height = top - body.minY;

		if (height <= 0 || height > HIGHEST || !entity.level().noCollision(entity, body.move(0, height, 0))) {
			return false;
		}

		Vec3 speed = entity.getDeltaMovement();
		entity.setPos(entity.getX(), entity.getY() + height, entity.getZ());
		entity.setDeltaMovement(speed.x, Math.max(0, speed.y), speed.z);
		entity.setOnGround(true);
		entity.resetFallDistance();
		return true;
	}
}

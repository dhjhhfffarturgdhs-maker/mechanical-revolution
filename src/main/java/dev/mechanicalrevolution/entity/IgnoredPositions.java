package dev.mechanicalrevolution.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.phys.Vec3;

/**
 * For entities whose movement every side calculates itself. The positions that the game sends in its usual way arrive too late and
 * would only disturb it.
 */
final class IgnoredPositions extends InterpolationHandler {
	IgnoredPositions(Entity entity) {
		super(entity);
	}

	@Override
	public void interpolateTo(Vec3 position, float yRot, float xRot) {
	}
}

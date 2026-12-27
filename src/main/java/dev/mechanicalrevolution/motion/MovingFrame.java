package dev.mechanicalrevolution.motion;

import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;

/**
 * Where a moving structure is. Its own coordinates turn around the pivot, which lies at a certain place in the world.
 *
 * @param pivot    fixed point in the coordinates of the structure
 * @param position where the pivot is in the world
 * @param rotation from the structure to the world
 */
public record MovingFrame(Vector3 pivot, Vector3 position, Rotation rotation) {
	public Vector3 toWorld(Vector3 local) {
		return position.plus(rotation.toWorld(local.minus(pivot)));
	}

	public Vector3 toLocal(Vector3 world) {
		return rotation.toBody(world.minus(position)).plus(pivot);
	}
}

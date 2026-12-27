package dev.mechanicalrevolution.motion;

import dev.mechanicalrevolution.physics.Vector3;

/** Part of the surface of a moving structure, in the structure's own coordinates. */
public record SolidBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
	/** The point of the box that is closest to another point. Points inside are their own closest point. */
	public Vector3 closest(Vector3 point) {
		return new Vector3(Math.clamp(point.x(), minX, maxX), Math.clamp(point.y(), minY, maxY), Math.clamp(point.z(), minZ, maxZ));
	}

	/** The shortest way out of the box for a point inside. */
	Vector3 wayOut(Vector3 point) {
		double[] distances = {maxX - point.x(), point.x() - minX, maxY - point.y(), point.y() - minY, maxZ - point.z(), point.z() - minZ};
		int best = 0;

		for (int side = 1; side < distances.length; side++) {
			best = distances[side] < distances[best] ? side : best;
		}

		double distance = distances[best];
		return switch (best) {
			case 0 -> new Vector3(distance, 0, 0);
			case 1 -> new Vector3(-distance, 0, 0);
			case 2 -> new Vector3(0, distance, 0);
			case 3 -> new Vector3(0, -distance, 0);
			case 4 -> new Vector3(0, 0, distance);
			default -> new Vector3(0, 0, -distance);
		};
	}
}

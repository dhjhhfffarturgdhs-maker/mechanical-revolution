package dev.mechanicalrevolution.kinetic;

import java.util.ArrayList;
import java.util.List;

/**
 * The three sizes of cogwheels. Their radii are chosen so that meshing teeth meet on the block grid: small gears mesh with
 * direct neighbours, a small and a medium gear across a corner, a small and a large gear two blocks apart.
 */
public enum GearSize {
	SMALL(0.5, 8),
	MEDIUM(1.0, 16),
	LARGE(1.5, 24);

	/** Offset of a possible partner in the plane of the gear, and the size this partner needs to have. */
	public record Mesh(int u, int v, GearSize partner) {
	}

	private final double radius;
	private final int teeth;
	private List<Mesh> meshes;

	GearSize(double radius, int teeth) {
		this.radius = radius;
		this.teeth = teeth;
	}

	public double radius() {
		return radius;
	}

	public int teeth() {
		return teeth;
	}

	/** All places where a partner of a fitting size could sit. */
	public List<Mesh> meshes() {
		if (meshes == null) {
			List<Mesh> result = new ArrayList<>();
			switch (this) {
				case SMALL -> {
					straight(result, 1, SMALL);
					diagonal(result, MEDIUM);
					straight(result, 2, LARGE);
				}
				case MEDIUM -> {
					diagonal(result, SMALL);
					straight(result, 2, MEDIUM);
				}
				case LARGE -> {
					straight(result, 2, SMALL);
					straight(result, 3, LARGE);
				}
			}

			meshes = List.copyOf(result);
		}

		return meshes;
	}

	private static void straight(List<Mesh> result, int distance, GearSize partner) {
		result.add(new Mesh(distance, 0, partner));
		result.add(new Mesh(-distance, 0, partner));
		result.add(new Mesh(0, distance, partner));
		result.add(new Mesh(0, -distance, partner));
	}

	private static void diagonal(List<Mesh> result, GearSize partner) {
		result.add(new Mesh(1, 1, partner));
		result.add(new Mesh(1, -1, partner));
		result.add(new Mesh(-1, 1, partner));
		result.add(new Mesh(-1, -1, partner));
	}
}

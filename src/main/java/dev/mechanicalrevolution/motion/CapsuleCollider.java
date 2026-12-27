package dev.mechanicalrevolution.motion;

import java.util.List;
import java.util.function.Function;

import dev.mechanicalrevolution.physics.Vector3;

/**
 * Keeps creatures outside of moving structures. A creature is treated as a stack of balls. Balls look the same from every
 * side, so the same calculation works for platforms, turning wheels and tilted bridges.
 */
public final class CapsuleCollider {
	/** Longest step in blocks, so that nobody falls through a floor. */
	private static final double STEP = 0.12;
	private static final int MAX_STEPS = 64;
	private static final int ITERATIONS = 6;
	private static final double SKIN = 1.0e-4;

	/**
	 * Where a creature ends up.
	 *
	 * @param position new position of its feet in the coordinates of the structure
	 * @param ground   normal of the steepest surface it stands on, or null in the air
	 * @param touched  whether it has touched the structure at all
	 */
	public record Result(Vector3 position, Vector3 ground, boolean touched) {
	}

	private CapsuleCollider() {
	}

	/**
	 * Moves a creature and stops it at everything solid.
	 *
	 * @param from   position of the feet before, in the coordinates of the structure
	 * @param to     position it wants to reach
	 * @param up     direction of the creature's head in the same coordinates
	 * @param radius half its width
	 * @param height its height
	 * @param boxes  gives all solid boxes close to a point
	 */
	public static Result move(Vector3 from, Vector3 to, Vector3 up, double radius, double height,
			Function<Vector3, List<SolidBox>> boxes) {
		Vector3 way = to.minus(from);
		int steps = Math.clamp((int) Math.ceil(way.length() / STEP), 1, MAX_STEPS);
		Vector3 step = way.times(1.0 / steps);
		Vector3 position = from;
		Vector3 ground = null;
		boolean touched = false;
		int balls = Math.max(1, (int) Math.ceil((height - 2 * radius) / (1.5 * radius)) + 1);

		for (int index = 0; index < steps; index++) {
			position = position.plus(step);
			List<SolidBox> near = boxes.apply(position);

			for (int iteration = 0; iteration < ITERATIONS && !near.isEmpty(); iteration++) {
				Vector3 push = deepest(position, up, radius, height, balls, near);

				if (push == null) {
					break;
				}

				position = position.plus(push);
				touched = true;
				Vector3 normal = push.normalized();

				if (normal.dot(up) > 0.7 && (ground == null || normal.dot(up) > ground.dot(up))) {
					ground = normal;
				}
			}
		}

		return new Result(position, ground, touched);
	}

	/** The push that frees the ball which is stuck the most, or null when nothing touches. */
	private static Vector3 deepest(Vector3 feet, Vector3 up, double radius, double height, int balls, List<SolidBox> boxes) {
		Vector3 result = null;
		double most = SKIN;

		for (int ball = 0; ball < balls; ball++) {
			double level = balls == 1 ? height / 2 : radius + (height - 2 * radius) * ball / (balls - 1);
			Vector3 centre = feet.plus(up, level);

			for (SolidBox box : boxes) {
				Vector3 away = centre.minus(box.closest(centre));
				double distance = away.length();

				if (distance >= radius) {
					continue;
				}

				Vector3 push;

				if (distance > 1.0e-9) {
					push = away.times((radius - distance) / distance);
				} else {
					Vector3 out = box.wayOut(centre);
					push = out.plus(out.normalized(), radius);
				}

				double depth = push.length();

				if (depth > most) {
					most = depth;
					result = push;
				}
			}
		}

		return result;
	}
}

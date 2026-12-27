package dev.mechanicalrevolution.rail;

import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;

/** Finds out where a car is from the places its first and its last bogie have on the route. */
public final class CarPose {
	/** Distance at which a car with a single bogie looks for the direction of the track. */
	private static final double FEELER = 0.6;

	private CarPose() {
	}

	/** Rotation that turns the forward axis towards a direction without leaning to the side. */
	public static Rotation towards(Vector3 direction) {
		double level = Math.hypot(direction.x(), direction.z());
		return Rotation.fromFlightAngles(Math.atan2(-direction.x(), direction.z()), Math.atan2(direction.y(), level), 0);
	}

	/**
	 * @param pivot     origin of the coordinates of the car
	 * @param first     where the first bogie touches the rails, in the coordinates of the car
	 * @param last      the same for the last bogie
	 * @param axis      direction of the car that points forward along the route
	 * @param placeOfFirst place of the first bogie on the route
	 * @param placeOfLast  place of the last bogie on the route
	 */
	public static MovingFrame of(Vector3 pivot, Vector3 first, Vector3 last, Vector3 axis, RailRoute route, double placeOfFirst, double placeOfLast) {
		boolean single = first.minus(last).length() < 0.5;
		Vector3 front = route.at(single ? placeOfFirst + FEELER : placeOfFirst);
		Vector3 back = route.at(single ? placeOfFirst - FEELER : placeOfLast);
		Rotation rotation = towards(front.minus(back)).times(towards(single ? axis : first.minus(last)).inverse());
		Vector3 middle = first.plus(last).times(0.5);
		Vector3 goal = single ? route.at(placeOfFirst) : front.plus(back).times(0.5);
		return new MovingFrame(pivot, goal.minus(rotation.toWorld(middle.minus(pivot))), rotation);
	}
}

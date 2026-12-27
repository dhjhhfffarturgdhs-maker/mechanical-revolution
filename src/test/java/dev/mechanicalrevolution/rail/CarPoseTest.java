package dev.mechanicalrevolution.rail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.rail.Rail.Cell;
import dev.mechanicalrevolution.rail.Rail.End;

class CarPoseTest {
	private static final Vector3 PIVOT = new Vector3(0.5, 0.5, 0.5);

	private static void assertNear(Vector3 expected, Vector3 actual) {
		assertTrue(expected.minus(actual).length() < 1.0e-6, expected + " expected, but it is " + actual);
	}

	@Test
	void turnsTowardsAnyDirection() {
		for (Vector3 direction : new Vector3[] {new Vector3(1, 0, 0), new Vector3(-0.3, 0.5, 0.8), new Vector3(0, -0.7, -0.7)}) {
			Vector3 unit = direction.normalized();
			Rotation rotation = CarPose.towards(direction);
			assertNear(unit, rotation.toWorld(Vector3.FORWARD));
			assertEquals(0, rotation.toWorld(Vector3.LEFT).y(), 1.0e-9, "it does not lean");
		}
	}

	@Test
	void carsStandWhereTheyWereBuilt() {
		TestTrack track = new TestTrack().lay(10, 0, 0, "--------------------");
		RailRoute route = new RailRoute(track.rail(new Cell(12, 10, 0)), End.EAST);
		route.cover(track, -8, 0);

		// The car was built with its origin at 5, 11, 0 in the world and looks east along the x axis.
		for (double shift : new double[] {0, 3}) {
			route.cover(track, -8, shift);
			Vector3 first = new Vector3(12 - 5 + 0.5, -1, 0.5);
			Vector3 last = new Vector3(6 - 5 + 0.5, -1, 0.5);
			MovingFrame frame = CarPose.of(PIVOT, first, last, new Vector3(1, 0, 0), route, shift, shift - 6);
			assertNear(new Vector3(5.5 + shift, 11.5, 0.5), frame.position());
			assertNear(new Vector3(1, 0, 0), frame.rotation().toWorld(new Vector3(1, 0, 0)));
			assertNear(new Vector3(7 + shift, 13, 1), frame.toWorld(new Vector3(2, 2, 1)));
			// A single bogie is enough to know the same.
			MovingFrame single = CarPose.of(PIVOT, last, last, new Vector3(1, 0, 0), route, shift - 6, shift - 6);
			assertNear(frame.position(), single.position());
		}
	}

	@Test
	void carsBuiltBackwardsStayThatWay() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "--------------------");
		RailRoute route = new RailRoute(track.rail(new Cell(15, 0, 0)), End.EAST);
		route.cover(track, -10, 0);
		// Its first bogie in the direction of travel has the smaller coordinate, because the car looks west.
		MovingFrame frame = CarPose.of(PIVOT, new Vector3(-3.5, -1, 0.5), new Vector3(0.5, -1, 0.5), new Vector3(-1, 0, 0), route, 0, -4);
		assertNear(new Vector3(-1, 0, 0), frame.rotation().toWorld(new Vector3(1, 0, 0)));
		assertNear(new Vector3(11.5, 1.5, 0.5), frame.position());
	}

	@Test
	void slopesLiftOneEnd() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "---->").lay(1, 5, 0, ">").lay(2, 6, 0, ">").lay(3, 7, 0, "-----");
		RailRoute route = new RailRoute(track.rail(new Cell(1, 0, 0)), End.EAST);
		double slope = Math.sqrt(2);
		double top = 2.5 + 3 * slope;
		assertTrue(route.cover(track, 0, top + 3));
		Vector3 first = new Vector3(3.5, -1, 0.5);
		Vector3 last = new Vector3(0.5, -1, 0.5);
		MovingFrame climbing = CarPose.of(PIVOT, first, last, new Vector3(1, 0, 0), route, 2.5 + 2.5 * slope, 2.5 + 0.5 * slope);
		assertEquals(45, Math.toDegrees(Math.asin(climbing.rotation().toWorld(new Vector3(1, 0, 0)).y())), 1.0e-6);
		MovingFrame above = CarPose.of(PIVOT, first, last, new Vector3(1, 0, 0), route, top + 3.5, top + 0.5);
		assertNear(new Vector3(1, 0, 0), above.rotation().toWorld(new Vector3(1, 0, 0)));
		assertEquals(4.5, above.position().y(), 1.0e-9);
	}

	@Test
	void curvesTurnTheCarSmoothly() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "------7", "      |", "      |", "      |", "      |", "      |");
		RailRoute route = new RailRoute(track.rail(new Cell(3, 0, 0)), End.EAST);
		assertTrue(route.cover(track, -3, 8));
		Vector3 first = new Vector3(3.5, -1, 0.5);
		Vector3 last = new Vector3(0.5, -1, 0.5);
		Rotation before = null;

		for (double place = 0; place < 8; place += 0.1) {
			Rotation now = CarPose.of(PIVOT, first, last, new Vector3(1, 0, 0), route, place, place - 3).rotation();
			double jump = before == null ? 0 : now.toWorld(Vector3.FORWARD).minus(before.toWorld(Vector3.FORWARD)).length();
			assertTrue(jump < 0.08, "it jerks by " + jump + " at " + place);
			before = now;
		}

		assertNear(new Vector3(0, 0, 1), before.toWorld(new Vector3(1, 0, 0)));
	}
}

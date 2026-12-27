package dev.mechanicalrevolution.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LinearTravelTest {
	private static final LinearTravel.Track FREE = (place, direction) -> true;

	/** Runs until the structure rests and returns the number of ticks. */
	private static int run(LinearTravel travel, double speed, int wish, LinearTravel.Track track) {
		for (int tick = 1; tick < 1000; tick++) {
			if (travel.advance(speed, wish, track)) {
				assertEquals(Math.rint(travel.position()), travel.position(), 0, "not on the grid");
				return tick;
			}
		}

		throw new AssertionError("never arrives, position " + travel.position());
	}

	@Test
	void goesToTheEndAndBack() {
		LinearTravel travel = new LinearTravel(5);
		assertTrue(travel.wantsToMove(0.07, 1));
		assertEquals(72, run(travel, 0.07, 1, FREE), 1);
		assertEquals(5, travel.position());
		assertFalse(travel.wantsToMove(0.07, 1));
		assertTrue(travel.wantsToMove(0.07, -1));
		run(travel, 0.07, -1, FREE);
		assertEquals(0, travel.position());
		assertFalse(travel.wantsToMove(0.07, -1));
	}

	@Test
	void stopsInFrontOfObstaclesEvenWhenFast() {
		for (double speed : new double[] {0.013, 0.3, 1.0, 2.7}) {
			LinearTravel travel = new LinearTravel(10);
			run(travel, speed, 1, (place, direction) -> place != 3);
			assertEquals(3, travel.position(), "with speed " + speed);
		}
	}

	@Test
	void withoutDriveItRunsOnToTheNextPlace() {
		LinearTravel travel = new LinearTravel(10);

		for (int tick = 0; tick < 23; tick++) {
			assertFalse(travel.advance(0.1, 1, FREE));
		}

		assertEquals(2.3, travel.position(), 1.0e-9);
		run(travel, 0, 1, FREE);
		assertEquals(3, travel.position());

		// The same on the way back.
		for (int tick = 0; tick < 4; tick++) {
			travel.advance(0.1, -1, FREE);
		}

		run(travel, 0.1, 0, FREE);
		assertEquals(2, travel.position());
	}

	@Test
	void driveThatComesBackTakesOverAgain() {
		LinearTravel travel = new LinearTravel(10);
		travel.advance(0.4, 1, FREE);
		travel.advance(0, 1, FREE);
		travel.advance(0.4, -1, FREE);
		run(travel, 0.4, -1, FREE);
		assertEquals(0, travel.position());
	}

	@Test
	void targetsComeFirst() {
		LinearTravel travel = new LinearTravel(20);
		travel.setPosition(12);
		travel.setTarget(4);
		assertTrue(travel.wantsToMove(0.1, 1));
		run(travel, 0.1, 1, FREE);
		assertEquals(4, travel.position());
		assertTrue(Double.isNaN(travel.target()));
		travel.setTarget(400);
		run(travel, 0.1, -1, FREE);
		assertEquals(20, travel.position());
	}

	@Test
	void aLiftWaitsForDriveBetweenFloors() {
		LinearTravel travel = new LinearTravel(20);
		travel.setTarget(5);
		travel.advance(0.35, 1, FREE);

		for (int tick = 0; tick < 50; tick++) {
			assertFalse(travel.advance(0, 0, FREE));
		}

		assertEquals(0.35, travel.position(), 1.0e-9);
		run(travel, 0.35, 0, FREE);
		assertEquals(5, travel.position());
	}
}

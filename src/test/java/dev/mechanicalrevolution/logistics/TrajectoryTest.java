package dev.mechanicalrevolution.logistics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrajectoryTest {
	@Test
	void everythingLandsWhereItShould() {
		for (Trajectory kind : new Trajectory[] {Trajectory.ITEM, Trajectory.CREATURE, Trajectory.PLAYER}) {
			for (int distance = 3; distance <= 40; distance++) {
				int ticks = 12 + distance / 3;
				Trajectory.Throw flight = kind.to(distance, ticks);
				Trajectory.Place end = kind.after(ticks, flight.forward(), flight.up());
				assertEquals(distance, end.distance(), 1.0e-6, kind + " over " + distance);
				assertEquals(0, end.height(), 1.0e-6, kind + " over " + distance);
				assertTrue(kind.after(ticks / 2, flight.forward(), flight.up()).height() > 0.7, "it flies in an arc");
			}
		}
	}

	@Test
	void theGroundHoldsPlayersBack() {
		assertTrue(Trajectory.PLAYER.to(10, 15).forward() > 1.3 * Trajectory.CREATURE.to(10, 15).forward());
	}

	@Test
	void livingThingsNeedMoreSpeedThanItems() {
		assertTrue(Trajectory.CREATURE.to(30, 24).forward() > 1.5 * Trajectory.ITEM.to(30, 24).forward());
	}
}

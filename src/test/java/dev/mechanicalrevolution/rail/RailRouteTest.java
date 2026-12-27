package dev.mechanicalrevolution.rail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.rail.Rail.Cell;
import dev.mechanicalrevolution.rail.Rail.End;

class RailRouteTest {
	private static RailRoute start(TestTrack track, Cell cell, End towards) {
		return new RailRoute(track.rail(cell), towards);
	}

	private static void assertNear(Vector3 expected, Vector3 actual) {
		assertTrue(expected.minus(actual).length() < 1.0e-9, expected + " expected, but it is " + actual);
	}

	@Test
	void goesStraightOn() {
		TestTrack track = new TestTrack().lay(5, 0, 0, "----------");
		RailRoute route = start(track, new Cell(2, 5, 0), End.EAST);
		assertTrue(route.cover(track, -2, 6));
		assertNear(new Vector3(2.5, 5, 0.5), route.at(0));
		assertNear(new Vector3(8.5, 5, 0.5), route.at(6));
		assertNear(new Vector3(0.5, 5, 0.5), route.at(-2));
		assertFalse(route.cover(track, -2, 9), "the track ends");
		assertEquals(7.5, route.end(), 1.0e-9);
	}

	@Test
	void aLoopLeadsBackWithoutAnyJump() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "F--7", "|  |", "L--J");
		RailRoute route = start(track, new Cell(1, 0, 0), End.EAST);
		double round = 6 + 4 * Math.sqrt(0.5);
		assertTrue(route.cover(track, 0, 3 * round));
		assertNear(route.at(0), route.at(round));
		assertNear(route.at(1.3), route.at(1.3 + 2 * round));

		for (double place = 0; place < 2 * round; place += 0.1) {
			assertTrue(route.at(place + 0.1).minus(route.at(place)).length() < 0.1 + 1.0e-9);
		}
	}

	@Test
	void climbsAndDescends() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "-->").lay(1, 0, 0, "   -<").lay(0, 0, 0, "     -");
		// The second slope climbs back to the west, which means it leads down for a train that runs east.
		RailRoute route = start(track, new Cell(0, 0, 0), End.EAST);
		double slope = Math.sqrt(2);
		assertTrue(route.cover(track, 0, 1.5 + slope + 0.9));
		assertNear(new Vector3(2, 0, 0.5), route.at(1.5));
		assertNear(new Vector3(2.5, 0.5, 0.5), route.at(1.5 + slope / 2));
		assertNear(new Vector3(3.5, 1, 0.5), route.at(1.5 + slope + 0.5));

		TestTrack hill = new TestTrack().lay(0, 0, 0, "->  <-").lay(1, 0, 0, "  --");
		RailRoute over = start(hill, new Cell(0, 0, 0), End.EAST);
		assertTrue(over.cover(hill, 0, 0.5 + slope + 2 + slope + 0.5));
		assertNear(new Vector3(5.5, 0, 0.5), over.at(0.5 + slope + 2 + slope + 0.5));
		assertNear(new Vector3(3, 1, 0.5), over.at(0.5 + slope + 1));
	}

	@Test
	void crossingsAreCrossed() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "  | ", "--|--", "  | ");
		RailRoute east = start(track, new Cell(0, 0, 1), End.EAST);
		assertTrue(east.cover(track, 0, 4));
		assertNear(new Vector3(4.5, 0, 1.5), east.at(4));
		RailRoute south = start(track, new Cell(2, 0, 0), End.SOUTH);
		assertTrue(south.cover(track, 0, 2));
		assertNear(new Vector3(2.5, 0, 2.5), south.at(2));
	}

	@Test
	void switchesWorkUntilTheTrainIsThere() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "---7", "   |", "   |");
		track.put(new Cell(4, 0, 0), '-');
		RailRoute route = start(track, new Cell(1, 0, 0), End.EAST);
		assertEquals(new Cell(3, 0, 1), route.ahead(track, true, 0, 3).getLast().piece().rail().cell());
		track.put(new Cell(3, 0, 0), '-');
		assertEquals(new Cell(4, 0, 0), route.ahead(track, true, 0, 3).getLast().piece().rail().cell());
		assertTrue(route.cover(track, -1, 2.4));
		// Now the train stands on the switch. Throwing it again does not tear the train apart.
		track.put(new Cell(3, 0, 0), '7');
		assertNear(new Vector3(3.5, 0, 0.5), route.at(2));
		route.trim(-1, 0.2);
		assertTrue(route.cover(track, -1, 2.4));
		assertTrue(route.at(2.4).z() > 0.7, "the rails ahead are looked up again");
	}

	@Test
	void looksInBothDirections() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "----------");
		RailRoute route = start(track, new Cell(5, 0, 0), End.EAST);
		route.cover(track, -3, 0);
		List<RailRoute.Ahead> forward = route.ahead(track, true, 0, 100);
		assertEquals(0, forward.getFirst().middle(), 1.0e-9);
		assertEquals(4, forward.getLast().middle(), 1.0e-9);
		List<RailRoute.Ahead> backward = route.ahead(track, false, -3, 100);
		assertEquals(new Cell(2, 0, 0), backward.getFirst().piece().rail().cell());
		assertEquals(0, backward.getFirst().middle(), 1.0e-9);
		assertEquals(new Cell(0, 0, 0), backward.getLast().piece().rail().cell());
		assertEquals(2, backward.getLast().middle(), 1.0e-9);
	}

	@Test
	void findsRailsAndNoticesMissingOnes() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "-----");
		RailRoute route = start(track, new Cell(4, 0, 0), End.EAST);
		route.cover(track, -4, 0);
		assertEquals(-3, route.find(new Cell(1, 0, 0)), 1.0e-9);
		assertTrue(Double.isNaN(route.find(new Cell(1, 0, 1))));
		assertTrue(route.isIntact(track));
		track.remove(new Cell(1, 0, 0));
		assertFalse(route.isIntact(track));
		RailRoute restored = RailRoute.restore(route.pieces(), route.start());
		assertNear(route.at(-2.2), restored.at(-2.2));
	}
}

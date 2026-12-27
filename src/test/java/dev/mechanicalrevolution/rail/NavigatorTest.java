package dev.mechanicalrevolution.rail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.rail.Rail.Cell;
import dev.mechanicalrevolution.rail.Rail.End;

class NavigatorTest {
	private static final int LIMIT = 10_000;

	private static Navigator.Way way(TestTrack track, Cell start, End exit, Cell goal) {
		return Navigator.find(track, track.rail(start), exit, goal::equals, LIMIT);
	}

	/** Throws the switches of a way and drives along the ordinary rules of the track. */
	private static double drive(TestTrack track, Cell start, End exit, Cell goal, Navigator.Way way) {
		way.turnouts().forEach(turnout -> track.bend(turnout.rail()));
		RailRoute route = new RailRoute(track.rail(start), exit);

		for (RailRoute.Ahead ahead : route.ahead(track, true, 0.5 * track.rail(start).length(), 10_000)) {
			if (ahead.piece().rail().cell().equals(goal) && ahead.distance() >= 0) {
				return ahead.middle();
			}
		}

		return Double.NaN;
	}

	/** A main line with two sidings that branch off to the south and join it again. */
	private static TestTrack station() {
		return new TestTrack()
				.lay(0, 0, 0,
						"------------------------",
						"     |             |    ",
						"     L-------------J    ",
						"                        ",
						"");
	}

	@Test
	void followsAPlainTrack() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "-------7", "       |", "       L-----");
		Navigator.Way way = way(track, new Cell(0, 0, 0), End.EAST, new Cell(12, 0, 2));
		assertNotNull(way);
		assertEquals(List.of(), way.turnouts());
		assertEquals(drive(track, new Cell(0, 0, 0), End.EAST, new Cell(12, 0, 2), way), way.length(), 1.0e-9);
		assertNull(way(track, new Cell(0, 0, 0), End.WEST, new Cell(12, 0, 2)), "there is nothing behind the train");
	}

	@Test
	void throwsSwitchesIntoASidingAndBack() {
		TestTrack track = station();
		Cell start = new Cell(0, 0, 0);
		Cell siding = new Cell(12, 0, 2);
		Cell far = new Cell(23, 0, 0);
		Navigator.Way in = way(track, start, End.EAST, siding);
		assertNotNull(in);
		assertEquals(1, in.turnouts().size());
		assertEquals(new Rail(new Cell(5, 0, 0), End.WEST, End.SOUTH), in.turnouts().getFirst().rail());
		assertEquals(4, in.turnouts().getFirst().distance(), 1.0e-9);
		assertEquals(in.length(), drive(track, start, End.EAST, siding, in), 1.0e-9);

		// The first switch still points to the siding. A train that goes straight on throws it back.
		Navigator.Way past = way(track, start, End.EAST, far);
		assertNotNull(past);
		assertTrue(past.turnouts().stream().noneMatch(turnout -> turnout.rail().isCurve()), past.toString());
		assertEquals(past.length(), drive(track, start, End.EAST, far, past), 1.0e-9);

		Navigator.Way out = way(track, siding, End.EAST, far);
		assertNotNull(out);
		assertEquals(List.of(new Rail(new Cell(19, 0, 0), End.SOUTH, End.EAST)), out.turnouts().stream().map(Navigator.Turnout::rail).toList());
		assertEquals(out.length(), drive(track, siding, End.EAST, far, out), 1.0e-9);
	}

	@Test
	void choosesTheShorterWay() {
		TestTrack track = station();
		Cell middle = new Cell(12, 0, 0);
		Navigator.Way way = way(track, new Cell(0, 0, 0), End.EAST, middle);
		assertNotNull(way);
		assertEquals(11.5, way.length(), 1.0e-9);
	}

	@Test
	void goesStraightOverCrossings() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "   |   ", "   |   ", "-------", "   |   ", "   |   ");
		Navigator.Way straight = way(track, new Cell(0, 0, 2), End.EAST, new Cell(6, 0, 2));
		assertNotNull(straight);
		assertTrue(straight.turnouts().stream().noneMatch(turnout -> turnout.rail().isCurve()));
		Navigator.Way around = way(track, new Cell(0, 0, 2), End.EAST, new Cell(3, 0, 0));
		assertNotNull(around);
		assertEquals(new Rail(new Cell(3, 0, 2), End.WEST, End.NORTH), around.turnouts().getFirst().rail());

		// Powered rails cannot be bent, so the crossing only leads straight on.
		track.stiffen(new Cell(3, 0, 2));
		assertNotNull(way(track, new Cell(0, 0, 2), End.EAST, new Cell(6, 0, 2)));
		assertNull(way(track, new Cell(0, 0, 2), End.EAST, new Cell(3, 0, 0)));
	}

	@Test
	void climbsAndFindsSwitchesOnTheHill() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "--->").lay(1, 4, 0, "-----", "  |  ", "  |  ");
		Navigator.Way way = way(track, new Cell(0, 0, 0), End.EAST, new Cell(6, 1, 2));
		assertNotNull(way);
		assertEquals(1, way.turnouts().size());
		assertEquals(way.length(), drive(track, new Cell(0, 0, 0), End.EAST, new Cell(6, 1, 2), way), 1.0e-9);
	}

	@Test
	void parallelTracksStaySeparate() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "----------", "----------");
		assertNull(way(track, new Cell(0, 0, 0), End.EAST, new Cell(9, 0, 1)));
	}

	@Test
	void loopsEndTheSearch() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "F------7", "|      |", "L------J");
		assertNull(way(track, new Cell(3, 0, 0), End.EAST, new Cell(99, 0, 0)));
		Navigator.Way once = way(track, new Cell(3, 0, 0), End.EAST, new Cell(2, 0, 0));
		assertNotNull(once);
		Navigator.Way back = way(track, new Cell(3, 0, 0), End.WEST, new Cell(2, 0, 0));
		assertTrue(back.length() < once.length());
	}

	@Test
	void givesUpAfterAWhile() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "-".repeat(400));
		assertNull(Navigator.find(track, track.rail(new Cell(0, 0, 0)), End.EAST, new Cell(300, 0, 0)::equals, 200));
	}
}

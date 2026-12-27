package dev.mechanicalrevolution.fluid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Draws small pipe systems as text: P pump, = pipe, T tank, x closed valve. Up is towards the first line. */
class PipeSearchTest {
	private record Spot(int column, int row) {
	}

	private static PipeSearch.Result<Spot> search(double pressure, int downhill, String... rows) {
		PipeSearch<Spot> search = new PipeSearch<>(spot -> around(spot), spot -> at(rows, spot) == '=', spot -> at(rows, spot) == 'T', 64);

		for (int row = 0; row < rows.length; row++) {
			int column = rows[row].indexOf('P');

			if (column >= 0) {
				return search.run(new Spot(column, row), new PipeSearch.Step<>(new Spot(column + 1, row), 0), pressure, downhill);
			}
		}

		throw new IllegalArgumentException("No pump");
	}

	private static List<PipeSearch.Step<Spot>> around(Spot spot) {
		List<PipeSearch.Step<Spot>> result = new ArrayList<>();
		result.add(new PipeSearch.Step<>(new Spot(spot.column() + 1, spot.row()), 0));
		result.add(new PipeSearch.Step<>(new Spot(spot.column() - 1, spot.row()), 0));
		result.add(new PipeSearch.Step<>(new Spot(spot.column(), spot.row() - 1), 1));
		result.add(new PipeSearch.Step<>(new Spot(spot.column(), spot.row() + 1), -1));
		return result;
	}

	private static char at(String[] rows, Spot spot) {
		return spot.row() < 0 || spot.row() >= rows.length || spot.column() < 0 || spot.column() >= rows[spot.row()].length() ? ' '
				: rows[spot.row()].charAt(spot.column());
	}

	@Test
	void findsAllTanksBehindBranches() {
		PipeSearch.Result<Spot> result = search(3, 1,
				"   T   ",
				"P==== T",
				"   = = ",
				"   ===T");
		assertEquals(2, result.ends().size());
		assertEquals(9, result.pipes().size());
	}

	@Test
	void closedValveStopsTheFlow() {
		assertEquals(0, search(3, 1, "P==x==T").ends().size());
		assertEquals(1, search(3, 1, "P=====T").ends().size());
	}

	@Test
	void pressureLimitsTheHeight() {
		String[] tower = {" T ", " = ", " = ", " = ", " = ", "P= "};
		assertEquals(0, search(0.5, 1, tower).ends().size());
		PipeSearch.Result<Spot> strong = search(1.0, 1, tower);
		assertEquals(1, strong.ends().size());
		assertTrue(strong.ends().getFirst().pressure() < 0.45);
		// Sucking liquid down from a tower needs hardly any pressure.
		assertEquals(1, search(0.2, -1, tower).ends().size());
	}

	@Test
	void loopsDoNotHang() {
		PipeSearch.Result<Spot> result = search(3, 1,
				"P=== ",
				" = = ",
				" ===T");
		assertEquals(8, result.pipes().size());
		assertEquals(1, result.ends().size());
	}
}

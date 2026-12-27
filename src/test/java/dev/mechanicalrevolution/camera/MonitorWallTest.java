package dev.mechanicalrevolution.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;

class MonitorWallTest {
	/** The wall of the monitor at a place in a drawing, whose last line is the lowest one. */
	private static MonitorWall wall(int x, int y, String... rows) {
		return MonitorWall.of((right, up) -> {
			int column = x + right;
			int row = rows.length - 1 - y - up;
			return row >= 0 && row < rows.length && column >= 0 && column < rows[row].length() && rows[row].charAt(column) == '#';
		});
	}

	@Test
	void aSingleMonitorIsItsOwnWall() {
		MonitorWall wall = wall(0, 0, "#");
		assertEquals(new MonitorWall(0, 0, 1, 1), wall);
		assertTrue(wall.isFirst());
	}

	@Test
	void aRectangleIsOneWall() {
		assertEquals(new MonitorWall(0, 0, 4, 3), wall(0, 0, "####", "####", "####"));
		assertEquals(new MonitorWall(2, 1, 4, 3), wall(2, 1, "####", "####", "####"));
	}

	@Test
	void differentRowsAreSeparateWalls() {
		assertEquals(new MonitorWall(0, 0, 4, 1), wall(0, 0, "##  ", "##  ", "####"));
		assertEquals(new MonitorWall(1, 1, 2, 2), wall(1, 2, "##  ", "##  ", "####"));
	}

	@Test
	void longWallsAreCut() {
		String row = "#".repeat(19);
		assertEquals(new MonitorWall(7, 0, 8, 1), wall(7, 0, row));
		assertEquals(new MonitorWall(0, 0, 8, 1), wall(8, 0, row));
		assertEquals(new MonitorWall(2, 0, 3, 1), wall(18, 0, row));
	}

	/** Whatever players build, every monitor has to belong to exactly one wall that all its members agree about. */
	@RepeatedTest(40)
	void neighboursAgree(RepetitionInfo info) {
		Random random = new Random(info.getCurrentRepetition());
		int size = 3 + random.nextInt(9);
		String[] rows = new String[size];

		for (int row = 0; row < size; row++) {
			StringBuilder text = new StringBuilder();

			for (int column = 0; column < size; column++) {
				text.append(random.nextInt(6) == 0 ? ' ' : '#');
			}

			rows[row] = text.toString();
		}

		Set<Integer> covered = new HashSet<>();
		int monitors = 0;

		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				if (rows[size - 1 - y].charAt(x) != '#') {
					continue;
				}

				monitors++;
				MonitorWall wall = wall(x, y, rows);

				if (!wall.isFirst()) {
					continue;
				}

				for (int up = 0; up < wall.height(); up++) {
					for (int right = 0; right < wall.width(); right++) {
						assertTrue(covered.add((y + up) * size + x + right), "two walls share a monitor");
						assertEquals(new MonitorWall(right, up, wall.width(), wall.height()), wall(x + right, y + up, rows));
					}
				}
			}
		}

		assertEquals(monitors, covered.size(), "a monitor belongs to no wall");
	}
}

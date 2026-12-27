package dev.mechanicalrevolution.rail;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import dev.mechanicalrevolution.rail.Rail.Cell;
import dev.mechanicalrevolution.rail.Rail.End;

/** Track drawn with letters, seen from above with north at the top. */
final class TestTrack implements Navigator.Yard {
	private final Map<Cell, Rail> rails = new HashMap<>();
	/** Rails that cannot be bent, like powered ones. */
	private final Set<Cell> stiff = new HashSet<>();

	/**
	 * Lays rails: {@code -} and {@code |} are straight, {@code L J 7 F} are curves shaped like the letters, {@code > < ^ v} climb
	 * in the direction in which they point.
	 */
	TestTrack lay(int y, int x, int z, String... rows) {
		for (int row = 0; row < rows.length; row++) {
			for (int column = 0; column < rows[row].length(); column++) {
				char letter = rows[row].charAt(column);

				if (letter != ' ') {
					put(new Cell(x + column, y, z + row), letter);
				}
			}
		}

		return this;
	}

	void put(Cell cell, char letter) {
		rails.put(cell, switch (letter) {
			case '-' -> new Rail(cell, End.WEST, End.EAST);
			case '|' -> new Rail(cell, End.NORTH, End.SOUTH);
			case 'L' -> new Rail(cell, End.NORTH, End.EAST);
			case 'J' -> new Rail(cell, End.NORTH, End.WEST);
			case '7' -> new Rail(cell, End.SOUTH, End.WEST);
			case 'F' -> new Rail(cell, End.SOUTH, End.EAST);
			case '>' -> new Rail(cell, End.WEST, End.EAST.up());
			case '<' -> new Rail(cell, End.EAST, End.WEST.up());
			case '^' -> new Rail(cell, End.SOUTH, End.NORTH.up());
			case 'v' -> new Rail(cell, End.NORTH, End.SOUTH.up());
			default -> throw new IllegalArgumentException("unknown rail " + letter);
		});
	}

	void bend(Rail rail) {
		rails.put(rail.cell(), rail);
	}

	void stiffen(Cell cell) {
		stiff.add(cell);
	}

	@Override
	public boolean isFlexible(Cell cell) {
		return !stiff.contains(cell);
	}

	void remove(Cell cell) {
		rails.remove(cell);
	}

	@Override
	public Rail rail(Cell cell) {
		return rails.get(cell);
	}
}

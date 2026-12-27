package dev.mechanicalrevolution.camera;

/**
 * Monitors side by side that show one large picture. Rows of the same length on top of each other belong together, so every
 * monitor finds the same wall as its neighbours, whatever shape they have built.
 *
 * @param left   how many monitors of the wall are to the left of this one, as seen by somebody who looks at it
 * @param below  how many are below it
 * @param width  how many are side by side
 * @param height how many are on top of each other
 */
public record MonitorWall(int left, int below, int width, int height) {
	public static final int WIDEST = 8;
	public static final int HIGHEST = 6;
	/** Nobody needs to look further than this for the end of a row. */
	private static final int FARTHEST = 64;

	/** Where monitors are that look in the same direction. */
	@FunctionalInterface
	public interface Grid {
		/** Whether there is one so many places to the right of the monitor in question and above it. */
		boolean has(int right, int up);
	}

	/** Finds the wall of the monitor at the origin of a grid. */
	public static MonitorWall of(Grid grid) {
		int left = end(grid, 0, -1);
		int right = end(grid, 0, 1);
		int below = 0;
		int above = 0;

		while (below < FARTHEST && isSameRow(grid, -below - 1, left, right)) {
			below++;
		}

		while (above < FARTHEST && isSameRow(grid, above + 1, left, right)) {
			above++;
		}

		// Very long walls are cut into several ones.
		int firstColumn = left / WIDEST * WIDEST;
		int firstRow = below / HIGHEST * HIGHEST;
		return new MonitorWall(left - firstColumn, below - firstRow, Math.min(WIDEST, left + right + 1 - firstColumn),
				Math.min(HIGHEST, below + above + 1 - firstRow));
	}

	/** How many monitors follow without a gap in a direction. */
	private static int end(Grid grid, int row, int step) {
		int count = 0;

		while (count < FARTHEST && grid.has(step * (count + 1), row)) {
			count++;
		}

		return count;
	}

	private static boolean isSameRow(Grid grid, int row, int left, int right) {
		return grid.has(0, row) && end(grid, row, -1) == left && end(grid, row, 1) == right;
	}

	/** Whether this is the monitor in the lower left corner, which draws the picture for all of them. */
	public boolean isFirst() {
		return left == 0 && below == 0;
	}
}

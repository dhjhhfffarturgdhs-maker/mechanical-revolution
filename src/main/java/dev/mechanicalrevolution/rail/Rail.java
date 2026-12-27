package dev.mechanicalrevolution.rail;

import dev.mechanicalrevolution.physics.Vector3;

/** One block of track. A train follows the straight line between its two ends. */
public record Rail(Cell cell, End first, End second) {
	/** A place in the grid of blocks. */
	public record Cell(int x, int y, int z) {
		public Cell offset(int dx, int dy, int dz) {
			return new Cell(x + dx, y + dy, z + dz);
		}
	}

	/**
	 * One end of a rail in the middle of an edge of its block.
	 *
	 * @param x      -1 for west, 1 for east
	 * @param z      -1 for north, 1 for south
	 * @param raised whether it lies at the upper edge of the block, as the higher end of a slope does
	 */
	public record End(int x, int z, boolean raised) {
		public static final End NORTH = new End(0, -1, false);
		public static final End SOUTH = new End(0, 1, false);
		public static final End WEST = new End(-1, 0, false);
		public static final End EAST = new End(1, 0, false);

		public End up() {
			return new End(x, z, true);
		}

		boolean faces(End other) {
			return x == -other.x && z == -other.z;
		}
	}

	public End other(End end) {
		return end.equals(first) ? second : first;
	}

	/** Where an end is in the world, at the height of the floor below the rail. */
	public Vector3 place(End end) {
		return new Vector3(cell.x + 0.5 + 0.5 * end.x, cell.y + (end.raised ? 1 : 0), cell.z + 0.5 + 0.5 * end.z);
	}

	public double length() {
		return place(first).minus(place(second)).length();
	}

	public boolean isCurve() {
		return !first.faces(second);
	}

	public boolean isLevel() {
		return !first.raised && !second.raised;
	}

	/** The end that belongs to a rail coming from the given direction, or null when this rail leads elsewhere. */
	private End entry(End from, boolean raised) {
		return first.faces(from) && first.raised == raised ? first : second.faces(from) && second.raised == raised ? second : null;
	}

	/** A rail together with the end at which a train enters it. */
	public record Entry(Rail rail, End end) {
	}

	/**
	 * Finds the rail that continues this one.
	 *
	 * @param exit end at which a train leaves this rail
	 */
	public Entry next(Track track, End exit) {
		Cell ahead = cell.offset(exit.x, exit.raised ? 1 : 0, exit.z);
		Rail level = track.rail(ahead);

		if (level != null) {
			End entry = level.entry(exit, false);

			if (entry != null) {
				return new Entry(level, entry);
			}

			if (level.isLevel() && !level.isCurve() && leadsOn(track, ahead, exit)) {
				// Two tracks cross. Trains go straight on over the rail of the other one.
				Rail crossing = new Rail(ahead, new End(-exit.x, -exit.z, false), new End(exit.x, exit.z, false));
				return new Entry(crossing, crossing.first);
			}
		}

		Rail lower = track.rail(ahead.offset(0, -1, 0));
		End entry = lower == null ? null : lower.entry(exit, true);
		return entry == null ? null : new Entry(lower, entry);
	}

	private static boolean leadsOn(Track track, Cell crossing, End direction) {
		Rail behind = track.rail(crossing.offset(direction.x, 0, direction.z));
		return behind != null && behind.entry(direction, false) != null;
	}
}

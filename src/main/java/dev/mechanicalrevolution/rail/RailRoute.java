package dev.mechanicalrevolution.rail;

import java.util.ArrayList;
import java.util.List;

import dev.mechanicalrevolution.physics.Vector3;

/**
 * The rails a train stands on, in the order in which it runs over them. Places on the route are given in metres, counted
 * from the rail with which it began.
 *
 * <p>Only the part below the train is fixed. What lies ahead is looked up again in every tick, so switches may still be
 * thrown until the train has reached them.
 */
public final class RailRoute {
	/** One rail with the direction in which it is passed when the train runs forward. */
	public record Piece(Rail rail, Rail.End from, Rail.End to) {
		private static Piece entering(Rail.Entry entry) {
			return new Piece(entry.rail(), entry.end(), entry.rail().other(entry.end()));
		}

		private Piece reversed() {
			return new Piece(rail, to, from);
		}

		public double length() {
			return rail.length();
		}

		Vector3 at(double share) {
			Vector3 begin = rail.place(from);
			return begin.plus(rail.place(to).minus(begin), share);
		}
	}

	/**
	 * A rail ahead of the train.
	 *
	 * @param distance way in metres to where it begins
	 */
	public record Ahead(Piece piece, double distance) {
		/** Way to the middle of the rail. */
		public double middle() {
			return distance + piece.length() / 2;
		}
	}

	private final List<Piece> pieces = new ArrayList<>();
	private double start;
	private double end;

	/**
	 * @param rail    where the route begins; its middle is the place 0
	 * @param towards end of the rail to which forward leads
	 */
	public RailRoute(Rail rail, Rail.End towards) {
		pieces.add(new Piece(rail, rail.other(towards), towards));
		start = -rail.length() / 2;
		end = rail.length() / 2;
	}

	private RailRoute(List<Piece> pieces, double start) {
		this.pieces.addAll(pieces);
		this.start = start;
		end = start + pieces.stream().mapToDouble(Piece::length).sum();
	}

	/** Restores a route from a save file. */
	public static RailRoute restore(List<Piece> pieces, double start) {
		return new RailRoute(pieces, start);
	}

	public double start() {
		return start;
	}

	public double end() {
		return end;
	}

	public List<Piece> pieces() {
		return List.copyOf(pieces);
	}

	/**
	 * Makes the route long enough for a train that wants to stand between two places.
	 *
	 * @return whether there are enough rails
	 */
	public boolean cover(Track track, double rear, double front) {
		while (end < front) {
			Piece last = pieces.getLast();
			Rail.Entry next = last.rail.next(track, last.to);

			if (next == null) {
				return false;
			}

			pieces.add(Piece.entering(next));
			end += next.rail().length();
		}

		while (start > rear) {
			Piece first = pieces.getFirst();
			Rail.Entry next = first.rail.next(track, first.from);

			if (next == null) {
				return false;
			}

			pieces.addFirst(Piece.entering(next).reversed());
			start -= next.rail().length();
		}

		return true;
	}

	/** Forgets the rails the train has left. */
	public void trim(double rear, double front) {
		while (pieces.size() > 1 && start + pieces.getFirst().length() < rear) {
			start += pieces.removeFirst().length();
		}

		while (pieces.size() > 1 && end - pieces.getLast().length() > front) {
			end -= pieces.removeLast().length();
		}
	}

	/** Position in the world. Beyond its ends the route goes on straight. */
	public Vector3 at(double place) {
		double from = start;

		for (int index = 0; index < pieces.size(); index++) {
			Piece piece = pieces.get(index);

			if (place < from + piece.length() || index == pieces.size() - 1) {
				return piece.at((place - from) / piece.length());
			}

			from += piece.length();
		}

		throw new IllegalStateException("a route is never empty");
	}

	/**
	 * Place of the middle of a rail, or NaN when the route does not lead over it. Loops may pass it several times, then the
	 * place closest to the beginning of the route counts.
	 */
	public double find(Rail.Cell cell) {
		double from = start;
		double found = Double.NaN;

		for (Piece piece : pieces) {
			double middle = from + piece.length() / 2;

			if (piece.rail.cell().equals(cell) && !(Math.abs(middle) >= Math.abs(found))) {
				found = middle;
			}

			from += piece.length();
		}

		return found;
	}

	/** Place of the middle of the rail closest to another place. */
	public double nearestMiddle(double place) {
		double from = start;
		double found = start;

		for (Piece piece : pieces) {
			double middle = from + piece.length() / 2;
			found = Math.abs(middle - place) < Math.abs(found - place) ? middle : found;
			from += piece.length();
		}

		return found;
	}

	/**
	 * Looks at the rails ahead without occupying them.
	 *
	 * @param forward  direction in which the train runs
	 * @param from     place of the wheels that come first
	 * @param distance how far to look
	 * @return all rails up to that distance, beginning with the one below the wheels
	 */
	public List<Ahead> ahead(Track track, boolean forward, double from, double distance) {
		List<Ahead> result = new ArrayList<>();
		double way = forward ? start - from : from - end;

		for (Piece piece : forward ? pieces : pieces.reversed()) {
			if (way + piece.length() > 0) {
				result.add(new Ahead(forward ? piece : piece.reversed(), way));
			}

			way += piece.length();
		}

		Piece last = forward ? pieces.getLast() : pieces.getFirst().reversed();

		while (way < distance) {
			Rail.Entry next = last.rail.next(track, last.to);

			if (next == null) {
				break;
			}

			last = Piece.entering(next);
			result.add(new Ahead(last, way));
			way += last.length();
		}

		return result;
	}

	/** Whether all rails still lie where the train stands. */
	public boolean isIntact(Track track) {
		return pieces.stream().allMatch(piece -> track.rail(piece.rail.cell()) != null);
	}
}

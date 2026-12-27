package dev.mechanicalrevolution.logistics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToDoubleFunction;

import org.jetbrains.annotations.Nullable;

/**
 * Items on one conveyor block, ordered from the front to the back. Positions run from 0 at the entry to 1 at the exit.
 * Items never overtake each other and always keep a small distance, so a blocked line fills up from its end.
 *
 * <p>Server and players run the same code, which is why a moving line needs almost no messages.
 *
 * @param <T> what is transported
 */
public final class CargoLine<T> {
	/** Room an ordinary item takes. */
	public static final double SPACING = 0.28;

	/** One item on its way. */
	public static final class Cargo<T> {
		private T load;
		private double position;
		private double previousPosition;
		private double side;
		private double previousSide;

		private Cargo(T load, double position, double side) {
			this.load = load;
			this.position = position;
			this.side = side;
			previousPosition = position;
			previousSide = side;
		}

		public T load() {
			return load;
		}

		public void setLoad(T load) {
			this.load = load;
		}

		public double position() {
			return position;
		}

		/** Distance from the middle of the belt, positive to the left. Items that join from the side slide into the middle. */
		public double side() {
			return side;
		}

		/** Puts the item somewhere at once, without gliding there. */
		public void place(double newPosition) {
			position = newPosition;
			previousPosition = newPosition;
		}

		public double position(double partialTick) {
			return previousPosition + (position - previousPosition) * partialTick;
		}

		public double side(double partialTick) {
			return previousSide + (side - previousSide) * partialTick;
		}
	}

	/** Tries to pass an item on when it reaches the end. */
	@FunctionalInterface
	public interface Handover<T> {
		/**
		 * @param overshoot how far the item has already moved beyond the end
		 * @return whether the item is gone
		 */
		boolean pass(Cargo<T> cargo, double overshoot);
	}

	private final List<Cargo<T>> cargo = new ArrayList<>();
	private final List<Cargo<T>> view = Collections.unmodifiableList(cargo);
	private final ToDoubleFunction<T> size;

	public CargoLine() {
		this(load -> SPACING);
	}

	/**
	 * @param size how much of the belt something takes. Two neighbours touch each other when half of the one and half of the
	 *             other lie between their positions
	 */
	public CargoLine(ToDoubleFunction<T> size) {
		this.size = size;
	}

	private double gap(T first, T second) {
		return (size.applyAsDouble(first) + size.applyAsDouble(second)) / 2;
	}

	/** All items, the one closest to the exit first. */
	public List<Cargo<T>> cargo() {
		return view;
	}

	public boolean isEmpty() {
		return cargo.isEmpty();
	}

	public void clear() {
		cargo.clear();
	}

	/** Whether there is room for something at a position. */
	public boolean hasRoom(T load, double position) {
		for (Cargo<T> present : cargo) {
			if (Math.abs(present.position - position) < gap(present.load, load)) {
				return false;
			}
		}

		return true;
	}

	/** Puts an item on the belt. The caller has checked {@link #hasRoom}. */
	public Cargo<T> add(T load, double position, double side) {
		Cargo<T> added = new Cargo<>(load, position, side);
		int index = 0;

		while (index < cargo.size() && cargo.get(index).position >= position) {
			index++;
		}

		cargo.add(index, added);
		return added;
	}

	public void remove(Cargo<T> gone) {
		cargo.remove(gone);
	}

	/** Moves all items. Nothing is in the way behind the exit. */
	public void advance(double distance, double exit, Handover<T> handover) {
		advance(distance, exit, null, handover);
	}

	/**
	 * Moves all items.
	 *
	 * @param distance how far they move in this tick
	 * @param exit     position at which items leave this block
	 * @param next     the line that goes on behind position 1, or null
	 * @param handover receives every item that arrives at the exit
	 */
	public void advance(double distance, double exit, @Nullable CargoLine<T> next, Handover<T> handover) {
		double limit = Double.POSITIVE_INFINITY;

		if (next != null && !next.isEmpty() && !isEmpty()) {
			Cargo<T> ahead = next.cargo.getLast();
			limit = 1 + ahead.position - gap(ahead.load, cargo.getFirst().load);
		}

		for (int index = 0; index < cargo.size(); index++) {
			Cargo<T> moving = cargo.get(index);
			moving.previousPosition = moving.position;
			moving.previousSide = moving.side;
			double wanted = moving.position + distance;
			moving.side = approach(moving.side, distance);

			if (wanted >= exit && limit >= exit && handover.pass(moving, wanted - exit)) {
				cargo.remove(index--);
				continue;
			}

			// Never backwards: an item that was placed a little too close simply waits.
			moving.position = Math.max(moving.position, Math.min(wanted, Math.min(exit, limit)));
			limit = index + 1 < cargo.size() ? moving.position - gap(moving.load, cargo.get(index + 1).load) : 0;
		}
	}

	private static double approach(double side, double distance) {
		return Math.abs(side) <= distance ? 0.0 : side - Math.copySign(distance, side);
	}
}

package dev.mechanicalrevolution.rail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import dev.mechanicalrevolution.rail.Rail.Cell;
import dev.mechanicalrevolution.rail.Rail.End;

/**
 * Finds the shortest way over the rails to a goal and tells how the switches on it have to lie.
 *
 * <p>A switch is a level rail to which three or four others lead. A train may leave it on every side except the one it came
 * from. Two switches need at least one ordinary rail between them, otherwise nobody could tell which way they belong.
 */
public final class Navigator {
	/** Way in metres a train would rather go than bend at a crossing. */
	private static final double BEND = 2;
	private static final List<End> SIDES = List.of(End.NORTH, End.EAST, End.SOUTH, End.WEST);

	/** Track with rails that can be bent. */
	public interface Yard extends Track {
		boolean isFlexible(Cell cell);
	}

	/**
	 * A switch on the way.
	 *
	 * @param rail     the shape it needs
	 * @param distance way in metres from the start to the beginning of this rail
	 */
	public record Turnout(Rail rail, double distance) {
	}

	/**
	 * @param length   way in metres from the start to the middle of the goal
	 * @param turnouts all switches in the order in which the train reaches them
	 */
	public record Way(double length, List<Turnout> turnouts) {
	}

	/** A rail that has been reached. The effort is the distance plus a surcharge for bends. */
	private record Step(Rail rail, End from, boolean isSwitch, double distance, double effort, @Nullable Step before) {
		private End to() {
			return rail.other(from);
		}
	}

	/** Two steps that leave the same rail at the same end lead to the same places. */
	private record Place(Cell cell, End to) {
	}

	private Navigator() {
	}

	/**
	 * Searches for a goal.
	 *
	 * @param last  the rail on which the train stands
	 * @param exit  end at which the train leaves it
	 * @param limit how many rails to look at
	 * @return the shortest way, or null if there is none
	 */
	public static @Nullable Way find(Yard yard, Rail last, End exit, Predicate<Cell> goal, int limit) {
		PriorityQueue<Step> open = new PriorityQueue<>(Comparator.comparingDouble(Step::effort));
		Set<Place> seen = new HashSet<>();
		open.addAll(onward(yard, new Step(last, last.other(exit), false, -last.length(), 0, null)));

		for (int looked = 0; looked < limit && !open.isEmpty(); looked++) {
			Step step = open.remove();

			if (!seen.add(new Place(step.rail.cell(), step.to()))) {
				continue;
			}

			if (goal.test(step.rail.cell())) {
				return new Way(step.distance + step.rail.length() / 2, turnouts(step));
			}

			open.addAll(onward(yard, step));
		}

		return null;
	}

	private static List<Turnout> turnouts(Step goal) {
		List<Turnout> result = new ArrayList<>();

		for (Step step = goal; step != null; step = step.before) {
			if (step.isSwitch) {
				result.add(new Turnout(step.rail, step.distance));
			}
		}

		Collections.reverse(result);
		return result;
	}

	/** All rails a train can reach next. */
	private static List<Step> onward(Yard yard, Step step) {
		End exit = step.to();
		double distance = step.distance + step.rail.length();
		Cell ahead = step.rail.cell().offset(exit.x(), exit.raised() ? 1 : 0, exit.z());

		if (isSwitch(yard, ahead)) {
			End back = new End(-exit.x(), -exit.z(), false);
			List<Step> result = new ArrayList<>();

			for (End side : SIDES) {
				if (!side.equals(back) && leadsTo(yard, ahead, side)) {
					Rail rail = new Rail(ahead, back, side);
					result.add(new Step(rail, back, true, distance, step.effort + rail.length() + (rail.isCurve() ? BEND : 0), step));
				}
			}

			return result;
		}

		Rail.Entry next = step.rail.next(yard, exit);
		return next == null ? List.of() : List.of(new Step(next.rail(), next.end(), false, distance, step.effort + next.rail().length(), step));
	}

	/** Whether a rail can send trains to more than one side. */
	public static boolean isSwitch(Yard yard, Cell cell) {
		Rail rail = yard.rail(cell);
		return rail != null && rail.isLevel() && yard.isFlexible(cell) && SIDES.stream().filter(side -> leadsTo(yard, cell, side)).count() >= 3;
	}

	/** Whether the rail on one side of a place ends there. */
	private static boolean leadsTo(Track track, Cell cell, End side) {
		Cell neighbour = cell.offset(side.x(), 0, side.z());
		Rail level = track.rail(neighbour);
		Rail lower = track.rail(neighbour.offset(0, -1, 0));
		End back = new End(-side.x(), -side.z(), false);
		return level != null && (level.first().equals(back) || level.second().equals(back))
				|| lower != null && (lower.first().equals(back.up()) || lower.second().equals(back.up()));
	}
}

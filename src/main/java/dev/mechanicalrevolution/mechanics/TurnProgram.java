package dev.mechanicalrevolution.mechanics;

import java.util.ArrayList;
import java.util.List;

/**
 * A short list of turns and pauses, and how far it has got. It tells a gearbox what to do so that the shaft behind it turns
 * by exact angles. All angles are in degrees.
 */
public final class TurnProgram {
	public static final int MAX_STEPS = 6;
	/** Smallest gear ratio. Whatever would need a smaller one is not worth another tick. */
	private static final double SMALLEST_RATIO = 0.002;
	/** Change of the drive within one tick that is still called steady. */
	private static final double STEADY = 0.03;
	/** Angle by which a turn may miss its goal. The next turn makes up for it. */
	private static final double TOLERANCE = 0.25;

	/** What a step does. */
	public enum Action {
		/** Turns the same way as the drive. */
		FORWARD(15, 7200, 15),
		/** Turns the other way. */
		BACKWARD(15, 7200, 15),
		/** Stands still for some tenths of a second. */
		PAUSE(5, 600, 5),
		/** Stands still until the next redstone signal. */
		SIGNAL(0, 0, 1);

		private final int least;
		private final int most;
		private final int unit;

		Action(int least, int most, int unit) {
			this.least = least;
			this.most = most;
			this.unit = unit;
		}

		public int least() {
			return least;
		}

		public int most() {
			return most;
		}

		/** Distance between two neighbouring amounts. */
		public int unit() {
			return unit;
		}

		public boolean isTurn() {
			return this == FORWARD || this == BACKWARD;
		}

		/** The action with a number from a message or save file. Unknown numbers become a turn. */
		public static Action byNumber(int number) {
			return number >= 0 && number < values().length ? values()[number] : FORWARD;
		}
	}

	/** One line of the program. The amount is always one that its action allows. */
	public record Step(Action action, int amount) {
		public Step {
			int inside = Math.clamp(amount, action.least, action.most);
			amount = Math.min(action.most, action.least + Math.round((float) (inside - action.least) / action.unit) * action.unit);
		}
	}

	private List<Step> steps = List.of(new Step(Action.FORWARD, 360));
	private int current = -1;
	/** Degrees of a turn or ticks of a pause that are left. */
	private double left;
	/** Degrees by which the shaft stands too far forward because turns never end exactly. */
	private double excess;
	/** Turn of the drive in the last tick. */
	private double lastDriveTurn;

	public List<Step> steps() {
		return steps;
	}

	/** Changes the program and stops it. */
	public void setSteps(List<Step> wanted) {
		steps = List.copyOf(wanted.subList(0, Math.min(MAX_STEPS, wanted.size())));
		stop();
	}

	public boolean isRunning() {
		return current >= 0;
	}

	/** Number of the step that is being carried out, or -1. */
	public int current() {
		return current;
	}

	public double left() {
		return left;
	}

	public double excess() {
		return excess;
	}

	/** Continues where a saved program was. */
	public void restore(List<Step> savedSteps, int savedCurrent, double savedLeft, double savedExcess) {
		setSteps(savedSteps);
		current = savedCurrent >= 0 && savedCurrent < steps.size() ? savedCurrent : -1;
		left = savedLeft;
		excess = savedExcess;
	}

	public void start() {
		current = -1;
		next();
	}

	public void stop() {
		current = -1;
		left = 0;
	}

	private void next() {
		current++;

		if (current >= steps.size()) {
			stop();
			return;
		}

		Step step = steps.get(current);
		left = switch (step.action) {
			case FORWARD -> step.amount - excess;
			case BACKWARD -> step.amount + excess;
			case PAUSE -> 2 * step.amount;
			case SIGNAL -> 0;
		};
	}

	/** 1 while the output has to turn with the drive, -1 while it has to turn against it and 0 while it has to stand still. */
	public int direction() {
		return current < 0 ? 0 : switch (steps.get(current).action) {
			case FORWARD -> 1;
			case BACKWARD -> -1;
			case PAUSE, SIGNAL -> 0;
		};
	}

	/**
	 * Speed of the output compared with the drive for the next tick. Just before the goal it gets smaller, so that the turn
	 * ends where it should. While the drive is still gaining speed the goal is approached in several small steps.
	 *
	 * @param driveTurn degrees by which the drive has turned in the last tick
	 */
	public double ratio(double driveTurn) {
		double turn = Math.abs(driveTurn);
		double expected = Math.abs(turn - lastDriveTurn) <= STEADY * turn ? turn : 2 * turn;
		lastDriveTurn = turn;
		return direction() * (expected <= left ? 1.0 : Math.max(SMALLEST_RATIO, left / expected));
	}

	/**
	 * Counts one tick.
	 *
	 * @param turned degrees by which the output has turned since the last call
	 * @param signal whether a redstone signal has just begun
	 * @return whether another step begins or the program has ended
	 */
	public boolean tick(double turned, boolean signal) {
		if (current < 0) {
			return false;
		}

		Action action = steps.get(current).action;

		if (action.isTurn()) {
			left -= Math.abs(turned);

			if (left > TOLERANCE) {
				return false;
			}

			excess = action == Action.FORWARD ? -left : left;
		} else if (action == Action.PAUSE ? --left > 0 : !signal) {
			return false;
		}

		next();
		return true;
	}

	/** The program as plain numbers for save files and messages. */
	public static int[] write(List<Step> steps) {
		int[] numbers = new int[2 * steps.size()];

		for (int index = 0; index < steps.size(); index++) {
			numbers[2 * index] = steps.get(index).action.ordinal();
			numbers[2 * index + 1] = steps.get(index).amount;
		}

		return numbers;
	}

	/** Reads what {@link #write} has written. Nonsense becomes something harmless. */
	public static List<Step> read(int[] numbers) {
		List<Step> steps = new ArrayList<>();

		for (int at = 0; at + 1 < numbers.length && steps.size() < MAX_STEPS; at += 2) {
			steps.add(new Step(Action.byNumber(numbers[at]), numbers[at + 1]));
		}

		return steps;
	}
}

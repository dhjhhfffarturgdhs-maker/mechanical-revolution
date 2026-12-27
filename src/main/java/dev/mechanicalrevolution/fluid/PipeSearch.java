package dev.mechanicalrevolution.fluid;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Finds everything a pump can reach through pipes, together with the pressure that is left there. Works on any kind of
 * position, so it can be tested without a world.
 *
 * @param <P> position of a block
 */
public final class PipeSearch<P> {
	/** Pressure in bar that one block of pipe costs. */
	public static final double LOSS_PER_PIPE = 0.02;
	/** Pressure in bar of a water column one block high. */
	public static final double PRESSURE_PER_BLOCK = 0.1;

	/** A connection from one block to the next. */
	public record Step<P>(P target, int rise) {
	}

	/** Something that can take or give liquid. {@code from} is the pipe or pump in front of it. */
	public record End<P>(P pos, P from, double pressure) {
	}

	/** A pipe with the pressure in it and the pipe it is supplied from. */
	public record Pipe<P>(P pos, P previous, double pressure) {
	}

	private final Function<P, List<Step<P>>> neighbours;
	private final Predicate<P> isPipe;
	private final Predicate<P> isEnd;
	private final int limit;

	/**
	 * @param neighbours blocks to which a pipe or pump leads
	 * @param isPipe     whether liquid can flow through a block
	 * @param isEnd      whether a block can take or give liquid
	 * @param limit      largest number of pipes to look at
	 */
	public PipeSearch(Function<P, List<Step<P>>> neighbours, Predicate<P> isPipe, Predicate<P> isEnd, int limit) {
		this.neighbours = neighbours;
		this.isPipe = isPipe;
		this.isEnd = isEnd;
		this.limit = limit;
	}

	/** What a search has found. */
	public record Result<P>(List<End<P>> ends, List<Pipe<P>> pipes) {
	}

	/**
	 * Follows the pipes.
	 *
	 * @param pump     where the search starts; the search never leads back through it
	 * @param first    block at the opening of the pump
	 * @param pressure pressure in bar at the opening
	 * @param downhill 1 when liquid flows away from the pump, so that climbing costs pressure; -1 when it is sucked in, so
	 *                 that lower places are harder to reach
	 */
	public Result<P> run(P pump, Step<P> first, double pressure, int downhill) {
		List<End<P>> ends = new ArrayList<>();
		Map<P, Pipe<P>> pipes = new HashMap<>();
		List<Pipe<P>> order = new ArrayList<>();
		Deque<Pipe<P>> open = new ArrayDeque<>();
		visit(pump, first, pressure, downhill, pump, ends, pipes, order, open);

		while (!open.isEmpty() && order.size() < limit) {
			Pipe<P> pipe = open.removeFirst();

			for (Step<P> step : neighbours.apply(pipe.pos())) {
				if (!step.target().equals(pipe.previous())) {
					visit(pipe.pos(), step, pipe.pressure(), downhill, pump, ends, pipes, order, open);
				}
			}
		}

		return new Result<>(ends, order);
	}

	private void visit(P from, Step<P> step, double pressure, int downhill, P pump, List<End<P>> ends, Map<P, Pipe<P>> pipes,
			List<Pipe<P>> order, Deque<Pipe<P>> open) {
		P target = step.target();
		double left = pressure - LOSS_PER_PIPE - downhill * step.rise() * PRESSURE_PER_BLOCK;

		if (target.equals(pump) || left <= 0 || pipes.containsKey(target)) {
			return;
		}

		if (isPipe.test(target)) {
			Pipe<P> pipe = new Pipe<>(target, from, left);
			pipes.put(target, pipe);
			order.add(pipe);
			open.addLast(pipe);
		} else if (isEnd.test(target)) {
			ends.add(new End<>(target, from, left));
		}
	}
}

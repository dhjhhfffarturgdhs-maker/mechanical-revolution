package dev.mechanicalrevolution.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.mechanicalrevolution.power.GovernedSource;

/** Compares the incremental graph with a slow, obviously correct search after thousands of random edits. */
class MechanicalGraphRandomTest {
	private static final int SIZE = 9;
	private static final double DT = RotationUnits.TICK_SECONDS;

	private record Part(int kind, List<MechanicalPort> ports) {
	}

	private record Group(int members, boolean jammed, Map<Long, Double> factors) {
	}

	@ParameterizedTest
	@ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
	void incrementalUpdatesMatchAFullSearch(long seed) {
		Random random = new Random(seed);
		MechanicalGraph graph = new MechanicalGraph();
		Map<Long, Part> world = new HashMap<>();

		for (int edit = 0; edit < 600; edit++) {
			int changes = 1 + random.nextInt(4);

			for (int change = 0; change < changes; change++) {
				long id = random.nextInt(SIZE * SIZE);

				if (random.nextInt(3) == 0) {
					world.remove(id);
					graph.remove(id);
				} else {
					Part part = randomPart(id, random);
					world.put(id, part);
					GovernedSource source = null;

					if (part.kind() == 0) {
						source = new GovernedSource();
						source.set(30 + random.nextInt(60), 20 + random.nextInt(200), random.nextBoolean() ? 1 : -1);
					}

					graph.put(id, new MechanicalSpec(0.1 + random.nextDouble(), 0.05, 0.01, 512, 1.0e9), part.ports(),
							source, null);
				}
			}

			graph.tick(DT);
			compare(world, graph);
		}
	}

	/** Shafts and gears of two sizes on a flat grid, with ports pointing at the four neighbours. */
	private static Part randomPart(long id, Random random) {
		int x = (int) (id % SIZE);
		int z = (int) (id / SIZE);
		int kind = random.nextInt(5);
		double radius = random.nextInt(4) == 0 ? 1.0 : 0.5;
		List<MechanicalPort> ports = new ArrayList<>();
		int[][] offsets = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

		for (int side = 0; side < 4; side++) {
			int nx = x + offsets[side][0];
			int nz = z + offsets[side][1];

			if (nx < 0 || nz < 0 || nx >= SIZE || nz >= SIZE || random.nextInt(4) == 0) {
				continue;
			}

			long target = nx + (long) nz * SIZE;
			ports.add(side < 2 ? MechanicalPort.shaft(target) : MechanicalPort.mesh(target, radius));
		}

		return new Part(kind, ports);
	}

	private static void compare(Map<Long, Part> world, MechanicalGraph graph) {
		assertEquals(world.size(), graph.nodeCount());
		int counted = 0;

		for (MechanicalNetwork network : graph.networks()) {
			counted += network.size();
			Group expected = search(world, network.nodes().getFirst().id());
			assertEquals(expected.members(), network.size());
			assertEquals(expected.jammed(), network.status() == NetworkStatus.JAMMED);

			for (MechanicalNode node : network.nodes()) {
				assertSame(network, node.network());
				assertTrue(Double.isFinite(node.omega()));

				if (!expected.jammed()) {
					assertEquals(expected.factors().get(node.id()), node.factor(), 1.0e-9);
				}
			}
		}

		assertEquals(world.size(), counted, "every part belongs to exactly one network");
	}

	private static Group search(Map<Long, Part> world, long start) {
		Map<Long, Double> factors = new HashMap<>();
		Deque<Long> open = new ArrayDeque<>();
		boolean jammed = false;
		factors.put(start, 1.0);
		open.add(start);

		while (!open.isEmpty()) {
			long id = open.removeFirst();

			for (MechanicalPort port : world.get(id).ports()) {
				Part other = world.get(port.target());

				if (other == null) {
					continue;
				}

				for (MechanicalPort reply : other.ports()) {
					if (reply.target() == id && reply.coupling() == port.coupling()) {
						double factor = factors.get(id) * port.coupling().sign() * port.gain() / reply.gain();
						Double known = factors.putIfAbsent(port.target(), factor);

						if (known == null) {
							open.addLast(port.target());
						} else if (Math.abs(known - factor) > 1.0e-6 * Math.max(Math.abs(known), Math.abs(factor))) {
							jammed = true;
						}
					}
				}
			}
		}

		return new Group(factors.size(), jammed, factors);
	}

	@Test
	void largeFactoriesTickQuickly() {
		MechanicalGraph graph = new MechanicalGraph();
		MechanicalSpec shaft = new MechanicalSpec(0.05, 0.001, 0, 512, 1.0e9);
		int lines = 200;
		int length = 100;

		for (int line = 0; line < lines; line++) {
			for (int i = 0; i < length; i++) {
				long id = (long) line * length + i;
				List<MechanicalPort> ports = new ArrayList<>();

				if (i > 0) {
					ports.add(MechanicalPort.shaft(id - 1));
				}

				if (i < length - 1) {
					ports.add(MechanicalPort.shaft(id + 1));
				}

				GovernedSource source = null;

				if (i == 0) {
					source = new GovernedSource();
					source.set(64, 5000, 1);
				}

				graph.put(id, shaft, ports, source, i % 10 == 5 ? speed -> 20 + speed : null);
			}
		}

		for (int tick = 0; tick < 400; tick++) {
			graph.tick(DT);
		}

		long start = System.nanoTime();
		int ticks = 1000;

		for (int tick = 0; tick < ticks; tick++) {
			graph.tick(DT);
		}

		double milliseconds = (System.nanoTime() - start) / 1.0e6 / ticks;
		System.out.printf("20,000 parts in 200 networks: %.3f ms per tick%n", milliseconds);

		start = System.nanoTime();
		int edits = 500;

		for (int edit = 0; edit < edits; edit++) {
			long id = (edit % lines) * (long) length + 50;
			List<MechanicalPort> ports = graph.node(id).ports();
			graph.setPorts(id, List.of());
			graph.tick(DT);
			graph.setPorts(id, ports);
			graph.tick(DT);
		}

		double perEdit = (System.nanoTime() - start) / 1.0e6 / (2 * edits);
		System.out.printf("The same with one block change every tick: %.3f ms per tick%n", perEdit);
		assertTrue(milliseconds < 25, "half a tick at most even on a slow machine, got " + milliseconds);
	}
}

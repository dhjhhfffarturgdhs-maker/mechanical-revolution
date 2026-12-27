package dev.mechanicalrevolution.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.mechanicalrevolution.mechanics.TurnProgram.Action;
import dev.mechanicalrevolution.mechanics.TurnProgram.Step;
import dev.mechanicalrevolution.power.GovernedSource;

class TurnProgramTest {
	private static final double DT = RotationUnits.TICK_SECONDS;
	private static final int MOTOR = 1;
	private static final int SHAFT = 2;
	private static final int SEQUENCER = 3;
	private static final int OUTPUT = 4;
	private static final int BEARING = 5;

	/** A motor, a programmed gearbox and a heavy bearing in one row, driven in the same order as in the game. */
	private static final class Rig {
		private final MechanicalGraph graph = new MechanicalGraph(new NetworkSettings(1, 40, 60, false, false, 60));
		private final TurnProgram program = new TurnProgram();
		private double ratio;
		private double angle;
		private double furthest;

		private Rig(double rpm, double motorTorque, double bearingInertia, double load) {
			GovernedSource source = new GovernedSource();
			source.set(Math.abs(rpm), motorTorque, (int) Math.signum(rpm));
			graph.put(MOTOR, spec(1.0), List.of(MechanicalPort.shaft(SHAFT)), source, null);
			graph.put(SHAFT, spec(0.4), List.of(MechanicalPort.shaft(MOTOR), MechanicalPort.shaft(SEQUENCER)), null, null);
			graph.put(OUTPUT, spec(0.4), List.of(MechanicalPort.shaft(SEQUENCER), MechanicalPort.shaft(BEARING)), null, null);
			graph.put(BEARING, spec(bearingInertia), List.of(MechanicalPort.shaft(OUTPUT)), null, speed -> load);
			put();
		}

		private static MechanicalSpec spec(double inertia) {
			return new MechanicalSpec(inertia, 0.3, 0, 2048, 12_000);
		}

		private void put() {
			List<MechanicalPort> ports = new ArrayList<>(List.of(MechanicalPort.shaft(OUTPUT)));

			if (ratio != 0) {
				ports.add(MechanicalPort.shaft(SHAFT, 1 / ratio));
			}

			graph.put(SEQUENCER, spec(1.0), ports, null, ratio == 0 ? speed -> 2500 : null);
		}

		/** One game tick: first the blocks, then the network. */
		private void tick(boolean signal) {
			double drive = Math.toDegrees(graph.node(SHAFT).omega()) * DT;
			angle += Math.toDegrees(graph.node(BEARING).omega()) * DT;
			furthest = Math.max(furthest, Math.abs(angle));
			program.tick(Math.toDegrees(graph.node(SEQUENCER).omega()) * DT, signal);
			double wanted = program.ratio(drive);

			if (wanted != ratio) {
				ratio = wanted;
				put();
				graph.brake(SEQUENCER, SHAFT, ratio * graph.node(SHAFT).omega());
			}

			graph.tick(DT);
		}

		private int run() {
			int ticks = 0;
			program.start();

			while (program.isRunning()) {
				tick(false);
				assertTrue(++ticks < 100_000, "the program never ends");
			}

			for (int rest = 0; rest < 20; rest++) {
				tick(false);
			}

			return ticks;
		}
	}

	@ParameterizedTest
	@CsvSource({"16, 360, 8", "64, 360, 8", "64, 15, 8", "256, 90, 8", "256, 15, 8", "2048, 45, 8", "-128, 720, 8", "64, 360, 0.5", "512, 180, 120", "128, 7200, 40"})
	void turnsEndWhereTheyShould(double rpm, int degrees, double inertia) {
		Rig rig = new Rig(rpm, 100_000, inertia, 20);

		for (int tick = 0; tick < 100; tick++) {
			rig.tick(false);
		}

		rig.program.setSteps(List.of(new Step(Action.FORWARD, degrees)));
		rig.run();
		assertEquals(Math.signum(rpm) * degrees, rig.angle, 1.0);
		assertEquals(0, rig.graph.node(BEARING).omega(), 1.0e-9);
	}

	@Test
	void smallErrorsDoNotAddUp() {
		Rig rig = new Rig(200, 100_000, 8, 20);

		for (int tick = 0; tick < 100; tick++) {
			rig.tick(false);
		}

		rig.program.setSteps(List.of(new Step(Action.FORWARD, 105), new Step(Action.PAUSE, 5), new Step(Action.FORWARD, 255), new Step(Action.PAUSE, 5)));

		for (int round = 0; round < 60; round++) {
			rig.run();
		}

		assertEquals(60 * 360, rig.angle, 1.0);
	}

	@Test
	void goesThereAndBack() {
		Rig rig = new Rig(64, 100_000, 8, 20);

		for (int tick = 0; tick < 100; tick++) {
			rig.tick(false);
		}

		rig.program.setSteps(List.of(new Step(Action.FORWARD, 360), new Step(Action.PAUSE, 10), new Step(Action.BACKWARD, 360)));
		int ticks = rig.run();
		assertEquals(0, rig.angle, 1.0);
		assertEquals(360, rig.furthest, 1.0);
		// 64 RPM take 0.94 seconds for one turn.
		assertEquals(2 * 60.0 / 64 * 20 + 20, ticks, 6);
	}

	@Test
	void aWeakMotorNeedsMoreTimeButArrivesToo() {
		Rig rig = new Rig(64, 60, 60, 25);

		for (int tick = 0; tick < 200; tick++) {
			rig.tick(false);
		}

		rig.program.setSteps(List.of(new Step(Action.FORWARD, 360)));
		int ticks = rig.run();
		assertEquals(360, rig.angle, 1.0);
		assertTrue(ticks > 30, "took " + ticks);
	}

	@Test
	void waitsForSignals() {
		Rig rig = new Rig(64, 100_000, 8, 20);
		rig.program.setSteps(List.of(new Step(Action.SIGNAL, 5), new Step(Action.FORWARD, 90)));
		rig.program.start();

		for (int tick = 0; tick < 200; tick++) {
			rig.tick(false);
		}

		assertEquals(0, rig.angle);
		assertEquals(0, rig.program.current());
		rig.tick(true);
		assertEquals(1, rig.program.current());
	}

	@Test
	void withoutADriveNothingHappens() {
		Rig rig = new Rig(0, 0, 8, 20);
		rig.program.start();

		for (int tick = 0; tick < 200; tick++) {
			rig.tick(false);
		}

		assertTrue(rig.program.isRunning());
		assertEquals(360, rig.program.left());
	}

	@Test
	void amountsAreAlwaysAllowed() {
		assertEquals(15, new Step(Action.FORWARD, -5).amount());
		assertEquals(90, new Step(Action.BACKWARD, 95).amount());
		assertEquals(7200, new Step(Action.FORWARD, 1_000_000).amount());
		assertEquals(5, new Step(Action.PAUSE, 0).amount());
		assertEquals(0, new Step(Action.SIGNAL, 77).amount());
	}

	@Test
	void survivesSavingAndNonsense() {
		List<Step> steps = List.of(new Step(Action.BACKWARD, 45), new Step(Action.SIGNAL, 0), new Step(Action.PAUSE, 30));
		assertEquals(steps, TurnProgram.read(TurnProgram.write(steps)));
		assertEquals(TurnProgram.MAX_STEPS, TurnProgram.read(new int[99]).size());
		assertEquals(List.of(new Step(Action.FORWARD, 15)), TurnProgram.read(new int[] {-3, -3, 8}));
		TurnProgram program = new TurnProgram();
		program.restore(steps, 17, 5, 0);
		assertFalse(program.isRunning());
		program.setSteps(List.of());
		program.start();
		assertFalse(program.isRunning());
	}

	@Test
	void brakesNeverSpeedAnythingUp() {
		Rig rig = new Rig(64, 100_000, 8, 20);

		for (int tick = 0; tick < 100; tick++) {
			rig.tick(false);
		}

		rig.program.setSteps(List.of(new Step(Action.FORWARD, 3600)));
		rig.program.start();
		rig.tick(false);
		// Right after coupling the heavy bearing has slowed the motor down instead of starting at full speed for free.
		double before = Math.abs(rig.graph.node(BEARING).omega());
		rig.graph.brake(SEQUENCER, SHAFT, 1000);
		assertEquals(before, Math.abs(rig.graph.node(BEARING).omega()));
	}
}

package dev.mechanicalrevolution.rail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.physics.TrainMotion;
import dev.mechanicalrevolution.power.CombustionEngine;
import dev.mechanicalrevolution.rail.Rail.Cell;
import dev.mechanicalrevolution.rail.Rail.End;

/** Lets whole trains run over small tracks. */
class TrainTest {
	private static final double DT = 0.05;
	private static final CombustionEngine.Design ENGINE = new CombustionEngine.Design(320, 700, 2400, 3000, 60_000, 700);
	private static final double TANK = 4.0e7;

	private static TrainMotion train(double mass, int engines) {
		TrainMotion motion = new TrainMotion(mass, java.util.Collections.nCopies(engines, ENGINE), TANK);
		motion.setFuel(1);
		motion.startEngines();

		for (int tick = 0; tick < 100; tick++) {
			motion.step(DT, 0, 1, 0, 20, 1);
		}

		return motion;
	}

	@Test
	void pullsAwayAndObeysTheLimit() {
		TrainMotion motion = train(4000, 1);
		assertTrue(motion.isRunning());
		double way = 0;

		for (double time = 0; time < 40; time += DT) {
			way += motion.step(DT, 1, 0, 0, 15, 1);
			assertTrue(motion.speed() < 15.05);
		}

		assertEquals(15, motion.speed(), 0.5);
		assertTrue(way > 200, "it only got " + way);
		assertTrue(motion.fuel() < 1 && motion.fuel() > 0.5, "fuel " + motion.fuel());

		// A lower limit ahead slows it down without a driver.
		for (double time = 0; time < 3; time += DT) {
			motion.step(DT, 1, 0, 0, 5, 1);
		}

		assertEquals(5, motion.speed(), 0.5);
	}

	@Test
	void backwardIsAsFastAsForward() {
		TrainMotion motion = train(4000, 1);

		for (double time = 0; time < 40; time += DT) {
			motion.step(DT, -1, 0, 0, 12, 1);
		}

		assertEquals(-12, motion.speed(), 0.5);
	}

	@Test
	void brakesHoldOnSlopes() {
		TrainMotion motion = train(4000, 0);

		for (double time = 0; time < 10; time += DT) {
			motion.step(DT, 0, 1, -Math.sqrt(0.5), 20, 1);
		}

		assertEquals(0, motion.speed(), 1.0e-9);

		for (double time = 0; time < 2; time += DT) {
			motion.step(DT, 0, 0, -0.25, 20, 1);
		}

		assertTrue(motion.speed() < -3, "without brakes it rolls down");
	}

	@Test
	void theCheckTellsTheTruthAboutSlopes() {
		double steep = Math.sqrt(0.5);
		double strong = 0.9 * TrainMotion.pull(List.of(ENGINE), 0) / 9.81 / steep;
		assertTrue(TrainMotion.climb(strong, List.of(ENGINE)) > steep);
		TrainMotion light = train(strong, 1);
		TrainMotion heavy = train(1.5 * strong, 1);

		for (double time = 0; time < 20; time += DT) {
			light.step(DT, 1, 0, -steep, 20, 1);
			heavy.step(DT, 1, 0, -steep, 20, 1);
		}

		assertTrue(light.speed() > 0.5, "light " + light.speed());
		assertEquals(0, heavy.speed(), 1.0e-9, "a train that is too heavy stands still");
	}

	@Test
	void shuttlesBetweenStations() {
		TestTrack track = new TestTrack().lay(0, 0, 0, "-".repeat(80));
		List<Cell> stations = List.of(new Cell(20, 0, 0), new Cell(60, 0, 0));
		RailRoute route = new RailRoute(track.rail(new Cell(10, 0, 0)), End.EAST);
		TrainMotion motion = train(3000, 1);
		Autopilot pilot = new Autopilot();
		double length = 6;
		double front = 0;
		List<Integer> stops = new ArrayList<>();
		boolean waiting = false;

		for (double time = 0; time < 240; time += DT) {
			boolean forward = pilot.direction() > 0;
			double leading = forward ? front : front - length;
			double station = Double.POSITIVE_INFINITY;
			double end = 0;

			for (RailRoute.Ahead ahead : route.ahead(track, forward, leading, 60)) {
				if (stations.contains(ahead.piece().rail().cell()) && ahead.middle() > -0.3) {
					station = Math.min(station, Math.max(0, ahead.middle()));
				}

				end = ahead.distance() + ahead.piece().length();
			}

			Autopilot.Order order = pilot.decide(new Autopilot.View(station, 100, false, end > 60 ? Double.POSITIVE_INFINITY : end - 0.5), motion.speed());
			front += motion.step(DT, order.wish(), order.wish() == 0 ? 1 : 0, 0, Math.min(18, order.limit()), 1);
			assertTrue(route.cover(track, front - length, front), "ran off the rails at " + front);
			route.trim(front - length, front);

			if (pilot.isWaiting() && !waiting) {
				double wheels = pilot.direction() > 0 ? front : front - length;
				stops.add((int) Math.floor(route.at(wheels).x()));
			}

			waiting = pilot.isWaiting();
		}

		assertTrue(stops.size() >= 8, "stops " + stops);
		assertEquals(List.of(20, 60, 79, 60, 20, 0, 20, 60), stops.subList(0, 8));
	}
}

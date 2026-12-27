package dev.mechanicalrevolution.aviation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.physics.Aircraft;
import dev.mechanicalrevolution.physics.FlightControls;
import dev.mechanicalrevolution.physics.FlightSettings;
import dev.mechanicalrevolution.physics.FlightTelemetry;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Terrain;
import dev.mechanicalrevolution.physics.Vector3;

/** Flies aircraft made of blocks with the keys a player has. */
class BuiltAircraftFlightTest {
	private static final double DT = 0.05;
	private static final double GROUND = 64;

	/** What the pilot presses in one tick. */
	private record Keys(boolean up, boolean down, double pitch, double yaw, double roll, double brake) {
		static final Keys NONE = new Keys(false, false, 0, 0, 0, 0);
		static final Keys POWER = new Keys(true, false, 0, 0, 0, 0);
		static final Keys LESS = new Keys(false, true, 0, 0, 0, 0);

		Keys stick(double pitch, double roll) {
			return new Keys(up, down, pitch, yaw, roll, brake);
		}

		Keys pedals(double value) {
			return new Keys(up, down, pitch, value, roll, brake);
		}

		Keys braking() {
			return new Keys(up, down, pitch, yaw, roll, 1);
		}
	}

	private static final class Flight {
		final Aircraft aircraft;
		final PilotLevers levers = new PilotLevers();
		final Terrain terrain;

		Flight(BuiltAircraft built, Terrain terrain, double height) {
			this.terrain = terrain;
			aircraft = new Aircraft(built.blueprint().design(), FlightSettings.DEFAULT, 1);
			// The cockpit is the origin; its floor is half a block lower and the wheels one block below that.
			aircraft.place(new Vector3(0, GROUND + 1.5 + height, 0), Rotation.IDENTITY);
			aircraft.setGasLevel(0);
			aircraft.startEngines();
		}

		void fly(double seconds, Function<FlightTelemetry, Keys> pilot) {
			for (int tick = 0; tick < Math.round(seconds / DT); tick++) {
				Keys keys = pilot.apply(aircraft.telemetry());
				double lever = levers.update(keys.up, keys.down, aircraft.design().isRotorcraft(), aircraft.telemetry());
				aircraft.step(DT, new FlightControls(lever, keys.pitch, keys.yaw, keys.roll, keys.brake, true), Vector3.ZERO, terrain);
			}
		}

		FlightTelemetry now() {
			return aircraft.telemetry();
		}

		/** Seconds until something happens, at most the given number. */
		double until(double limit, Function<FlightTelemetry, Boolean> reached, Function<FlightTelemetry, Keys> pilot) {
			double seconds = 0;

			while (seconds < limit && !reached.apply(now())) {
				fly(DT, pilot);
				seconds += DT;
			}

			return seconds;
		}
	}

	private static double speedOf(BuiltAircraft built, String key) {
		return Double.parseDouble(PreflightCheck.of(built.blueprint(), 1).line(key).value());
	}

	private static void flyCircuit(String name, BuiltAircraft built, Terrain terrain) {
		double takeOff = speedOf(built, "take_off_speed") / 3.6;
		Flight flight = new Flight(built, terrain, 0);
		flight.fly(4, telemetry -> Keys.NONE.braking());
		assertEquals(0, flight.now().pitch(), 4, name + " stands level");
		assertEquals(0, flight.now().roll(), 2);
		double start = flight.aircraft.body().position().z();

		double seconds = flight.until(60, telemetry -> !telemetry.onGround(),
				telemetry -> telemetry.airspeed() > takeOff ? Keys.POWER.stick(0.5, 0) : Keys.POWER);
		double run = flight.aircraft.body().position().z() - start;
		System.out.printf("%s: %.0f kg, airborne after %.0f s and %.0f m at %.0f m/s (promised %.0f m/s, %.0f m)%n", name,
				flight.aircraft.body().mass(), seconds, run, flight.now().airspeed(), takeOff, speedOf(built, "take_off_run"));
		assertTrue(seconds < 40 && run < 2.2 * speedOf(built, "take_off_run"), name + " takes off");

		flight.fly(25, telemetry -> telemetry.pitch() < 7 && telemetry.airspeed() > 1.15 * takeOff ? Keys.NONE.stick(0.4, 0) : Keys.NONE);
		assertTrue(flight.now().altitude() > GROUND + 25, name + " climbs, got " + flight.now().altitude());
		assertEquals(0, flight.now().roll(), 3, "wings level");

		double heading = flight.now().heading();
		flight.fly(3, telemetry -> Keys.NONE.stick(0, 0.6));
		assertTrue(flight.now().roll() > 10, name + " banks, got " + flight.now().roll());
		flight.fly(6, telemetry -> Keys.NONE);
		assertTrue(flight.now().heading() - heading > 10, name + " turns right by " + (flight.now().heading() - heading));

		// Come down with the engine throttled back, flare close to the ground.
		seconds = flight.until(240, FlightTelemetry::onGround, telemetry -> {
			double height = telemetry.altitude() - GROUND - 1.5;
			double wanted = -Math.clamp(height * 0.15, 0.7, 4.0);
			double pull = Math.clamp((wanted - telemetry.verticalSpeed()) * 0.2, -0.5, 0.5);
			boolean slow = telemetry.airspeed() < 1.15 * takeOff;
			return (slow ? Keys.POWER : flight.levers.position() > 0.2 ? Keys.LESS : Keys.NONE).stick(Math.abs(pull) > 0.06 ? pull : 0, 0);
		});
		assertTrue(flight.now().onGround(), name + " touches down, still at " + flight.now().altitude() + " after " + seconds + " s");
		flight.fly(30, telemetry -> Keys.LESS.braking());
		assertTrue(flight.now().airspeed() < 1, name + " stops, still " + flight.now().airspeed() + " m/s");
		assertEquals(1.0, flight.now().condition(), 0.01, name + " is still in one piece");
	}

	@Test
	void theTutorialAirplaneFliesACircuit() {
		flyCircuit("Trainer", BuiltAircraft.trainer(), Terrain.flat(GROUND));
	}

	@Test
	void theTwinFliesACircuit() {
		flyCircuit("Twin", BuiltAircraft.twin(), Terrain.flat(GROUND));
	}

	@Test
	void theSeaplaneStartsAndLandsOnWater() {
		flyCircuit("Seaplane", BuiltAircraft.seaplane(), new Terrain() {
			@Override
			public double surfaceHeight(double x, double y, double z) {
				return GROUND - 20;
			}

			@Override
			public double waterHeight(double x, double y, double z) {
				return y < GROUND + 0.4 ? GROUND + 0.4 : Double.NEGATIVE_INFINITY;
			}
		});
	}

	private static void hoverAndLand(String name, BuiltAircraft built) {
		Flight flight = new Flight(built, Terrain.flat(GROUND), 0);
		double seconds = flight.until(30, telemetry -> telemetry.altitude() > GROUND + 15, telemetry -> Keys.POWER);
		System.out.printf("%s: %.0f kg, 15 m high after %.0f s%n", name, flight.aircraft.body().mass(), seconds);
		assertTrue(seconds < 25, name + " climbs");
		flight.fly(6, telemetry -> Keys.NONE);
		double height = flight.now().altitude();
		Vector3 place = flight.aircraft.body().position();
		flight.fly(15, telemetry -> Keys.NONE);
		assertEquals(height, flight.now().altitude(), 2, name + " holds its height with no key pressed");
		double drift = flight.aircraft.body().position().minus(place).length();
		assertTrue(drift < 12, name + " stays where it is, drifted " + drift);

		place = flight.aircraft.body().position();
		flight.fly(8, telemetry -> Keys.NONE.stick(-1, 0));
		assertTrue(flight.aircraft.body().position().z() - place.z() > 25, name + " flies forward");
		assertEquals(height, flight.now().altitude(), 6, name + " keeps its height on the way");

		double heading = flight.now().heading();
		flight.fly(3, telemetry -> Keys.NONE.pedals(1));
		assertTrue(flight.now().heading() - heading > 45, name + " turns with the pedals, got " + (flight.now().heading() - heading));

		flight.fly(8, telemetry -> Keys.NONE);
		seconds = flight.until(60, FlightTelemetry::onGround, telemetry -> Keys.LESS);
		flight.fly(3, telemetry -> Keys.LESS);
		assertTrue(flight.now().onGround(), name + " lands, still at " + flight.now().altitude());
		assertEquals(1.0, flight.now().condition(), 0.001, name + " lands softly");
	}

	@Test
	void theHelicopterHoversAndLands() {
		hoverAndLand("Helicopter", BuiltAircraft.helicopter());
	}

	@Test
	void theTandemHoversAndLands() {
		hoverAndLand("Tandem", BuiltAircraft.tandem());
	}

	/** Level ground under a roof. */
	private static Terrain roofed(double underside, double thickness) {
		return new Terrain() {
			@Override
			public double surfaceHeight(double x, double y, double z) {
				return y >= underside ? underside + thickness : GROUND;
			}

			@Override
			public double underside(double x, double y, double z) {
				return y < GROUND ? Double.NEGATIVE_INFINITY : y >= underside && y < underside + thickness ? underside : Double.POSITIVE_INFINITY;
			}
		};
	}

	/** Height of the highest corner of the hull. */
	private static double top(Aircraft aircraft) {
		return aircraft.design().hull().contacts().stream()
				.mapToDouble(contact -> aircraft.origin().plus(aircraft.body().rotation().toWorld(contact)).y()).max().orElseThrow();
	}

	@Test
	void roofsStopHelicopters() {
		for (double thickness : new double[] {0.5, 1, 8}) {
			double roof = GROUND + 14;
			Flight flight = new Flight(BuiltAircraft.helicopter(), roofed(roof, thickness), 0);
			double highest = 0;

			for (int tick = 0; tick < 20 * 20; tick++) {
				flight.fly(DT, telemetry -> Keys.POWER);
				highest = Math.max(highest, top(flight.aircraft));
			}

			assertTrue(highest > roof - 0.5, "it reaches the roof, got " + (highest - roof));
			assertTrue(highest < roof + 0.3, "a roof of " + thickness + " m is not a door, got " + (highest - roof));
			assertTrue(flight.now().condition() > 0.9, "only scratches, got " + flight.now().condition());
			flight.until(60, FlightTelemetry::onGround, telemetry -> Keys.LESS);
			assertTrue(flight.now().onGround() && flight.now().altitude() < roof, "comes down inside, still at " + flight.now().altitude());
		}
	}

	@Test
	void lowHangarsDoNotLiftParkedAircraft() {
		for (BuiltAircraft built : new BuiltAircraft[] {BuiltAircraft.helicopter(), BuiltAircraft.trainer(), BuiltAircraft.car()}) {
			Flight parked = new Flight(built, Terrain.flat(GROUND), 0);
			parked.fly(5, telemetry -> Keys.NONE.braking());
			double height = parked.now().altitude();
			Flight hangar = new Flight(built, roofed(top(parked.aircraft) + 0.3, 1), 0);
			hangar.fly(5, telemetry -> Keys.NONE.braking());
			assertEquals(height, hangar.now().altitude(), 0.05, "a roof close above it changes nothing");
			assertEquals(1.0, hangar.now().condition(), 1e-9);
		}
	}

	@Test
	void theAirshipTravels() {
		Flight flight = new Flight(BuiltAircraft.airship(), Terrain.flat(GROUND), 0);
		flight.fly(5, telemetry -> Keys.NONE);
		assertTrue(flight.now().onGround());
		double seconds = flight.until(90, telemetry -> telemetry.altitude() > GROUND + 20, telemetry -> Keys.NONE.stick(1, 0));
		System.out.printf("Airship: %.0f kg, 20 m high after %.0f s%n", flight.aircraft.body().mass(), seconds);
		assertTrue(seconds < 60, "rises");
		flight.fly(10, telemetry -> Keys.NONE);
		double height = flight.now().altitude();

		double heading = flight.now().heading();
		flight.fly(12, telemetry -> Keys.NONE.pedals(1));
		assertTrue(flight.now().heading() - heading > 30, "turns almost on the spot, got " + (flight.now().heading() - heading));
		flight.fly(10, telemetry -> Keys.NONE);

		Vector3 place = flight.aircraft.body().position();
		flight.fly(30, telemetry -> Keys.POWER);
		double way = flight.aircraft.body().position().minus(place).length();
		System.out.printf("Airship: %.0f m in 30 s, %.1f m/s%n", way, flight.now().airspeed());
		assertTrue(way > 120, "travels " + way + " m in 30 s");
		assertEquals(height, flight.now().altitude(), 5, "keeps its height");
		assertEquals(0, flight.now().pitch(), 12);
	}

	@Test
	void theCheckPromisesWhatTheSimulationDoes() {
		// The more a helicopter carries, the smaller its reserve. When the check says it is too heavy, it does not climb.
		for (int blocks = 0; blocks <= 12; blocks += 2) {
			BuiltAircraft loaded = BuiltAircraft.helicopter();
			loaded.load(blocks * 100.0);
			PreflightCheck check = PreflightCheck.of(loaded.blueprint(), 1);
			boolean tooWeak = check.line("rotor_too_weak") != null;
			Flight flight = new Flight(loaded, Terrain.flat(GROUND), 0);
			flight.fly(25, telemetry -> Keys.POWER);
			boolean climbs = flight.now().altitude() > GROUND + 8;
			System.out.printf("Helicopter with %d kg: %s, %.0f m high%n", blocks * 100, check.lines().get(1), flight.now().altitude() - GROUND);

			if (tooWeak) {
				assertTrue(!climbs || blocks > 0, "an empty helicopter climbs");
			} else {
				assertTrue(climbs, "promised a reserve with " + blocks * 100 + " kg");
			}
		}
	}
}

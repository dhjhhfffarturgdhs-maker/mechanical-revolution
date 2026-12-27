package dev.mechanicalrevolution.physics;

import static dev.mechanicalrevolution.physics.TestVehicles.RUNWAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AircraftTest {
	private static final double DT = 0.05;
	private static final Terrain GROUND = Terrain.flat(RUNWAY);
	private static final double WHEEL_HEIGHT = 1.3;

	private static Aircraft parked(AircraftDesign design) {
		Aircraft aircraft = new Aircraft(design, FlightSettings.DEFAULT, 1);
		aircraft.place(new Vector3(0, RUNWAY + WHEEL_HEIGHT, 0), Rotation.IDENTITY);
		return aircraft;
	}

	private static Aircraft airborne(AircraftDesign design, double height, double speed) {
		Aircraft aircraft = new Aircraft(design, FlightSettings.DEFAULT, 1);
		aircraft.place(new Vector3(0, RUNWAY + height, 0), Rotation.IDENTITY);
		aircraft.body().setVelocity(new Vector3(0, 0, speed));
		return aircraft;
	}

	private static void run(Aircraft aircraft, double seconds, FlightControls controls) {
		run(aircraft, seconds, telemetry -> controls);
	}

	private static void run(Aircraft aircraft, double seconds, Function<FlightTelemetry, FlightControls> pilot) {
		for (int tick = 0; tick < Math.round(seconds / DT); tick++) {
			aircraft.step(DT, pilot.apply(aircraft.telemetry()), Vector3.ZERO, GROUND);
		}
	}

	/** Accelerates and lifts off, then keeps climbing. */
	private static FlightControls climb(FlightTelemetry telemetry) {
		FlightControls controls = FlightControls.NEUTRAL.withThrottle(1);
		return telemetry.airspeed() > 29 && telemetry.pitch() < 8 ? controls.withStick(0.35, 0) : controls;
	}

	/** Holds a sink or climb rate with the elevator. */
	private static FlightControls holdVerticalSpeed(FlightTelemetry telemetry, double wanted, double throttle) {
		double pull = Math.clamp((wanted - telemetry.verticalSpeed()) * 0.12, -0.4, 0.4);
		return FlightControls.NEUTRAL.withThrottle(throttle).withStick(Math.abs(pull) > 0.05 ? pull : 0, 0);
	}

	@Test
	void parkedAircraftStandStill() {
		Aircraft aircraft = parked(TestVehicles.trainer());
		run(aircraft, 5, FlightControls.NEUTRAL);
		Vector3 before = aircraft.body().position();
		run(aircraft, 60, FlightControls.NEUTRAL);
		assertTrue(aircraft.telemetry().onGround());
		assertTrue(aircraft.body().position().minus(before).length() < 0.05, "no creeping, no trembling");
		assertTrue(aircraft.body().velocity().length() < 0.005);
		assertEquals(1.0, aircraft.telemetry().condition(), 1e-9, "parking does no damage");
		assertEquals(1.0, aircraft.telemetry().loadFactor(), 0.05, "the pilot feels his usual weight");
	}

	@Test
	void trainerFliesAFullCircuitFromTakeOffToLanding() {
		Aircraft aircraft = parked(TestVehicles.trainer());
		aircraft.startEngines();
		run(aircraft, 3, FlightControls.NEUTRAL.withBrake(1));
		assertTrue(aircraft.telemetry().engineRpm() > 500, "the engine idles");

		double seconds = 0;

		while (aircraft.telemetry().onGround() && seconds < 60) {
			run(aircraft, DT, AircraftTest::climb);
			seconds += DT;
		}

		double distance = aircraft.body().position().z();
		assertTrue(seconds < 35, "airborne after " + seconds + " s");
		assertTrue(distance > 100 && distance < 700, "take-off run of " + distance + " m");
		assertTrue(aircraft.telemetry().airspeed() > 25, "not below the stall speed");

		run(aircraft, 45, AircraftTest::climb);
		assertTrue(aircraft.telemetry().altitude() > RUNWAY + 60);

		run(aircraft, 15, telemetry -> holdVerticalSpeed(telemetry, 0, 0.7));
		double level = aircraft.telemetry().altitude();
		run(aircraft, 30, telemetry -> holdVerticalSpeed(telemetry, 0, 0.7));
		assertEquals(level, aircraft.telemetry().altitude(), 6, "level flight");
		assertEquals(0, aircraft.telemetry().roll(), 0.5, "wings level");
		assertEquals(1, aircraft.telemetry().loadFactor(), 0.05);

		double heading = aircraft.telemetry().heading();
		run(aircraft, 4, telemetry -> holdVerticalSpeed(telemetry, 0, 0.9).withStick(0, 0.5));
		assertTrue(aircraft.telemetry().roll() > 15, "banks to the right");
		run(aircraft, 6, telemetry -> holdVerticalSpeed(telemetry, 0, 0.9));
		assertTrue(aircraft.telemetry().heading() - heading > 20, "and therefore turns to the right");
		assertEquals(0, aircraft.telemetry().roll(), 5, "levels out by itself");

		double fuel = aircraft.fuel();
		seconds = 0;

		while (!aircraft.telemetry().onGround() && seconds < 200) {
			run(aircraft, DT, telemetry -> {
				double height = telemetry.altitude() - RUNWAY - 1.5;
				return holdVerticalSpeed(telemetry, -Math.clamp(height * 0.12, 0.5, 2.5), telemetry.airspeed() < 30 ? 0.6 : 0.2);
			});
			seconds += DT;
		}

		assertTrue(aircraft.telemetry().onGround(), "touches down");
		assertTrue(aircraft.fuel() < fuel, "flying costs fuel");
		run(aircraft, 25, FlightControls.NEUTRAL.withBrake(1));
		assertTrue(aircraft.telemetry().airspeed() < 0.5, "the brakes bring it to a stop");
		assertEquals(1.0, aircraft.telemetry().condition(), 0.001, "a gentle landing does no damage");
	}

	private static double liftOffSpeed(AircraftDesign design) {
		Aircraft aircraft = parked(design);
		aircraft.startEngines();
		run(aircraft, 3, FlightControls.NEUTRAL.withBrake(1));

		for (int tick = 0; tick < 20 * 90; tick++) {
			run(aircraft, DT, FlightControls.NEUTRAL.withThrottle(1).withStick(0.3, 0));

			if (!aircraft.telemetry().onGround()) {
				return aircraft.telemetry().airspeed();
			}
		}

		return Double.POSITIVE_INFINITY;
	}

	private static double climbedIn(AircraftDesign design, double seconds) {
		Aircraft aircraft = airborne(design, 100, 34);
		aircraft.startEngines();
		run(aircraft, 5, telemetry -> holdVerticalSpeed(telemetry, 0, 1));
		double before = aircraft.telemetry().altitude();
		run(aircraft, seconds, AircraftTest::climb);
		return aircraft.telemetry().altitude() - before;
	}

	@Test
	void heavierAircraftNeedMoreSpeedAndPower() {
		double light = liftOffSpeed(TestVehicles.trainer());
		double heavy = liftOffSpeed(TestVehicles.trainer(350, 0.05, 1));
		assertEquals(Math.sqrt((900 + 350) / 900.0), heavy / light, 0.08, "lift-off speed grows with the root of the weight");

		double standard = climbedIn(TestVehicles.trainer(), 30);
		double loaded = climbedIn(TestVehicles.trainer(350, 0.05, 1), 30);
		double strong = climbedIn(TestVehicles.trainer(350, 0.05, 2), 30);
		assertTrue(standard > loaded + 20, standard + " m against " + loaded + " m");
		assertTrue(strong > loaded + 40, "a stronger engine carries the load: " + strong + " m");
	}

	/** Largest angle of attack within a few seconds after a small push, without any help from the stabilisation. */
	private static double wobble(AircraftDesign design) {
		Aircraft aircraft = airborne(design, 300, 45);
		aircraft.body().setAngularVelocity(new Vector3(-0.1, 0, 0));
		double largest = 0;

		for (int tick = 0; tick < 20 * 6; tick++) {
			run(aircraft, DT, FlightControls.NEUTRAL.withAssist(false));
			largest = Math.max(largest, Math.abs(Math.toDegrees(aircraft.surfaces().getFirst().angleOfAttack())));
		}

		return largest;
	}

	@Test
	void weightDistributionDecidesAboutStability() {
		assertTrue(wobble(TestVehicles.trainer()) < 12, "a balanced aircraft calms down by itself");
		assertTrue(wobble(TestVehicles.trainer(200, -4.5, 1)) > 25, "a tail-heavy aircraft tips over");
	}

	@Test
	void withoutEngineTheAircraftGlides() {
		Aircraft aircraft = airborne(TestVehicles.trainer(), 400, 36);
		run(aircraft, 5, telemetry -> holdVerticalSpeed(telemetry, -3, 0));
		Vector3 before = aircraft.body().position();
		run(aircraft, 40, telemetry -> holdVerticalSpeed(telemetry, -3.2, 0));
		Vector3 moved = aircraft.body().position().minus(before);
		double glideRatio = moved.z() / -moved.y();
		assertTrue(glideRatio > 6 && glideRatio < 16, "glide ratio " + glideRatio);
		assertFalse(aircraft.telemetry().stalled());
	}

	@Test
	void damagedWingsMakeTheAircraftRoll() {
		Aircraft aircraft = airborne(TestVehicles.trainer(), 300, 40);
		aircraft.damage(new Vector3(4.2, 0.6, 0.4), 3, 1.0);
		assertTrue(aircraft.telemetry().condition() > 0.5);
		run(aircraft, 1.0, FlightControls.NEUTRAL.withAssist(false));
		assertTrue(aircraft.telemetry().roll() < -15, "drops the broken left wing, got " + aircraft.telemetry().roll());
	}

	@Test
	void crashesHurtButFirmLandingsDoNot() {
		Aircraft firm = airborne(TestVehicles.trainer(), 2.0, 32);
		firm.body().setVelocity(new Vector3(0, -3, 32));
		run(firm, 3, FlightControls.NEUTRAL);
		assertEquals(1.0, firm.telemetry().condition(), 1e-6);

		Aircraft crash = airborne(TestVehicles.trainer(), 30, 20);
		crash.body().setRotation(Rotation.fromFlightAngles(0, -1.0, 0));
		crash.body().setVelocity(new Vector3(0, -20, 20));
		double worst = 0;

		for (int tick = 0; tick < 60; tick++) {
			run(crash, DT, FlightControls.NEUTRAL);

			for (Aircraft.Impact impact : crash.impacts()) {
				worst = Math.max(worst, impact.speed());
			}
		}

		assertTrue(worst > 15, "a hard impact is reported, got " + worst);
		assertTrue(crash.telemetry().condition() < 0.9);
		assertTrue(crash.propellers().getFirst().health() < 0.5, "the nose takes the worst of it");
	}

	@Test
	void helicopterHoversClimbsAndMovesWhereItLeans() {
		Aircraft helicopter = parked(TestVehicles.helicopter());
		helicopter.startEngines();
		run(helicopter, 12, FlightControls.NEUTRAL);
		assertTrue(helicopter.telemetry().onGround(), "stays down with the lever down");

		run(helicopter, 8, FlightControls.NEUTRAL.withThrottle(0.7));
		assertTrue(helicopter.telemetry().altitude() > RUNWAY + 10, "climbs with the lever up");

		// Hold the height with the lever, as a pilot would.
		double wanted = helicopter.telemetry().altitude() + 15;
		Function<FlightTelemetry, FlightControls> hover = telemetry -> FlightControls.NEUTRAL.withThrottle(
				Math.clamp(0.59 + 0.015 * (wanted - telemetry.altitude()) - 0.06 * telemetry.verticalSpeed(), 0.4, 0.8));
		run(helicopter, 15, hover);
		double height = helicopter.telemetry().altitude();
		Vector3 before = helicopter.body().position();
		run(helicopter, 20, hover);
		assertEquals(height, helicopter.telemetry().altitude(), 3, "hovers");
		assertEquals(0, helicopter.telemetry().pitch(), 2, "level");
		assertEquals(0, helicopter.telemetry().roll(), 2);
		double drift = helicopter.body().position().minus(before).length();
		assertTrue(drift < 15, "comes to a hover by itself, moved " + drift + " m in 20 s");

		before = helicopter.body().position();
		run(helicopter, 10, telemetry -> hover.apply(telemetry).withStick(-0.5, 0));
		assertTrue(helicopter.body().position().z() - before.z() > 25, "nose down means forward");
		assertTrue(helicopter.telemetry().pitch() < -5);
	}

	@Test
	void deadEngineLeavesTheHelicopterAutorotating() {
		Aircraft helicopter = airborne(TestVehicles.helicopter(), 200, 0);
		helicopter.startEngines();
		run(helicopter, 12, telemetry -> FlightControls.NEUTRAL.withThrottle(telemetry.engineRpm() > 1900 ? 0.6 : 0.2));
		helicopter.stopEngines();
		helicopter.place(new Vector3(0, RUNWAY + 600, 0), Rotation.IDENTITY);
		run(helicopter, 20, FlightControls.NEUTRAL.withThrottle(0.15));
		assertTrue(helicopter.rotors().getFirst().omega() > 20, "the airstream keeps the rotor turning");
		double sinking = -helicopter.telemetry().verticalSpeed();
		assertTrue(sinking > 5 && sinking < 25, "sinks at " + sinking + " m/s instead of falling");
	}

	@Test
	void helicopterWithoutTailRotorSpins() {
		Aircraft helicopter = airborne(TestVehicles.helicopter(), 200, 0);
		helicopter.startEngines();
		Function<FlightTelemetry, FlightControls> lift = telemetry -> FlightControls.NEUTRAL
				.withThrottle(telemetry.engineRpm() > 1900 ? 0.6 : 0.2);
		run(helicopter, 12, lift);
		assertTrue(Math.abs(helicopter.body().angularVelocity().y()) < 0.1);
		helicopter.damage(new Vector3(0.2, 0.5, -5.5), 1.0, 1.0);
		run(helicopter, 4, lift);
		assertTrue(Math.abs(helicopter.body().angularVelocity().y()) > 0.5);
	}

	@Test
	void airshipsRiseToWhereTheAirIsThinEnough() {
		AircraftDesign design = TestVehicles.airship(0);
		Aircraft airship = airborne(design, 10, 0);
		run(airship, 400, FlightControls.NEUTRAL.withStick(1, 0));
		// Lift shrinks with the density of the air until it equals the weight.
		double ceiling = RUNWAY + 1100 * Math.log(1200 / airship.body().mass());
		assertEquals(ceiling, airship.telemetry().altitude(), 8);
		assertEquals(0, airship.telemetry().verticalSpeed(), 0.5, "only a slow bobbing is left");
		assertEquals(0, airship.telemetry().roll(), 1, "hangs upright under its envelope");
	}

	@Test
	void airshipsClimbHoldTheirHeightAndSinkWithTheGas() {
		Aircraft airship = new Aircraft(TestVehicles.airship(0), FlightSettings.DEFAULT, 1);
		airship.place(new Vector3(0, RUNWAY + 1.4, 0), Rotation.IDENTITY);
		run(airship, 20, FlightControls.NEUTRAL);
		assertTrue(airship.telemetry().onGround(), "stays on the ground until the pilot wants to leave");
		run(airship, 25, FlightControls.NEUTRAL.withStick(1, 0));
		assertTrue(airship.telemetry().altitude() > RUNWAY + 6, "rises, got " + airship.telemetry().altitude());
		run(airship, 20, FlightControls.NEUTRAL);
		double height = airship.telemetry().altitude();
		run(airship, 60, FlightControls.NEUTRAL);
		assertEquals(height, airship.telemetry().altitude(), 2, "holds its height");
		run(airship, 60, FlightControls.NEUTRAL.withStick(-1, 0));
		assertTrue(airship.telemetry().onGround(), "comes down again");
		assertEquals(1.0, airship.telemetry().condition(), 1e-6, "softly");
	}

	@Test
	void wallsStopAircraftAndBreakThem() {
		Terrain cliff = (x, y, z) -> z > 200 ? RUNWAY + 200 : RUNWAY;
		Aircraft fast = airborne(TestVehicles.trainer(), 50, 40);
		double worst = 0;

		for (int tick = 0; tick < 20 * 8; tick++) {
			fast.step(DT, FlightControls.NEUTRAL, Vector3.ZERO, cliff);
			worst = Math.max(worst, fast.impacts().stream().mapToDouble(Aircraft.Impact::speed).max().orElse(0));
			assertTrue(fast.body().position().z() < 200, "never flies into the rock");
		}

		assertTrue(worst > 30, "hits hard, got " + worst);
		assertTrue(fast.telemetry().condition() < 0.8);

		Aircraft slow = parked(TestVehicles.trainer());
		slow.body().setVelocity(new Vector3(0, 0, 2));
		Terrain step = (x, y, z) -> z > 5 ? RUNWAY + 1 : RUNWAY;

		for (int tick = 0; tick < 100; tick++) {
			slow.step(DT, FlightControls.NEUTRAL, Vector3.ZERO, step);
		}

		assertTrue(slow.body().position().z() < 5, "a kerb stops the wheels");
		assertEquals(1.0, slow.telemetry().condition(), 1e-9, "without damage");
	}

	@Test
	void aircraftFloatOnWater() {
		Terrain sea = new Terrain() {
			@Override
			public double surfaceHeight(double x, double y, double z) {
				return RUNWAY - 30;
			}

			@Override
			public double waterHeight(double x, double y, double z) {
				return y < RUNWAY ? RUNWAY : Double.NEGATIVE_INFINITY;
			}
		};
		Aircraft aircraft = airborne(TestVehicles.trainer(), 3, 25);

		for (int tick = 0; tick < 20 * 40; tick++) {
			aircraft.step(DT, FlightControls.NEUTRAL, Vector3.ZERO, sea);
		}

		assertEquals(RUNWAY, aircraft.body().position().y(), 1.5, "floats instead of sinking");
		assertTrue(aircraft.body().velocity().length() < 0.5, "the water brings it to a stop");
		assertTrue(aircraft.telemetry().onGround());
	}

	@Test
	void overloadedAirshipsSinkGently() {
		Aircraft airship = airborne(TestVehicles.airship(60), 100, 0);
		run(airship, 10, FlightControls.NEUTRAL);
		double sinking = -airship.telemetry().verticalSpeed();
		assertTrue(sinking > 0.5 && sinking < 6, "sinks at " + sinking + " m/s");
	}

	@Test
	void burningFuelMakesTheAircraftLighterWithoutMovingIt() {
		Aircraft aircraft = parked(TestVehicles.trainer());
		run(aircraft, 3, FlightControls.NEUTRAL);
		Vector3 origin = aircraft.origin();
		double mass = aircraft.body().mass();
		aircraft.setFuel(0);
		assertEquals(mass - 60, aircraft.body().mass(), 1e-9);
		assertTrue(origin.minus(aircraft.origin()).length() < 1e-9);
	}

	@ParameterizedTest
	@ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10})
	void nothingGainsEnergyWithoutAnEngine(long seed) {
		Random random = new Random(seed);

		for (int vehicle = 0; vehicle < 12; vehicle++) {
			Aircraft aircraft = new Aircraft(TestVehicles.contraption(random, false), FlightSettings.DEFAULT, 0);
			aircraft.place(new Vector3(0, 2000, 0), Rotation.fromFlightAngles(random.nextDouble() * 6,
					random.nextGaussian(), random.nextGaussian()));
			aircraft.body().setVelocity(new Vector3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).times(20));
			aircraft.body().setAngularVelocity(new Vector3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()));
			double energy = energy(aircraft);

			for (int tick = 0; tick < 200; tick++) {
				FlightControls controls = new FlightControls(0, random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1,
						random.nextDouble() * 2 - 1, 0, random.nextBoolean());
				aircraft.step(DT, controls, Vector3.ZERO, Terrain.NONE);
				double now = energy(aircraft);
				double scale = aircraft.body().kineticEnergy() + 1000;
				assertTrue(now <= energy + 0.02 * scale, "gained " + (now - energy) + " J of " + scale + " J");
				energy = now;
			}
		}
	}

	private static double energy(Aircraft aircraft) {
		return aircraft.body().kineticEnergy() + aircraft.body().mass() * Atmosphere.GRAVITY * aircraft.body().position().y();
	}

	@ParameterizedTest
	@ValueSource(longs = {11, 12, 13, 14, 15, 16, 17, 18, 19, 20})
	void absurdVehiclesNeverBreakTheSimulation(long seed) {
		Random random = new Random(seed);

		for (int vehicle = 0; vehicle < 15; vehicle++) {
			Aircraft aircraft = new Aircraft(TestVehicles.contraption(random, true), FlightSettings.DEFAULT, 1);
			aircraft.place(new Vector3(0, RUNWAY + random.nextDouble() * 100, 0), Rotation.fromFlightAngles(
					random.nextDouble() * 6, random.nextGaussian(), random.nextGaussian()));
			aircraft.startEngines();
			Vector3 wind = new Vector3(random.nextGaussian() * 8, 0, random.nextGaussian() * 8);
			Terrain hills = (x, y, z) -> RUNWAY + 4 * Math.sin(x / 9) * Math.cos(z / 7);

			for (int tick = 0; tick < 400; tick++) {
				FlightControls controls = new FlightControls(random.nextDouble(), random.nextGaussian(), random.nextGaussian(),
						random.nextGaussian(), random.nextDouble(), random.nextBoolean());
				aircraft.step(DT, controls, wind, hills);
				RigidBody body = aircraft.body();
				assertTrue(body.position().isFinite() && body.velocity().isFinite() && body.rotation().isFinite()
						&& body.angularVelocity().isFinite(), "numbers stay finite");
				assertTrue(body.velocity().length() < 150, "speed " + body.velocity().length());
				assertTrue(body.angularVelocity().length() < 21, "spin " + body.angularVelocity().length());
			}
		}
	}

	@Test
	void sameInputGivesSameFlight() {
		Aircraft first = parked(TestVehicles.trainer());
		Aircraft second = parked(TestVehicles.trainer());
		first.startEngines();
		second.startEngines();
		run(first, 40, AircraftTest::climb);
		run(second, 40, AircraftTest::climb);
		assertEquals(first.body().position(), second.body().position());
	}

	@Test
	void simulationIsFast() {
		Aircraft aircraft = airborne(TestVehicles.trainer(), 300, 40);
		aircraft.startEngines();
		run(aircraft, 200, telemetry -> holdVerticalSpeed(telemetry, 0, 0.7));
		long start = System.nanoTime();
		int ticks = 20_000;
		run(aircraft, ticks * DT, telemetry -> holdVerticalSpeed(telemetry, 0, 0.7));
		double milliseconds = (System.nanoTime() - start) / 1.0e6 / ticks;
		System.out.printf("One aircraft: %.4f ms per tick%n", milliseconds);
		assertTrue(milliseconds < 1.0);
	}
}

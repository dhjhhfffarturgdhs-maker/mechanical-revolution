package dev.mechanicalrevolution.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.mechanics.MechanicalGraph;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.mechanics.MechanicalPort;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.mechanics.TorqueSource;

class PowerSourcesTest {
	private static final double DT = RotationUnits.TICK_SECONDS;
	private static final MechanicalSpec AXLE = new MechanicalSpec(2.0, 0.5, 0.0, 4096, 1.0e6);
	private static final CombustionEngine.Design ENGINE = new CombustionEngine.Design(300, 600, 1800, 3000, 40_000, 800);

	private static double omega(double rpm) {
		return RotationUnits.rpmToRadPerSecond(rpm);
	}

	/** A source on one end of an axle and a machine on the other. */
	private static MechanicalGraph drive(TorqueSource source, MechanicalLoad load) {
		MechanicalGraph graph = new MechanicalGraph();
		graph.put(1, AXLE, List.of(MechanicalPort.shaft(2)), source, null);
		graph.put(2, AXLE, List.of(MechanicalPort.shaft(1)), null, load);
		return graph;
	}

	private static void assertNeverPushesHarderAtHigherSpeed(TorqueSource source, double maxRpm) {
		double previous = Double.POSITIVE_INFINITY;

		for (double rpm = -maxRpm; rpm <= maxRpm; rpm += maxRpm / 2000) {
			double torque = source.torque(omega(rpm));
			assertTrue(torque <= previous + 1.0e-9, "torque rises at " + rpm + " RPM");
			assertTrue(Math.abs(torque) <= source.maxTorque() + 1.0e-9, "more torque than advertised at " + rpm);
			previous = torque;
		}
	}

	@Test
	void everySourceKeepsTheSolverContract() {
		for (int direction : new int[] {1, -1}) {
			GovernedSource governed = new GovernedSource();
			governed.set(100, 50, direction);
			assertNeverPushesHarderAtHigherSpeed(governed, 300);

			DroopSource droop = new DroopSource();
			droop.set(omega(20), 800, direction);
			assertNeverPushesHarderAtHigherSpeed(droop, 60);

			CombustionEngine engine = runningEngine();
			engine.setDirection(direction);

			for (double throttle = 0; throttle <= 1; throttle += 0.25) {
				engine.setThrottle(throttle);
				assertNeverPushesHarderAtHigherSpeed(engine, 5000);
			}
		}
	}

	@Test
	void handCrankStopsWhenNobodyTurnsIt() {
		HandCrank crank = new HandCrank();
		MechanicalGraph graph = drive(crank, speed -> 20);

		for (int tick = 0; tick < 100; tick++) {
			if (tick % 4 == 0) {
				crank.turn(1);
			}

			crank.tick();
			graph.tick(DT);
		}

		assertEquals(60, graph.node(2).rpm(), 3);

		for (int tick = 0; tick < 60; tick++) {
			crank.tick();
			graph.tick(DT);
		}

		assertFalse(crank.isTurning());
		assertEquals(0, graph.node(2).rpm());
	}

	@Test
	void fasterStreamsPushWaterWheelsMuchHarder() {
		WaterWheel wheel = new WaterWheel(1.5, 0.5);
		DroopSource river = new DroopSource();
		DroopSource rapids = new DroopSource();
		wheel.update(river, 1.0, 3, 0);
		wheel.update(rapids, 2.0, 3, 0);
		assertEquals(4, rapids.maxTorque() / river.maxTorque(), 1.0e-9);
		assertEquals(2, rapids.freeOmega() / river.freeOmega(), 1.0e-9);
		assertEquals(8, rapids.peakPower() / river.peakPower(), 1.0e-9);
	}

	@Test
	void waterWheelsNeedMovingWater() {
		WaterWheel wheel = new WaterWheel(1.5, 0.5);
		DroopSource source = new DroopSource();
		wheel.update(source, 0, 3, 0);
		assertEquals(0, source.direction(), "still water does nothing");
		wheel.update(source, 1.2, 0, 0);
		assertEquals(0, source.direction(), "a dry wheel does nothing");
		wheel.update(source, -1.2, 3, 0);
		assertEquals(-1, source.direction(), "the stream decides the direction");
		wheel.update(source, 0, 0, 3);
		assertTrue(source.maxTorque() > 1000 && source.direction() == 1, "a waterfall works without a stream");
	}

	@Test
	void windIsRepeatableSmoothAndStrongerHighUpAndInStorms() {
		WindField wind = new WindField(42);
		WindField sameWorld = new WindField(42);
		WindField otherWorld = new WindField(43);
		double sum = 0;
		double lowest = Double.POSITIVE_INFINITY;
		double highest = 0;
		int samples = 200_000;
		boolean differs = false;

		for (int i = 0; i < samples; i++) {
			double time = i * 20.0;
			double speed = wind.speed(time, 80, WindField.Weather.CLEAR);
			assertEquals(speed, sameWorld.speed(time, 80, WindField.Weather.CLEAR));
			differs |= Math.abs(speed - otherWorld.speed(time, 80, WindField.Weather.CLEAR)) > 1;
			assertEquals(speed, wind.speed(time + 1, 80, WindField.Weather.CLEAR), 0.35, "no sudden jumps");
			assertTrue(wind.speed(time, 200, WindField.Weather.CLEAR) > speed);
			assertTrue(wind.speed(time, 80, WindField.Weather.THUNDER) > speed * 1.5);
			sum += speed;
			lowest = Math.min(lowest, speed);
			highest = Math.max(highest, speed);
		}

		assertTrue(differs, "every world has its own weather");
		assertEquals(6.5, sum / samples, 0.6);
		assertTrue(lowest > 1 && lowest < 3, "calm spells exist, got " + lowest);
		assertTrue(highest > 10 && highest < 14, "windy days exist, got " + highest);
	}

	@Test
	void windmillPowerGrowsWithTheCubeOfTheWind() {
		DroopSource breeze = new DroopSource();
		DroopSource wind = new DroopSource();
		Windmill.update(breeze, 5, 60, 5, 1);
		Windmill.update(wind, 10, 60, 5, 1);
		assertEquals(8, wind.peakPower() / breeze.peakPower(), 1.0e-9);

		// No wheel can take more than 59 % out of the wind (Betz's law).
		double inTheWind = 0.5 * 1.2 * 60 * 10 * 10 * 10;
		assertTrue(wind.peakPower() / inTheWind < 0.593, "got " + wind.peakPower() / inTheWind);
	}

	@Test
	void windmillsProtectThemselvesInStorms() {
		DroopSource source = new DroopSource();
		Windmill.update(source, 14, 60, 5, 1);
		double strong = source.maxTorque();
		Windmill.update(source, 19, 60, 5, 1);
		assertTrue(source.maxTorque() < strong && source.maxTorque() > 0);
		Windmill.update(source, 25, 60, 5, 1);
		assertEquals(0, source.maxTorque());
	}

	@Test
	void steamEngineNeedsWaterFireAndPatience() {
		SteamBoiler boiler = new SteamBoiler(200, 10);
		SteamEngine engine = new SteamEngine(boiler, 0.02, 120);
		engine.step(DT, 0, 0, 1, 1);
		assertEquals(0, engine.maxTorque(), "cold and empty");

		boiler.fill(500);
		assertEquals(200, boiler.water(), "only what fits");
		double seconds = 0;

		while (boiler.pressure() < 6 && seconds < 3600) {
			engine.step(DT, 400_000, 0, 1, 1);
			seconds += DT;
		}

		assertTrue(seconds > 60 && seconds < 900, "raising steam took " + seconds + " s");
		assertEquals(156.5, boiler.temperature(), 0.5, "6 bar is about 156 °C");
		assertTrue(engine.maxTorque() > 1000);
	}

	@Test
	void steamEngineTurnsFireIntoWorkButNeverMoreThanTheFireGives() {
		SteamBoiler boiler = new SteamBoiler(200, 10);
		SteamEngine engine = new SteamEngine(boiler, 0.02, 120);
		boiler.fill(200);
		boiler.restore(200, 170, 170);
		MechanicalGraph graph = drive(engine, speed -> 1200);
		double work = 0;
		double heat = 0;
		double startTemperature = boiler.temperature();
		double startWater = boiler.water();

		for (int tick = 0; tick < 20 * 300; tick++) {
			double omega = graph.node(1).omega();
			engine.step(DT, 700_000, omega, 1, 1);
			boiler.fill(startWater - boiler.water());
			graph.tick(DT);
			work += 1200 * graph.node(2).omega() * DT;
			heat += 700_000 * DT;
		}

		assertEquals(120, graph.node(2).rpm(), 6, "the governor holds the speed");
		double stored = (startTemperature - boiler.temperature()) * startWater * 4186;
		assertTrue(work > 0.01 * heat, "useful work: " + work / heat);
		assertTrue(work < 0.2 * (heat + Math.max(0, stored)), "no miracle engine: " + work / heat);
	}

	@Test
	void theSafetyValveLimitsThePressure() {
		SteamBoiler boiler = new SteamBoiler(200, 10);
		boiler.fill(200);
		boolean vented = false;

		for (int tick = 0; tick < 20 * 900; tick++) {
			boiler.step(DT, 800_000, 0);
			vented |= boiler.isVenting();
			assertTrue(boiler.pressure() <= 10 + 1.0e-6);
		}

		assertTrue(vented);
		assertTrue(boiler.water() < 200, "venting uses up water");
	}

	@Test
	void firingABoilerDryDamagesIt() {
		SteamBoiler boiler = new SteamBoiler(200, 10);
		boiler.fill(20);
		assertTrue(boiler.isLowOnWater());

		for (int tick = 0; tick < 20 * 10; tick++) {
			boiler.step(DT, 400_000, 0);
		}

		assertFalse(boiler.isDamaged(), "there is time to react");

		for (int tick = 0; tick < 20 * 20; tick++) {
			boiler.step(DT, 400_000, 0);
		}

		assertTrue(boiler.isDamaged());
	}

	private static CombustionEngine runningEngine() {
		CombustionEngine engine = new CombustionEngine(ENGINE);
		engine.start();

		for (int tick = 0; tick < 40; tick++) {
			engine.step(DT, omega(ENGINE.idleRpm()), 1.0e9, 1);
		}

		assertEquals(CombustionEngine.State.RUNNING, engine.state());
		return engine;
	}

	@Test
	void combustionEngineStartsIdlesAndAnswersTheThrottle() {
		CombustionEngine engine = new CombustionEngine(ENGINE);
		MechanicalGraph graph = drive(engine, speed -> 0.2 * speed);
		engine.start();

		for (int tick = 0; tick < 200; tick++) {
			engine.step(DT, graph.node(1).omega(), 1.0e9, 1);
			graph.tick(DT);
		}

		assertEquals(CombustionEngine.State.RUNNING, engine.state());
		assertEquals(ENGINE.idleRpm(), graph.node(1).rpm(), 0.2 * ENGINE.idleRpm());

		engine.setThrottle(1);

		for (int tick = 0; tick < 400; tick++) {
			engine.step(DT, graph.node(1).omega(), 1.0e9, 1);
			graph.tick(DT);
		}

		assertTrue(graph.node(1).rpm() > 2000);
	}

	@Test
	void combustionEngineNeedsFuel() {
		CombustionEngine engine = new CombustionEngine(ENGINE);
		engine.start();
		engine.step(DT, 0, 0, 1);
		assertEquals(CombustionEngine.State.OUT_OF_FUEL, engine.state());
		assertEquals(0, engine.torque(0));
	}

	@Test
	void tooMuchLoadStallsTheEngine() {
		CombustionEngine engine = runningEngine();
		engine.setThrottle(1);
		MechanicalGraph graph = drive(engine, speed -> 5000);
		graph.restoreSpeed(1, omega(1500));
		graph.restoreSpeed(2, omega(1500));

		for (int tick = 0; tick < 100; tick++) {
			graph.tick(DT);
			engine.step(DT, graph.node(1).omega(), 1.0e9, 1);
		}

		assertEquals(CombustionEngine.State.STALLED, engine.state());
	}

	@Test
	void harderWorkBurnsMoreFuelAndEfficiencyStaysRealistic() {
		CombustionEngine engine = runningEngine();
		double speed = omega(1800);
		engine.setThrottle(0.25);
		double light = engine.step(DT, speed, 1.0e9, 1);
		engine.setThrottle(1);
		double heavy = engine.step(DT, speed, 1.0e9, 1);
		double work = engine.torque(speed) * speed * DT;
		assertTrue(heavy > 2.5 * light);
		assertTrue(work / heavy > 0.25 && work / heavy < 0.33, "efficiency " + work / heavy);
	}

	@Test
	void coolingDecidesWhetherTheEngineSurvives() {
		CombustionEngine cooled = runningEngine();
		CombustionEngine boxedIn = runningEngine();
		cooled.setThrottle(1);
		boxedIn.setThrottle(1);
		double speed = omega(1800);
		int seizedAfter = -1;

		for (int tick = 0; tick < 20 * 600; tick++) {
			cooled.step(DT, speed, 1.0e9, 1);
			boxedIn.step(DT, speed, 1.0e9, 0);

			if (seizedAfter < 0 && boxedIn.state() == CombustionEngine.State.SEIZED) {
				seizedAfter = tick / 20;
			}
		}

		assertEquals(CombustionEngine.State.RUNNING, cooled.state());
		assertEquals(1.0, cooled.health());
		assertTrue(cooled.temperature() > 80 && cooled.temperature() < 115, "got " + cooled.temperature());
		assertTrue(cooled.temperature() <= ENGINE.fullLoadTemperature() + 0.1, "the design promises the worst case");
		assertTrue(seizedAfter > 20 && seizedAfter < 300, "seized after " + seizedAfter + " s");
		boxedIn.start();
		assertEquals(CombustionEngine.State.SEIZED, boxedIn.state(), "a seized engine needs repairs, not a key");
	}

	@Test
	void damagedEnginesAreWeaker() {
		CombustionEngine engine = runningEngine();
		engine.setThrottle(1);
		double healthy = engine.torque(omega(1500));
		engine.setHealth(0.4);
		assertEquals(0.55, engine.torque(omega(1500)) / healthy, 1.0e-6);
	}

	@Test
	void electricMotorIsLimitedByItsSupply() {
		ElectricMotor motor = new ElectricMotor(10_000, 200);
		motor.setTargetRpm(300);
		double speed = omega(280);
		double wanted = motor.step(DT, speed, 1.0e9);
		double fullTorque = motor.torque(speed);
		assertEquals(200, fullTorque, 1.0e-9);

		double used = motor.step(DT, speed, wanted / 2);
		assertEquals(wanted / 2, used, 1.0e-9);
		assertTrue(motor.torque(speed) < 0.52 * fullTorque);

		motor.step(DT, speed, 0);
		assertEquals(0, motor.torque(speed));

		motor.setTargetRpm(-300);
		motor.step(DT, 0, 1.0e9);
		assertTrue(motor.torque(0) < 0);
	}

	@Test
	void aMotorDrivingAGeneratorIsNotAPerpetualMotionMachine() {
		ElectricMotor motor = new ElectricMotor(10_000, 200);
		Generator generator = new Generator(8_000, 300);
		motor.setTargetRpm(300);
		MechanicalGraph graph = drive(motor, generator);
		double battery = 2.0e6;
		double start = battery;

		for (int tick = 0; tick < 20 * 120; tick++) {
			battery -= motor.step(DT, graph.node(1).omega(), battery);
			graph.tick(DT);
			battery += generator.electricPower(graph.node(2).omega()) * DT;
		}

		assertTrue(battery < 0.95 * start, "the battery has to run down, " + battery / start + " left");
	}

	@Test
	void aFullStorageLetsTheGeneratorSpinFreely() {
		Generator generator = new Generator(8_000, 300);
		assertTrue(generator.resistance(omega(300)) > 200);
		generator.setExcitation(0);
		assertEquals(0, generator.resistance(omega(300)));
		assertEquals(0, generator.electricPower(omega(300)));
	}
}

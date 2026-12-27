package dev.mechanicalrevolution.aviation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.physics.Aircraft;
import dev.mechanicalrevolution.physics.FlightControls;
import dev.mechanicalrevolution.physics.FlightSettings;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Terrain;
import dev.mechanicalrevolution.physics.Vector3;

/** Drives cars made of blocks over flat ground, stairs, hills and into walls. */
class GroundVehicleTest {
	private static final double DT = 0.05;

	/** A vehicle with its engine running, standing on the ground. */
	private static final class Drive {
		private final Aircraft vehicle;
		private final Terrain terrain;
		private double seconds;

		Drive(BuiltAircraft built, Terrain terrain) {
			this.terrain = terrain;
			vehicle = new Aircraft(built.blueprint().design(), FlightSettings.DEFAULT, 1);
			vehicle.place(new Vector3(0, terrain.surfaceHeight(0, 200, 0) + 1.5, 0), Rotation.IDENTITY);
			vehicle.startEngines();
			go(3, 0, 0, 1);
		}

		void go(double time, double drive, double steering, double brake) {
			for (double passed = 0; passed < time; passed += DT) {
				vehicle.step(DT, FlightControls.driving(drive, steering, brake), Vector3.ZERO, terrain);
				seconds += DT;
			}
		}

		double speed() {
			return vehicle.body().rotation().toBody(vehicle.body().velocity()).z();
		}

		Vector3 place() {
			return vehicle.origin();
		}

		double lean() {
			return vehicle.body().rotation().toWorld(Vector3.UP).y();
		}
	}

	private static Terrain stairs(double from, int length, int steps) {
		return (x, y, z) -> Math.clamp(Math.floor((z - from) / length) + 1, 0, steps);
	}

	@Test
	void standsStillAndLevel() {
		Drive drive = new Drive(BuiltAircraft.car(), Terrain.flat(0));
		Vector3 before = drive.place();
		drive.go(20, 0, 0, 0);
		assertEquals(1.5, drive.place().y(), 0.08, "stands exactly where it was built");
		assertTrue(drive.place().minus(before).length() < 0.05);
		assertTrue(drive.lean() > 0.999);
	}

	@Test
	void acceleratesAndBrakes() {
		Drive drive = new Drive(BuiltAircraft.car(), Terrain.flat(0));
		drive.go(5, 1, 0, 0);
		double afterFive = drive.speed();
		drive.go(25, 1, 0, 0);
		double top = drive.speed();
		double from = drive.place().z();
		double before = drive.seconds;

		while (drive.speed() > 0.3 && drive.seconds < before + 20) {
			drive.go(DT, 0, 0, 1);
		}

		assertTrue(afterFive > 10, "after five seconds " + afterFive);
		assertTrue(top > 18 && top < 26, "top speed " + top);
		assertTrue(drive.place().z() - from < 45);
		drive.go(6, -1, 0, 0);
		assertEquals(-6.5, drive.speed(), 1.0, "backward is slow");
	}

	@Test
	void steersWithoutFallingOver() {
		for (BuiltAircraft built : new BuiltAircraft[] {BuiltAircraft.car(), BuiltAircraft.truck()}) {
			for (int side = -1; side <= 1; side += 2) {
				Drive drive = new Drive(built, Terrain.flat(0));
				drive.go(8, 1, 0, 0);
				double least = 1;
				double before = drive.vehicle.telemetry().heading();
				double turned = 0;

				for (double time = 0; time < 10; time += DT) {
					drive.go(DT, 1, side, 0);
					least = Math.min(least, drive.lean());
					double now = drive.vehicle.telemetry().heading();
					turned += Math.IEEEremainder(now - before, 360);
					before = now;
				}

				assertTrue(turned * side > 80, "turns to the right side: " + turned);
				assertTrue(least > 0.9, "stays on its wheels: " + least);
			}
		}
	}

	@Test
	void climbsStairs() {
		for (int length = 2; length <= 5; length++) {
			Drive drive = new Drive(BuiltAircraft.car(), stairs(8, length, 12));
			double least = 1;
			double fastest = 0;

			for (double time = 0; time < 25 && drive.place().z() < 8 + 12 * length + 6; time += DT) {
				drive.go(DT, 0.6, 0, 0);
				least = Math.min(least, drive.lean());
				fastest = Math.max(fastest, drive.vehicle.body().velocity().y());
			}

			assertTrue(drive.place().y() > 12, "stairs with a depth of " + length);
			assertTrue(least > 0.6);
			assertTrue(drive.vehicle.hullHealth() > 0.9);
		}
	}

	@Test
	void fallenCarsGetUpAgain() {
		for (double angle : new double[] {2.4, 3.14159, -2.6}) {
			Drive drive = new Drive(BuiltAircraft.car(), Terrain.flat(0));
			drive.vehicle.place(new Vector3(0, 2.2, 0), Rotation.around(Vector3.FORWARD, angle));
			drive.go(3, 0, 0, 0);
			double fallen = drive.lean();
			drive.go(6, 0, 0, 1);
			assertTrue(fallen < 0, "it really lies on its roof: " + fallen);
			assertTrue(drive.lean() > 0.99, "stands on its wheels again");
		}
	}

	@Test
	void hillsCostEnergy() {
		Drive drive = new Drive(BuiltAircraft.car(), stairs(30, 3, 100));
		drive.go(3.2, 1, 0, 0);
		double speed = drive.speed();
		double height = drive.place().y();

		while (drive.speed() > 0.2 && drive.seconds < 60) {
			drive.go(DT, 0, 0, 0);
		}

		double risen = drive.place().y() - height;
		assertTrue(risen < 1.15 * speed * speed / 2 / 9.81 + 0.5, "nobody climbs for free: " + risen);
		assertTrue(risen > 0.4 * speed * speed / 2 / 9.81);
		drive.go(4, 0, 0, 0);
		assertTrue(drive.speed() < -1, "without brakes it rolls back down: " + drive.speed());
		drive.go(8, 0, 0, 1);
		Vector3 parked = drive.place();
		drive.go(10, 0, 0, 1);
		assertTrue(drive.place().minus(parked).length() < 0.6, "the brake holds it on a slope");
	}

	@Test
	void wallsStopIt() {
		Terrain wall = (x, y, z) -> z > 60 ? 4 : 0;
		Drive drive = new Drive(BuiltAircraft.car(), wall);
		drive.go(15, 1, 0, 0);
		assertTrue(drive.place().z() < 60);
		assertTrue(drive.vehicle.hullHealth() < 1, "crashes hurt");
		assertTrue(Math.abs(drive.speed()) < 2);
	}

	@Test
	void roughGroundDoesNotShakeItApart() {
		Terrain rough = (x, y, z) -> Math.floorMod((int) Math.floor(x) * 7919 + (int) Math.floor(z) * 104729, 5) == 0 ? 1 : 0;
		Drive drive = new Drive(BuiltAircraft.car(), rough);
		double least = 1;

		for (double time = 0; time < 30; time += DT) {
			drive.go(DT, 0.5, Math.sin(time), 0);
			least = Math.min(least, drive.lean());
		}

		assertTrue(least > 0.5);
		assertTrue(drive.vehicle.hullHealth() > 0.8);
	}

	@Test
	void roughGroundNeverTipsItOver() {
		for (int seed = 0; seed < 12; seed++) {
			int number = seed;
			Terrain rough = (x, y, z) -> Math.floorMod(((int) Math.floor(x) * 73856093 ^ (int) Math.floor(z) * 19349663 ^ number * 83492791) >> 3, 9) == 0
					? 1 : 0;
			Drive drive = new Drive(BuiltAircraft.car(), rough);

			for (double time = 0; time < 20; time += DT) {
				drive.go(DT, 0.7, Math.sin(time), 0);
				assertTrue(drive.lean() > 0.2, "ground number " + number);
			}
		}
	}

	@Test
	void keysWorkLikePedals() {
		PilotKeys forward = new PilotKeys(PilotKeys.Key.FORWARD.bit());
		PilotKeys back = new PilotKeys(PilotKeys.Key.BACK.bit() | PilotKeys.Key.LEFT.bit());
		assertEquals(1, forward.driving(0).drive());
		assertEquals(0, forward.driving(-5).drive());
		assertEquals(1, forward.driving(-5).brake());
		assertEquals(1, back.driving(5).brake());
		assertEquals(-1, back.driving(0).drive());
		assertEquals(-1, back.driving(0).yaw());
	}

	@Test
	void checkKnowsCarsAndBoats() {
		PreflightCheck car = PreflightCheck.of(BuiltAircraft.car().blueprint(), 1);
		assertEquals(PreflightCheck.Type.CAR, car.type());
		assertTrue(car.isReady());
		assertEquals(PreflightCheck.Level.GOOD, car.line("climb").level());
		assertNotNull(car.line("top_speed"));
		PreflightCheck truck = PreflightCheck.of(BuiltAircraft.truck().blueprint(), 1);
		assertNotNull(truck.line("low_clearance"), "the frame of the truck hangs too low");
		PreflightCheck boat = PreflightCheck.of(BuiltAircraft.boat().blueprint(), 1);
		assertEquals(PreflightCheck.Type.BOAT, boat.type());
		assertTrue(boat.isReady(), boat.toString());
	}

	@Test
	void boatsSwimAndSteer() {
		Terrain lake = new Terrain() {
			@Override
			public double surfaceHeight(double x, double y, double z) {
				return -20;
			}

			@Override
			public double waterHeight(double x, double y, double z) {
				return y < 0 ? 0 : Double.NEGATIVE_INFINITY;
			}
		};
		Aircraft boat = new Aircraft(BuiltAircraft.boat().blueprint().design(), FlightSettings.DEFAULT, 1);
		boat.place(new Vector3(0, 1.5, 0), Rotation.IDENTITY);
		boat.startEngines();

		for (double time = 0; time < 30; time += DT) {
			boat.step(DT, new FlightControls(Math.min(1, time / 5), 0, 0, 0, 0, true), Vector3.ZERO, lake);
		}

		double speed = boat.body().velocity().length();
		double before = boat.telemetry().heading();

		for (double time = 0; time < 4; time += DT) {
			boat.step(DT, new FlightControls(1, 0, 1, 0, 0, true), Vector3.ZERO, lake);
		}

		assertTrue(speed > 6, "speed " + speed);
		assertTrue(Math.IEEEremainder(boat.telemetry().heading() - before, 360) > 20, "turns right");
		assertTrue(boat.body().rotation().toWorld(Vector3.UP).y() > 0.9);
	}
}

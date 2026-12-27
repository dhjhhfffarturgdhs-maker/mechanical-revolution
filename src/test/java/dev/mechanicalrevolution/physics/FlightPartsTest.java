package dev.mechanicalrevolution.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class FlightPartsTest {
	private static void assertClose(Vector3 expected, Vector3 actual, double tolerance) {
		assertTrue(expected.minus(actual).length() <= tolerance, "expected " + expected + " but got " + actual);
	}

	private static AeroSurface wing(double camber) {
		return new AeroSurface(AeroSurface.Shape.fixed(Vector3.ZERO, Vector3.FORWARD, Vector3.UP, 10, 6, camber));
	}

	/** Motion with the given angle of attack: the wing sinks a little while it moves forward. */
	private static Vector3 motion(double speed, double degrees) {
		double angle = Math.toRadians(degrees);
		return new Vector3(0, -speed * Math.sin(angle), speed * Math.cos(angle));
	}

	@Test
	void flightAnglesFollowMinecraftConventions() {
		assertClose(new Vector3(-1, 0, 0), Rotation.fromFlightAngles(Math.PI / 2, 0, 0).toWorld(Vector3.FORWARD), 1e-12);
		assertTrue(Rotation.fromFlightAngles(0, 0.3, 0).toWorld(Vector3.FORWARD).y() > 0, "positive pitch lifts the nose");
		assertTrue(Rotation.fromFlightAngles(0, 0, 0.3).toWorld(Vector3.LEFT).y() > 0, "positive roll lowers the right wing");

		Random random = new Random(1);

		for (int i = 0; i < 1000; i++) {
			double yaw = (random.nextDouble() - 0.5) * 6;
			double pitch = (random.nextDouble() - 0.5) * 3;
			double roll = (random.nextDouble() - 0.5) * 6;
			Rotation rotation = Rotation.fromFlightAngles(yaw, pitch, roll);
			assertEquals(yaw, rotation.yaw(), 1e-9);
			assertEquals(pitch, rotation.pitch(), 1e-9);
			assertEquals(roll, rotation.roll(), 1e-9);
			Vector3 v = new Vector3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
			assertClose(v, rotation.toBody(rotation.toWorld(v)), 1e-12);
		}
	}

	@Test
	void tumblingConservesAngularMomentumAndEnergy() {
		RigidBody body = new RigidBody(100, Matrix3.diagonal(20, 50, 90));
		// Rotation around the middle axis is unstable, the famous flipping wing nut.
		body.setAngularVelocity(new Vector3(0.05, 6, 0.02));
		Vector3 momentum = body.angularMomentum();
		double energy = body.kineticEnergy();
		boolean flipped = false;

		for (int i = 0; i < 20 * 4 * 30; i++) {
			body.step(Vector3.ZERO, Vector3.ZERO, 0, 0.0125);
			flipped |= body.angularVelocity().y() < -3;
		}

		assertTrue(flipped, "the body should flip over again and again");
		assertClose(momentum, body.angularMomentum(), 1.0e-6 * momentum.length());
		assertEquals(energy, body.kineticEnergy(), 0.01 * energy);
	}

	@Test
	void balancePointAndInertiaFollowTheParts() {
		MassProperties dumbbell = new MassProperties.Builder()
				.add(30, new Vector3(0, 0, 2), new Vector3(1.0e-6, 1.0e-6, 1.0e-6))
				.add(10, new Vector3(0, 0, -2), new Vector3(1.0e-6, 1.0e-6, 1.0e-6))
				.build();
		assertEquals(40, dumbbell.mass(), 1e-9);
		assertClose(new Vector3(0, 0, 1), dumbbell.centre(), 1e-9);
		// Reduced mass times distance squared.
		assertEquals(30 * 10 / 40.0 * 16, dumbbell.inertia().row0().x(), 1e-6);
		assertEquals(0, dumbbell.inertia().row2().z(), 1e-6);
	}

	@Test
	void liftGrowsWithAngleAndWithTheSquareOfSpeed() {
		AeroSurface wing = wing(0);
		double slow = wing.force(motion(20, 4), 1.225, 0).y();
		double fast = wing.force(motion(40, 4), 1.225, 0).y();
		double steep = wing.force(motion(20, 8), 1.225, 0).y();
		assertEquals(4, fast / slow, 1e-9);
		assertEquals(2, steep / slow, 0.05);
		assertEquals(0, wing.force(motion(20, 0), 1.225, 0).y(), 1e-9);
		assertTrue(wing(0.25).force(motion(20, 0), 1.225, 0).y() > 0, "a curved wing lifts even without an angle");
	}

	@Test
	void wingsStallAtLargeAngles() {
		AeroSurface wing = wing(0);
		Vector3 before = wing.force(motion(30, 14), 1.225, 0);
		assertTrue(!wing.isStalled());
		Vector3 after = wing.force(motion(30, 26), 1.225, 0);
		assertTrue(wing.isStalled());
		assertTrue(after.y() < 0.8 * before.y(), "lift collapses");
		double dragBefore = -before.dot(motion(1, 14));
		double dragAfter = -after.dot(motion(1, 26));
		assertTrue(dragAfter > 2 * dragBefore, "drag soars");
	}

	@Test
	void slenderWingsAreMoreEfficient() {
		AeroSurface slender = new AeroSurface(
				AeroSurface.Shape.fixed(Vector3.ZERO, Vector3.FORWARD, Vector3.UP, 10, 12, 0));
		AeroSurface stubby = new AeroSurface(
				AeroSurface.Shape.fixed(Vector3.ZERO, Vector3.FORWARD, Vector3.UP, 10, 2, 0));
		Vector3 motion = motion(30, 5);
		Vector3 good = slender.force(motion, 1.225, 0);
		Vector3 poor = stubby.force(motion, 1.225, 0);
		assertTrue(good.y() / -good.dot(motion) > 1.8 * poor.y() / -poor.dot(motion));
	}

	@Test
	void surfacesNeverPushInTheDirectionOfMotion() {
		Random random = new Random(7);

		for (int i = 0; i < 20_000; i++) {
			AeroSurface wing = wing(random.nextDouble() * 0.4);
			wing.setHealth(random.nextDouble());
			Vector3 motion = new Vector3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).times(30);
			Vector3 force = wing.force(motion, 1.225, (random.nextDouble() - 0.5) * 0.8);
			assertTrue(force.dot(motion) <= 1e-6, "a wing without an engine cannot add energy");
		}
	}

	@Test
	void propellersObeyMomentumTheoryAndHaveAPitchSpeed() {
		var shape = new Propeller.Shape(Vector3.ZERO, Vector3.FORWARD, 1.9, 0.8, 2, 2.5, 1, 1);
		Propeller propeller = new Propeller(shape);
		double omega = 40 * 2 * Math.PI;
		double previous = Double.POSITIVE_INFINITY;
		double best = 0;

		for (double speed = 0; speed <= 90; speed += 1) {
			propeller.setAirflow(new Vector3(0, 0, speed), 1.225);
			propeller.setOmega(omega);
			double thrust = propeller.thrust();
			double power = propeller.resistingTorque(omega) * omega;
			assertTrue(thrust < previous, "thrust fades with speed");
			previous = thrust;

			if (speed == 0) {
				double area = Math.PI * 1.9 * 1.9 / 4;
				double ideal = Math.cbrt(2 * 1.225 * area * power * power);
				assertTrue(thrust > 0.5 * ideal && thrust < ideal, "static thrust " + thrust + " of ideal " + ideal);
			} else if (thrust > 0) {
				double efficiency = thrust * speed / power;
				assertTrue(efficiency < 0.9, "efficiency " + efficiency);
				best = Math.max(best, efficiency);
			}
		}

		assertTrue(best > 0.6, "a decent propeller, got " + best);
		assertTrue(previous < 0, "beyond its pitch speed a propeller brakes");
	}

	@Test
	void rotorsHoverMoreEasilyNearTheGround() {
		var shape = TestVehicles.helicopter().rotors().getFirst();
		double[] thrust = new double[2];

		for (int i = 0; i < 2; i++) {
			Rotor rotor = new Rotor(shape);
			rotor.setOmega(44);

			for (int step = 0; step < 400; step++) {
				rotor.update(Vector3.ZERO, 1.225, Vector3.ZERO, 0.6, 0, 0, i == 0 ? 2.5 : 50, 0.0125);
			}

			thrust[i] = rotor.thrust();
		}

		assertTrue(thrust[0] > 1.05 * thrust[1] && thrust[0] < 1.4 * thrust[1], thrust[0] + " vs " + thrust[1]);
		double induced = Math.sqrt(thrust[1] / (2 * 1.225 * Math.PI * 4.5 * 4.5));
		Rotor rotor = new Rotor(shape);
		rotor.setOmega(44);

		for (int step = 0; step < 400; step++) {
			rotor.update(Vector3.ZERO, 1.225, Vector3.ZERO, 0.6, 0, 0, 50, 0.0125);
		}

		assertTrue(rotor.resistingTorque(44) * 44 > thrust[1] * induced, "hovering costs at least the ideal power");
	}
}

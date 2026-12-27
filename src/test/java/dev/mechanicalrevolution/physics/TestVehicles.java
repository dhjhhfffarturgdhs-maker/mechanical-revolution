package dev.mechanicalrevolution.physics;

import java.util.Random;

import dev.mechanicalrevolution.power.CombustionEngine;

/** Vehicles with realistic numbers, used by several tests. Positions: x left, y up, z forward. */
final class TestVehicles {
	static final double RUNWAY = 63.0;

	private TestVehicles() {
	}

	static Vector3 at(double x, double y, double z) {
		return new Vector3(x, y, z);
	}

	/** A two-seat trainer: 10 m wing span, 75 kW, about 900 kg. */
	static AircraftDesign trainer() {
		return trainer(0, 0, 1.0);
	}

	/**
	 * @param payload extra mass in kg
	 * @param payloadZ where the extra mass sits; negative is towards the tail
	 * @param power    engine power compared with the standard engine; the propeller grows with it
	 */
	static AircraftDesign trainer(double payload, double payloadZ, double power) {
		var builder = new AircraftDesign.Builder()
				.body(180, at(0, 0, 2.3), at(0.8, 0.8, 1.0))
				.body(250, at(0, 0.2, 0.2), at(1.1, 1.4, 2.0))
				.body(130, at(0, 0, -2.0), at(0.8, 0.9, 5.0))
				.body(150, at(0, 0.6, 0), at(10, 0.2, 1.5))
				.body(40, at(0, 0.3, -4.6), at(3.2, 0.2, 0.9))
				.body(15, at(0, 1.0, -4.7), at(0.1, 1.4, 0.9))
				.body(30, at(0, 0, 2.9), at(0.2, 0.2, 0.1))
				.body(45, at(0, -0.6, 0.3), at(2.2, 0.4, 0.4))
				.body(payload, at(0, 0, payloadZ), at(0.5, 0.5, 0.5))
				.drag(at(5, 4, 0.35))
				.tank(new AircraftDesign.Tank(at(0, 0.4, 0), 2.6e9, 60));

		double dihedral = Math.toRadians(3);
		double incidence = Math.toRadians(2);
		Vector3 chord = at(0, Math.sin(incidence), Math.cos(incidence));

		for (int side : new int[] {1, -1}) {
			Vector3 normal = at(-side * Math.sin(dihedral), Math.cos(dihedral), 0);

			for (int panel = 0; panel < 3; panel++) {
				double x = side * (0.83 + 1.67 * panel);
				ControlAxis control = panel == 2 ? ControlAxis.ROLL : ControlAxis.NONE;
				builder.surface(new AeroSurface.Shape(at(x, 0.6 + 0.05 * panel, 0.37), chord, normal, 2.5, 6.7, 0.25,
						control, Math.toRadians(18)));
			}
		}

		builder.surface(new AeroSurface.Shape(at(0, 0.3, -4.4), Vector3.FORWARD, Vector3.UP, 2.9, 3.5, 0,
				ControlAxis.PITCH, Math.toRadians(22)));
		builder.surface(new AeroSurface.Shape(at(0, 1.0, -4.5), Vector3.FORWARD, Vector3.LEFT, 1.4, 1.6, 0,
				ControlAxis.YAW, Math.toRadians(25)));
		builder.engine(trainerEngine(power), 0.8,
				new Propeller.Shape(at(0, 0, 2.95), Vector3.FORWARD, 1.9 * Math.pow(power, 0.2), 0.8, 2, 2.5, 1.0, 1));
		builder.wheel(new AircraftDesign.Wheel(at(0, -1.3, 1.9), 0.3, 0.03, true));
		builder.wheel(new AircraftDesign.Wheel(at(1.1, -1.3, -0.35), 0.3, 0.03, false));
		builder.wheel(new AircraftDesign.Wheel(at(-1.1, -1.3, -0.35), 0.3, 0.03, false));
		return builder.build();
	}

	static CombustionEngine.Design trainerEngine(double power) {
		return new CombustionEngine.Design(300 * power, 600, 2400, 2900, 40_000 * power, 1000 * power);
	}

	/** A light helicopter with a three-bladed main rotor and a tail rotor, about 1.1 t. */
	static AircraftDesign helicopter() {
		var engine = new CombustionEngine.Design(900, 700, 2000, 2400, 90_000, 2600);
		var main = new Rotor.Shape(Rotor.Role.MAIN, at(0, 1.8, -0.4), Vector3.UP, 4.5, 3, 0.25, 260, 0.21, 1,
				Math.toRadians(-2), Math.toRadians(14), Math.toRadians(9));
		var tail = new Rotor.Shape(Rotor.Role.TAIL, at(0.2, 0.5, -5.5), Vector3.LEFT, 0.9, 2, 0.15, 1.2, 0.957, 1,
				Math.toRadians(-14), Math.toRadians(14), 0);
		var builder = new AircraftDesign.Builder()
				.body(200, at(0, 0.8, -0.6), at(1, 0.8, 1))
				.body(300, at(0, -0.1, 0.9), at(1.4, 1.5, 1.8))
				.body(120, at(0, 0.3, -3.4), at(0.4, 0.4, 4))
				.body(150, at(0, 1.8, -0.4), at(9, 0.1, 0.4))
				.body(250, at(0, 0, -0.1), at(1.4, 1.4, 2))
				.body(20, at(0.2, 0.5, -5.5), at(0.2, 1.6, 0.2))
				.drag(at(4, 5, 1.1))
				.tank(new AircraftDesign.Tank(at(0, 0, -0.5), 2.6e9, 60))
				.engine(engine, 3, main, tail);

		for (int side : new int[] {1, -1}) {
			for (double z : new double[] {1.0, -1.6}) {
				builder.wheel(new AircraftDesign.Wheel(at(side, -1.3, z), 0.15, 0.6, false));
			}
		}

		return builder.build();
	}

	/** An airship that is a little lighter than air when empty of ballast. */
	static AircraftDesign airship(double ballast) {
		var engine = trainerEngine(0.6);
		var builder = new AircraftDesign.Builder()
				.body(500, at(0, 0, 0), at(2, 2, 6))
				.body(400, at(0, 6, 0), at(8, 8, 24))
				.body(200, at(0, 0, -2), at(1, 1, 1))
				.body(ballast, at(0, -0.8, 0), at(1, 0.2, 1))
				.drag(at(60, 60, 8))
				.tank(new AircraftDesign.Tank(at(0, 0, 0), 2.6e9, 60))
				.surface(new AeroSurface.Shape(at(0, 6, -13), Vector3.FORWARD, Vector3.LEFT, 14, 1.5, 0,
						ControlAxis.YAW, Math.toRadians(25)))
				.surface(new AeroSurface.Shape(at(0, 6, -13), Vector3.FORWARD, Vector3.UP, 14, 1.5, 0,
						ControlAxis.PITCH, Math.toRadians(25)))
				.engine(engine, 0.6, new Propeller.Shape(at(0, 0, -3), Vector3.FORWARD, 1.8, 0.7, 3, 2.5, 1.0, 1))
				.gas(new AircraftDesign.GasCell(at(0, 6, 5), 600, 1.0))
				.gas(new AircraftDesign.GasCell(at(0, 6, -5), 600, 1.0))
				.wheel(new AircraftDesign.Wheel(at(0, -1.4, 2), 0.3, 0.05, true))
				.wheel(new AircraftDesign.Wheel(at(0.8, -1.4, -2), 0.3, 0.05, false))
				.wheel(new AircraftDesign.Wheel(at(-0.8, -1.4, -2), 0.3, 0.05, false));
		return builder.build();
	}

	/** Something a creative player might nail together: random parts in random places. */
	static AircraftDesign contraption(Random random, boolean withEngines) {
		var builder = new AircraftDesign.Builder();
		int parts = 1 + random.nextInt(8);

		for (int i = 0; i < parts; i++) {
			builder.body(5 + random.nextDouble() * 400, somewhere(random, 6), at(1, 1, 1));
		}

		builder.drag(at(random.nextDouble() * 10, random.nextDouble() * 10, random.nextDouble() * 10));
		int surfaces = random.nextInt(10);

		for (int i = 0; i < surfaces; i++) {
			Vector3 forward = random.nextInt(3) == 0 ? somewhere(random, 1) : at(0, random.nextGaussian() * 0.1, 1);
			Vector3 normal = random.nextInt(3) == 0 ? Vector3.LEFT : at(random.nextGaussian() * 0.2, 1, 0);

			if (forward.cross(normal).length() < 0.1) {
				continue;
			}

			builder.surface(new AeroSurface.Shape(somewhere(random, 8), forward, normal, 0.5 + random.nextDouble() * 12,
					0.5 + random.nextDouble() * 8, random.nextDouble() * 0.3,
					ControlAxis.values()[random.nextInt(ControlAxis.values().length)], random.nextDouble() * 0.5));
		}

		if (withEngines) {
			int engines = random.nextInt(3);

			for (int i = 0; i < engines; i++) {
				builder.engine(trainerEngine(0.2 + 3 * random.nextDouble()), 0.5,
						new Propeller.Shape(somewhere(random, 6), random.nextBoolean() ? Vector3.FORWARD : Vector3.UP,
								1 + random.nextDouble() * 3, 0.4 + random.nextDouble(), 2 + random.nextInt(4),
								0.5 + random.nextDouble() * 5, 0.5 + random.nextDouble(), random.nextBoolean() ? 1 : -1));
			}

			if (random.nextInt(3) == 0) {
				builder.engine(trainerEngine(3), 2, new Rotor.Shape(Rotor.Role.MAIN, somewhere(random, 2), Vector3.UP,
						2 + random.nextDouble() * 5, 2 + random.nextInt(3), 0.25, 150, 0.15, 1, -0.03, 0.24, 0.15));
			}

			builder.tank(new AircraftDesign.Tank(somewhere(random, 2), 1.0e9, random.nextDouble() * 200));
		}

		return builder.build();
	}

	private static Vector3 somewhere(Random random, double range) {
		return at((random.nextDouble() - 0.5) * range, (random.nextDouble() - 0.5) * range,
				(random.nextDouble() - 0.5) * range);
	}
}

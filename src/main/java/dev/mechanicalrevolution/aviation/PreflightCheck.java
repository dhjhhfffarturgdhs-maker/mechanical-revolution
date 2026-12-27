package dev.mechanicalrevolution.aviation;

import java.util.ArrayList;
import java.util.List;

import dev.mechanicalrevolution.physics.AeroSurface;
import dev.mechanicalrevolution.physics.AircraftDesign;
import dev.mechanicalrevolution.physics.Atmosphere;
import dev.mechanicalrevolution.physics.ControlAxis;
import dev.mechanicalrevolution.physics.MassProperties;
import dev.mechanicalrevolution.physics.Propeller;
import dev.mechanicalrevolution.physics.Rotor;
import dev.mechanicalrevolution.physics.TrainMotion;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.physics.WheelDrive;
import dev.mechanicalrevolution.power.CombustionEngine;

/**
 * Tells the builder before take-off how the aircraft will behave: whether it is balanced, strong enough and complete. All
 * numbers come from the same design the simulation flies.
 */
public record PreflightCheck(Type type, List<Line> lines) {
	/** What the vehicle looks like. */
	public enum Type {
		UNFINISHED, AIRPLANE, HELICOPTER, AIRSHIP, CAR, BOAT, TRAIN
	}

	/** How bad a finding is. */
	public enum Level {
		INFO, GOOD, WARNING, PROBLEM
	}

	/** One finding. The key names its text, the value fills it in and may be empty. */
	public record Line(Level level, String key, String value) {
	}

	/** Whether nothing keeps the vehicle from leaving the ground. */
	public boolean isReady() {
		return lines.stream().noneMatch(line -> line.level == Level.PROBLEM);
	}

	/** The first line with a text key. Used by tests. */
	Line line(String key) {
		return lines.stream().filter(line -> line.key.equals(key)).findFirst().orElse(null);
	}

	/**
	 * Examines a vehicle.
	 *
	 * @param fuel filling of the tanks from 0 to 1
	 */
	public static PreflightCheck of(Blueprint blueprint, double fuel) {
		return new Examination(blueprint, fuel).run();
	}

	/**
	 * Examines a train.
	 *
	 * @param mass   of all cars in kg
	 * @param wagons number of cars behind and in front of the locomotive
	 * @param fuel   filling of the tanks from 0 to 1
	 */
	public static PreflightCheck ofTrain(double mass, List<CombustionEngine.Design> engines, int wagons, int tanks, double fuel) {
		List<Line> lines = new ArrayList<>();
		lines.add(new Line(Level.INFO, "mass", Long.toString(Math.round(mass))));
		lines.add(new Line(Level.INFO, "wagons", Integer.toString(wagons)));

		if (engines.isEmpty()) {
			lines.add(new Line(Level.PROBLEM, "no_engine", ""));
		} else {
			double speed = TrainMotion.topSpeed(mass, engines);
			// Rails can only climb by a whole block per block, which is as steep as the diagonal of a square.
			double reserve = TrainMotion.climb(mass, engines) / Math.sqrt(0.5);
			lines.add(new Line(speed < 8 ? Level.WARNING : Level.GOOD, "top_speed", Long.toString(Math.round(speed * 3.6))));
			lines.add(new Line(reserve < 1 ? Level.WARNING : Level.GOOD, reserve < 1 ? "too_heavy_for_slopes" : "rail_slopes",
					Long.toString(Math.round((reserve < 1 ? Math.max(0, reserve) : reserve - 1) * 100))));
		}

		if (tanks == 0) {
			lines.add(new Line(Level.PROBLEM, "no_tank", ""));
		} else {
			lines.add(new Line(fuel <= 0 ? Level.PROBLEM : fuel < 0.2 ? Level.WARNING : Level.GOOD, "fuel", Long.toString(Math.round(fuel * 100))));
		}

		return new PreflightCheck(Type.TRAIN, List.copyOf(lines));
	}

	private static final class Examination {
		private final Blueprint blueprint;
		private final AircraftDesign design;
		private final double fuel;
		private final MassProperties mass;
		private final double weight;
		private final List<Line> lines = new ArrayList<>();

		Examination(Blueprint blueprint, double fuel) {
			this.blueprint = blueprint;
			this.fuel = fuel;
			design = blueprint.design();
			mass = design.loaded(fuel);
			weight = mass.mass() * Atmosphere.GRAVITY;
		}

		private void add(Level level, String key, String value) {
			lines.add(new Line(level, key, value));
		}

		private void add(Level level, String key) {
			add(level, key, "");
		}

		private static String round(double value) {
			return Long.toString(Math.round(value));
		}

		PreflightCheck run() {
			Type type = type();
			add(Level.INFO, "mass", round(mass.mass()));

			switch (type) {
				case AIRPLANE -> checkAirplane();
				case HELICOPTER -> checkHelicopter();
				case AIRSHIP -> checkAirship();
				case CAR -> checkCar();
				case BOAT -> checkBoat();
				case UNFINISHED -> add(Level.PROBLEM, "nothing_to_fly_with");
			}

			if (type != Type.UNFINISHED) {
				checkCommon(type);
			}

			return new PreflightCheck(type, List.copyOf(lines));
		}

		private Type type() {
			if (design.isRotorcraft()) {
				return Type.HELICOPTER;
			}

			if (design.buoyancy() > 0.5 * mass.mass()) {
				return Type.AIRSHIP;
			}

			if (blueprint.count(PartKind.WING) > 0) {
				return Type.AIRPLANE;
			}

			if (blueprint.count(PartKind.DRIVE_WHEEL) > 0 && design.propellers().isEmpty()) {
				return Type.CAR;
			}

			return !design.floats().isEmpty() ? Type.BOAT : Type.UNFINISHED;
		}

		private double thrust() {
			double sum = 0;

			for (AircraftDesign.EngineMount engine : design.engines()) {
				for (int index : engine.propellers()) {
					Propeller propeller = new Propeller(design.propellers().get(index));
					propeller.setOmega(engine.design().torqueRpm() * Math.PI / 30 * propeller.gearRatio());
					sum += propeller.thrust() * Math.abs(design.propellers().get(index).axis().z());
				}
			}

			return sum;
		}

		private void checkAirplane() {
			double lift = 0;
			double slopes = 0;
			double moments = 0;
			double area = 0;
			double span = 0;

			for (AeroSurface.Shape surface : design.surfaces()) {
				if (surface.normal().y() < 0.5) {
					continue;
				}

				double slope = surface.area() * surface.liftSlope();
				slopes += slope;
				moments += slope * surface.position().z();

				if (surface.camber() > 0) {
					lift += surface.area() * surface.maxLiftCoefficient();
					area += surface.area();
					span = Math.max(span, Math.sqrt(surface.aspectRatio()));
				}
			}

			// Area divided by span; the aspect ratio is span divided by depth.
			double depth = Math.sqrt(area) / Math.max(span, 0.1);
			double margin = (mass.centre().z() - moments / slopes) / depth * 100;

			if (margin < 0) {
				add(Level.PROBLEM, "balance_tail_heavy", round(margin));
			} else if (margin < 5) {
				add(Level.WARNING, "balance_nervous", round(margin));
			} else if (margin > 60) {
				add(Level.WARNING, "balance_nose_heavy", round(margin));
			} else {
				add(Level.GOOD, "balance_good", round(margin));
			}

			double stall = Math.sqrt(2 * weight / (Atmosphere.SEA_LEVEL_DENSITY * lift));
			double ratio = thrust() / weight;
			add(stall > 34 ? Level.WARNING : Level.GOOD, "take_off_speed", round(1.2 * stall * 3.6));

			if (ratio < 0.13) {
				add(Level.PROBLEM, "thrust_too_weak", round(ratio * 100));
			} else {
				double run = Math.pow(1.2 * stall, 2) / (2 * Atmosphere.GRAVITY * (0.75 * ratio - (design.floats().isEmpty() ? 0.04 : 0.07)));
				add(ratio < 0.2 ? Level.WARNING : Level.GOOD, "take_off_run", round(run));
			}

			require(ControlAxis.PITCH, Level.PROBLEM, "no_elevator");
			require(ControlAxis.ROLL, Level.WARNING, "no_ailerons");
			require(ControlAxis.YAW, Level.WARNING, "no_rudder");
		}

		private void require(ControlAxis control, Level level, String key) {
			if (design.surfaces().stream().noneMatch(surface -> surface.control() == control)) {
				add(level, key);
			}
		}

		/** Lift in newtons that is possible with the power of the engines. */
		private double hoverLift() {
			double sum = 0;

			for (AircraftDesign.EngineMount engine : design.engines()) {
				List<Rotor.Shape> main = engine.rotors().stream().map(design.rotors()::get).filter(rotor -> rotor.role() == Rotor.Role.MAIN).toList();
				double omega = engine.design().torqueRpm() * Math.PI / 30;

				for (Rotor.Shape rotor : main) {
					double disc = Math.PI * rotor.radius() * rotor.radius();
					double power = 0.9 * engine.design().maxTorque() * omega / main.size();
					double tipSpeed = omega * rotor.gearRatio() * rotor.radius();
					double bladeDrag = Atmosphere.SEA_LEVEL_DENSITY * disc * Math.pow(tipSpeed, 3) * rotor.blades() * rotor.chord()
							/ (Math.PI * rotor.radius()) * 0.012 / 8;
					double left = Math.max(0, power - bladeDrag) / 1.15;
					sum += Math.pow(left * Math.sqrt(2 * Atmosphere.SEA_LEVEL_DENSITY * disc), 2.0 / 3);
				}
			}

			return sum;
		}

		private void checkHelicopter() {
			double ratio = hoverLift() / (weight - design.buoyancy() * Atmosphere.GRAVITY);
			long rotors = design.rotors().stream().filter(rotor -> rotor.role() == Rotor.Role.MAIN).count();
			boolean tail = design.engines().stream().flatMap(engine -> engine.rotors().stream())
					.anyMatch(index -> design.rotors().get(index).role() == Rotor.Role.TAIL);

			if (ratio < 1.05) {
				add(Level.PROBLEM, "rotor_too_weak", round(ratio * 100));
			} else {
				add(ratio < 1.25 ? Level.WARNING : Level.GOOD, "rotor_reserve", round(ratio * 100 - 100));
			}

			if (rotors % 2 == 1 && !tail) {
				add(Level.PROBLEM, "no_tail_rotor");
			}

			checkRotorPlace();
		}

		/** The rotor can only reach out a little to balance weight that does not hang below it. */
		private void checkRotorPlace() {
			List<Rotor.Shape> main = design.rotors().stream().filter(rotor -> rotor.role() == Rotor.Role.MAIN).toList();
			Vector3 middle = Vector3.ZERO;
			double from = Double.POSITIVE_INFINITY;
			double to = Double.NEGATIVE_INFINITY;
			double reach = 0;

			for (Rotor.Shape rotor : main) {
				middle = middle.plus(rotor.position(), 1.0 / main.size());
				from = Math.min(from, rotor.position().z());
				to = Math.max(to, rotor.position().z());
				reach += (rotor.position().y() - mass.centre().y() + 0.12 * rotor.radius()) * Math.tan(rotor.maxTilt()) / main.size();
			}

			double sideways = Math.abs(middle.x() - mass.centre().x()) / Math.max(reach, 0.1);
			double lengthways = Math.abs(middle.z() - mass.centre().z()) / Math.max(0.1, to - from > 2 ? 0.25 * (to - from) : reach);
			double used = Math.max(sideways, lengthways);
			double offset = Math.hypot(middle.x() - mass.centre().x(), middle.z() - mass.centre().z());
			String metres = Double.toString(Math.round(offset * 10) / 10.0);

			if (used > 0.85) {
				add(Level.PROBLEM, "rotor_off_centre", metres);
			} else {
				add(used > 0.6 ? Level.WARNING : Level.GOOD, "rotor_centred", metres);
			}
		}

		private void checkAirship() {
			double ratio = design.buoyancy() / mass.mass();
			add(Level.INFO, "gas_volume", Integer.toString(blueprint.gasVolume()));

			if (ratio < 1.02) {
				add(Level.PROBLEM, "gas_too_little", round(mass.mass() - design.buoyancy()));
			} else if (ratio * 0.2 > 1) {
				add(Level.WARNING, "gas_too_much", round(design.buoyancy() - mass.mass()));
			} else {
				add(ratio < 1.15 ? Level.WARNING : Level.GOOD, "gas_reserve", round(design.buoyancy() - mass.mass()));
			}

			Vector3 lever = design.gasCells().getFirst().position().minus(mass.centre());
			double tilt = Math.toDegrees(Math.atan2(Math.hypot(lever.x(), lever.z()), lever.y()));
			add(tilt > 25 ? Level.PROBLEM : tilt > 8 ? Level.WARNING : Level.GOOD, tilt > 8 ? "airship_leans" : "airship_level", round(tilt));

			if (design.engines().size() < 2) {
				require(ControlAxis.YAW, Level.WARNING, "no_rudder");
			}
		}

		/** Force of all engines at the wheels in newtons. */
		private double pull(double speed) {
			return design.engines().stream().filter(AircraftDesign.EngineMount::wheels).mapToDouble(engine -> WheelDrive.force(engine.design(), speed)).sum();
		}

		private void checkCar() {
			double wheels = design.wheels().size();
			double driven = design.wheels().stream().filter(AircraftDesign.Wheel::driven).count();

			if (!design.engines().isEmpty()) {
				double speed = 0;

				while (speed < WheelDrive.TOP_SPEED && pull(speed) > 0.03 * weight
						+ 0.5 * Atmosphere.SEA_LEVEL_DENSITY * design.hull().dragArea().z() * speed * speed) {
					speed += 0.5;
				}

				double climb = Math.min(pull(0) / weight, 0.85 * driven / wheels) - 0.03;
				add(speed < 6 ? Level.WARNING : Level.GOOD, "top_speed", round(speed * 3.6));
				add(climb < 0.1 ? Level.PROBLEM : climb < 0.5 ? Level.WARNING : Level.GOOD, "climb", round(Math.max(0, climb) * 100));
			}

			double lowestWheel = design.wheels().stream().mapToDouble(wheel -> wheel.position().y()).min().orElse(0);

			if (design.hull().min().y() - lowestWheel < 0.9) {
				add(Level.WARNING, "low_clearance");
			}

			if (design.wheels().stream().noneMatch(AircraftDesign.Wheel::steered)) {
				add(Level.WARNING, "no_steering");
			}
		}

		private void checkBoat() {
			double ratio = thrust() / weight;

			if (!design.engines().isEmpty()) {
				add(ratio < 0.03 ? Level.PROBLEM : ratio < 0.08 ? Level.WARNING : Level.GOOD, ratio < 0.03 ? "thrust_too_weak" : "boat_thrust",
						round(ratio * 100));
			}
		}

		/** Whether the vehicle stands on its wheels or tips over as soon as it is on its own. */
		private void checkStand() {
			List<Vector3> feet = new ArrayList<>(design.floats());
			design.wheels().forEach(wheel -> feet.add(wheel.position()));

			if (feet.isEmpty()) {
				add(Level.WARNING, "no_landing_gear");
				return;
			}

			// Standing safely means that no line through the balance point has all wheels on one side.
			for (int degrees = 0; degrees < 360; degrees += 10) {
				double x = Math.cos(Math.toRadians(degrees));
				double z = Math.sin(Math.toRadians(degrees));
				double furthest = feet.stream().mapToDouble(foot -> (foot.x() - mass.centre().x()) * x + (foot.z() - mass.centre().z()) * z).max()
						.orElse(0);

				if (furthest < 0.05) {
					add(Level.WARNING, "tips_over");
					return;
				}
			}
		}

		private void checkCommon(Type type) {
			if (design.engines().isEmpty()) {
				add(type == Type.AIRSHIP ? Level.WARNING : Level.PROBLEM, "no_engine");
			}

			if (!blueprint.idleEngines().isEmpty()) {
				add(Level.WARNING, "idle_engines", Integer.toString(blueprint.idleEngines().size()));
			}

			if (!blueprint.idleBlades().isEmpty()) {
				add(Level.WARNING, "idle_blades", Integer.toString(blueprint.idleBlades().size()));
			}

			if (blueprint.misaligned() > 0) {
				add(Level.WARNING, "misaligned", Long.toString(blueprint.misaligned()));
			}

			if (type == Type.AIRPLANE && Math.abs(mass.centre().x()) > 0.25) {
				add(Level.WARNING, "lopsided");
			}

			checkStand();

			if (design.tank().capacity() <= 0) {
				add(design.engines().isEmpty() ? Level.INFO : Level.PROBLEM, "no_tank");
			} else {
				add(fuel <= 0 ? Level.PROBLEM : fuel < 0.15 ? Level.WARNING : Level.GOOD, "fuel", round(fuel * 100));
			}
		}
	}
}

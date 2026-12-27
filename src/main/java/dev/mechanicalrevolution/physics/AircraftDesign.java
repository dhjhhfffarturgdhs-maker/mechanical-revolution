package dev.mechanicalrevolution.physics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.mechanicalrevolution.power.CombustionEngine;

/**
 * Everything the simulation has to know about a vehicle. The game builds this once from the blocks when a vehicle
 * is assembled; positions are in blocks relative to any fixed point of the structure.
 *
 * @param structure  mass of the empty vehicle including crew
 * @param surfaces   wings, tail surfaces and rudders
 * @param propellers propellers
 * @param rotors     helicopter rotors
 * @param engines    engines and what they drive
 * @param wheels     landing gear
 * @param floats     lowest points of the pontoons
 * @param gasCells   lifting gas
 * @param tank       fuel tank
 * @param hull       outer shape
 */
public record AircraftDesign(MassProperties structure, List<AeroSurface.Shape> surfaces,
		List<Propeller.Shape> propellers, List<Rotor.Shape> rotors, List<EngineMount> engines, List<Wheel> wheels,
		List<Vector3> floats, List<GasCell> gasCells, Tank tank, Hull hull) {
	/**
	 * An engine and the indices of the propellers and rotors it turns.
	 *
	 * @param inertia moment of inertia of the moving engine parts in kg·m²
	 * @param wheels  whether it drives the wheels
	 */
	public record EngineMount(CombustionEngine.Design design, double inertia, List<Integer> propellers,
			List<Integer> rotors, boolean wheels) {
	}

	/**
	 * A wheel or skid.
	 *
	 * @param position lowest point when the suspension is fully extended
	 * @param travel   how far the suspension can move in blocks
	 * @param rolling  rolling resistance; about 0.03 for wheels, 0.6 for skids
	 * @param steered  whether it follows the pedals
	 * @param radius   how far the tyre reaches ahead, so that it climbs steps; 0 for small wheels that just bump into them
	 * @param driven   whether engines for wheels can turn it
	 */
	public record Wheel(Vector3 position, double travel, double rolling, boolean steered, double radius, boolean driven) {
		/** A simple wheel or skid. */
		public Wheel(Vector3 position, double travel, double rolling, boolean steered) {
			this(position, travel, rolling, steered, 0.0, false);
		}
	}

	/**
	 * A cell of an airship.
	 *
	 * @param volume       volume in m³
	 * @param liftPerCubic lift in kg per m³ at sea level
	 */
	public record GasCell(Vector3 position, double volume, double liftPerCubic) {
	}

	/**
	 * @param capacity energy in joules a full tank holds
	 * @param fuelMass mass in kg of a full load of fuel
	 */
	public record Tank(Vector3 position, double capacity, double fuelMass) {
		public static final Tank NONE = new Tank(Vector3.ZERO, 0, 0);
	}

	/**
	 * @param min      lowest corner of the bounding box
	 * @param max      highest corner of the bounding box
	 * @param dragArea air resistance as drag coefficient times area in m², seen from the side, from above and from
	 *                 the front
	 * @param contacts outermost points of the structure, which touch the ground first in a crash
	 */
	public record Hull(Vector3 min, Vector3 max, Vector3 dragArea, List<Vector3> contacts) {
		public Hull {
			contacts = List.copyOf(contacts);
		}

		Vector3 centre() {
			return min.plus(max).times(0.5);
		}

		Vector3 halfSize() {
			return max.minus(min).times(0.5);
		}
	}

	public AircraftDesign {
		surfaces = List.copyOf(surfaces);
		propellers = List.copyOf(propellers);
		rotors = List.copyOf(rotors);
		engines = List.copyOf(engines);
		wheels = List.copyOf(wheels);
		floats = List.copyOf(floats);
		gasCells = List.copyOf(gasCells);
	}

	public boolean isRotorcraft() {
		return rotors.stream().anyMatch(rotor -> rotor.role() == Rotor.Role.MAIN);
	}

	/** Whether gas carries it. A helicopter with a balloon is flown like a helicopter. */
	public boolean isAirship() {
		return !gasCells.isEmpty() && !isRotorcraft();
	}

	/** Whether it drives on wheels and has nothing to fly or swim with. */
	public boolean isGroundVehicle() {
		return engines.stream().anyMatch(EngineMount::wheels) && propellers.isEmpty() && rotors.isEmpty() && gasCells.isEmpty();
	}

	/** Mass in kg that the gas can carry at sea level. */
	public double buoyancy() {
		return gasCells.stream().mapToDouble(cell -> cell.volume() * cell.liftPerCubic()).sum();
	}

	/** Mass and balance with the given amount of fuel, from 0 (empty) to 1 (full). */
	public MassProperties loaded(double fuel) {
		double fuelMass = tank.fuelMass() * Math.clamp(fuel, 0.0, 1.0);

		if (fuelMass <= 0.0) {
			return structure;
		}

		double total = structure.mass() + fuelMass;
		Vector3 centre = structure.centre().times(structure.mass()).plus(tank.position(), fuelMass).times(1.0 / total);
		Matrix3 inertia = structure.inertia()
				.plus(Matrix3.pointInertia(structure.mass(), structure.centre().minus(centre)))
				.plus(Matrix3.pointInertia(fuelMass, tank.position().minus(centre)));
		return new MassProperties(total, centre, inertia);
	}

	/** Collects parts in any order. */
	public static final class Builder {
		private final MassProperties.Builder mass = new MassProperties.Builder();
		private final List<AeroSurface.Shape> surfaces = new ArrayList<>();
		private final List<Propeller.Shape> propellers = new ArrayList<>();
		private final List<Rotor.Shape> rotors = new ArrayList<>();
		private final List<EngineMount> engines = new ArrayList<>();
		private final List<Wheel> wheels = new ArrayList<>();
		private final List<Vector3> floats = new ArrayList<>();
		private final List<GasCell> gasCells = new ArrayList<>();
		private final List<Vector3> corners = new ArrayList<>();
		private Tank tank = Tank.NONE;
		private Vector3 dragArea = Vector3.ZERO;

		/** Adds a part that is not a part of the hull, because it gives way when it touches the ground. */
		public Builder softBody(double partMass, Vector3 position, Vector3 size) {
			mass.add(partMass, position, size);
			return this;
		}

		/** Adds a solid part. */
		public Builder body(double partMass, Vector3 position, Vector3 size) {
			mass.add(partMass, position, size);

			for (int corner = 0; corner < 8; corner++) {
				corners.add(position.plus(new Vector3(
						((corner & 1) - 0.5) * size.x(),
						((corner >> 1 & 1) - 0.5) * size.y(),
						((corner >> 2 & 1) - 0.5) * size.z())));
			}

			return this;
		}

		public Builder drag(Vector3 area) {
			dragArea = dragArea.plus(area);
			return this;
		}

		public Builder surface(AeroSurface.Shape surface) {
			surfaces.add(surface);
			return this;
		}

		/** Adds an engine that turns the given propellers. */
		public Builder engine(CombustionEngine.Design design, double inertia, Propeller.Shape... turned) {
			return propellerEngine(design, inertia, List.of(turned));
		}

		/** Adds an engine that turns the given propellers. */
		public Builder propellerEngine(CombustionEngine.Design design, double inertia, List<Propeller.Shape> turned) {
			List<Integer> indices = new ArrayList<>();

			for (Propeller.Shape propeller : turned) {
				indices.add(propellers.size());
				propellers.add(propeller);
			}

			engines.add(new EngineMount(design, inertia, indices, List.of(), false));
			return this;
		}

		/** Adds an engine that turns the given helicopter rotors. */
		public Builder engine(CombustionEngine.Design design, double inertia, Rotor.Shape... turned) {
			return rotorEngine(design, inertia, List.of(turned));
		}

		/** Adds an engine that turns the given helicopter rotors. */
		public Builder rotorEngine(CombustionEngine.Design design, double inertia, List<Rotor.Shape> turned) {
			List<Integer> indices = new ArrayList<>();

			for (Rotor.Shape rotor : turned) {
				indices.add(rotors.size());
				rotors.add(rotor);
			}

			engines.add(new EngineMount(design, inertia, List.of(), indices, false));
			return this;
		}

		/** Adds an engine that turns all driven wheels. */
		public Builder wheelEngine(CombustionEngine.Design design, double inertia) {
			engines.add(new EngineMount(design, inertia, List.of(), List.of(), true));
			return this;
		}

		public Builder wheel(Wheel wheel) {
			wheels.add(wheel);
			return this;
		}

		/** Adds a pontoon by its lowest point. */
		public Builder floatAt(Vector3 bottom) {
			floats.add(bottom);
			return this;
		}

		public Builder gas(GasCell cell) {
			gasCells.add(cell);
			return this;
		}

		public Builder tank(Tank value) {
			tank = value;
			return this;
		}

		public AircraftDesign build() {
			return new AircraftDesign(mass.build(), surfaces, propellers, rotors, engines, wheels, floats, gasCells, tank, hull());
		}

		/** Keeps only the corners that stick out furthest in one of 26 directions. */
		private Hull hull() {
			Set<Vector3> contacts = new LinkedHashSet<>();

			for (int direction = 0; direction < 27; direction++) {
				Vector3 towards = new Vector3(direction % 3 - 1, direction / 3 % 3 - 1, direction / 9 - 1);

				if (!towards.equals(Vector3.ZERO)) {
					contacts.add(outermost(towards));
				}
			}

			Vector3 min = new Vector3(outermost(Vector3.LEFT.negated()).x(), outermost(Vector3.UP.negated()).y(),
					outermost(Vector3.FORWARD.negated()).z());
			Vector3 max = new Vector3(outermost(Vector3.LEFT).x(), outermost(Vector3.UP).y(),
					outermost(Vector3.FORWARD).z());
			return new Hull(min, max, dragArea, List.copyOf(contacts));
		}

		private Vector3 outermost(Vector3 direction) {
			return Collections.max(corners, Comparator.comparingDouble(corner -> corner.dot(direction)));
		}
	}
}

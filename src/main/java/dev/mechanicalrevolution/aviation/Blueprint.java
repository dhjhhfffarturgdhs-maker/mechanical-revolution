package dev.mechanicalrevolution.aviation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import dev.mechanicalrevolution.physics.AeroSurface;
import dev.mechanicalrevolution.physics.AircraftDesign;
import dev.mechanicalrevolution.physics.Atmosphere;
import dev.mechanicalrevolution.physics.ControlAxis;
import dev.mechanicalrevolution.physics.Propeller;
import dev.mechanicalrevolution.physics.Rotor;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.power.CombustionEngine;

/**
 * Turns the blocks of an aircraft into something the flight simulation understands.
 *
 * <p>Everything follows from where the blocks are: neighbouring wing blocks become one wing with its real span and depth,
 * engines drive the propellers in line with them, and the space inside a closed envelope is filled with gas. Positions are
 * in blocks from the middle of the cockpit, x to the left, y up and z forward.
 */
public final class Blueprint {
	/** Mass in kg one cubic metre of lifting gas carries. */
	public static final double GAS_LIFT = 8.0;
	/** Energy in joules of one bucket of aircraft fuel, already multiplied with the shortened range of the simulation. */
	public static final double ENERGY_PER_BUCKET = 3.75e8;
	public static final int BUCKETS_PER_TANK = 4;
	private static final double FUEL_MASS_PER_TANK = 35;
	private static final double RATED_RPM = 2400;
	private static final double MAX_TIP_SPEED = 270;
	/** More than real helicopters have, because blocks cannot be shifted by a few centimetres to balance the machine. */
	private static final double MAX_ROTOR_TILT = 18;
	/** Largest number of blocks between an engine and what it turns. */
	private static final int SHAFT_LENGTH = 8;
	/** Driven wheels feel steps this far ahead. That is more than their real size, which makes climbing gentle. */
	private static final double CLIMBING_RADIUS = 1.2;

	/** Place of a block. */
	public record Cell(int x, int y, int z) {
		Cell plus(int dx, int dy, int dz) {
			return new Cell(x + dx, y + dy, z + dz);
		}

		Vector3 centre() {
			return new Vector3(x, y, z);
		}
	}

	/**
	 * A block of the aircraft.
	 *
	 * @param front direction the block points to
	 * @param mass  mass in kg
	 */
	public record Component(PartKind kind, Cell cell, Cell front, double mass) {
		public Component {
			Objects.requireNonNull(kind, "kind");
		}

		public static Component of(PartKind kind, Cell cell, Cell front) {
			return new Component(kind, cell, front, kind.mass());
		}
	}

	/** An engine or several engines in one line together with everything they turn. */
	public record Drive(List<Component> engines, List<Component> turned) {
	}

	private final Map<Cell, Component> parts = new LinkedHashMap<>();
	private final List<Drive> drives = new ArrayList<>();
	private final Set<Component> idleEngines = new HashSet<>();
	private final Set<Component> idleBlades = new HashSet<>();
	private int gasVolume;
	private AircraftDesign design;

	public Blueprint(List<Component> components) {
		components.forEach(component -> parts.put(component.cell, component));
	}

	public Map<Cell, Component> parts() {
		return parts;
	}

	public long count(PartKind kind) {
		return parts.values().stream().filter(part -> part.kind == kind).count();
	}

	public List<Drive> drives() {
		return drives;
	}

	/** Engines that turn nothing. */
	public Set<Component> idleEngines() {
		return idleEngines;
	}

	/** Propellers and rotors without an engine. */
	public Set<Component> idleBlades() {
		return idleBlades;
	}

	/** Volume of the envelope in m³. */
	public int gasVolume() {
		return gasVolume;
	}

	/** Control surfaces and wheels that do not look forward. */
	public long misaligned() {
		return parts.values().stream().filter(part -> !part.kind.isAligned(part.front)).count();
	}

	/** Whether a driven wheel follows the steering. */
	public boolean isSteered(Component wheel) {
		List<Integer> rows = parts.values().stream().filter(part -> part.kind == PartKind.DRIVE_WHEEL).map(part -> part.cell.z).sorted().toList();
		return wheel.kind == PartKind.DRIVE_WHEEL && wheel.cell.z == rows.getLast() && !rows.getFirst().equals(rows.getLast());
	}

	/** The aircraft as the simulation sees it. */
	public AircraftDesign design() {
		if (design == null) {
			design = build();
		}

		return design;
	}

	private AircraftDesign build() {
		AircraftDesign.Builder builder = new AircraftDesign.Builder();
		Vector3 size = new Vector3(1, 1, 1);

		for (Component part : parts.values()) {
			if (part.kind == PartKind.DRIVE_WHEEL) {
				builder.softBody(part.mass, part.cell.centre(), size);
			} else {
				builder.body(part.mass, part.cell.centre(), size);
			}
		}

		builder.drag(dragArea());
		addWings(builder);
		addFins(builder);
		addDrives(builder);
		addWheels(builder);
		addTanks(builder);
		addGas(builder);
		return builder.build();
	}

	/** Looks at the aircraft from three sides and adds up the resistance of all blocks that can be seen. */
	private Vector3 dragArea() {
		Map<Cell, Double> side = new HashMap<>();
		Map<Cell, Double> top = new HashMap<>();
		Map<Cell, Double> front = new HashMap<>();

		for (Component part : parts.values()) {
			Cell cell = part.cell;
			side.merge(new Cell(0, cell.y, cell.z), part.kind.sideDrag(), Math::max);
			top.merge(new Cell(cell.x, 0, cell.z), part.kind.sideDrag(), Math::max);
			front.merge(new Cell(cell.x, cell.y, 0), part.kind.frontDrag(), Math::max);
		}

		return new Vector3(sum(side), sum(top), sum(front));
	}

	private static double sum(Map<Cell, Double> areas) {
		return areas.values().stream().mapToDouble(Double::doubleValue).sum();
	}

	/** A row of blocks from the leading to the trailing edge. */
	private record Strip(int across, int level, int front, List<Component> parts) {
		int back() {
			return front - parts.size() + 1;
		}

		double share(PartKind... kinds) {
			return parts.stream().filter(part -> List.of(kinds).contains(part.kind)).count() / (double) parts.size();
		}

		boolean overlaps(Strip other) {
			return front >= other.back() && other.front >= back();
		}

		boolean isLike(Strip other) {
			return front == other.front && parts.stream().map(Component::kind).toList().equals(other.parts.stream().map(Component::kind).toList());
		}
	}

	/** Strips in the order of their place across the aircraft, grouped into connected planes. */
	private List<List<Strip>> planes(boolean vertical) {
		Map<Integer, Map<Integer, TreeMap<Integer, Component>>> rows = new TreeMap<>();

		for (Component part : parts.values()) {
			if (vertical ? part.kind.isVerticalSurface() : part.kind.isHorizontalSurface()) {
				Cell cell = part.cell;
				rows.computeIfAbsent(vertical ? cell.x : cell.y, key -> new TreeMap<>())
						.computeIfAbsent(vertical ? cell.y : cell.x, key -> new TreeMap<>(Comparator.reverseOrder())).put(cell.z, part);
			}
		}

		List<List<Strip>> planes = new ArrayList<>();
		rows.forEach((level, columns) -> {
			List<List<Strip>> found = new ArrayList<>();
			columns.forEach((across, column) -> {
				List<Component> run = new ArrayList<>();

				for (Component part : column.values()) {
					if (!run.isEmpty() && run.getLast().cell.z != part.cell.z + 1) {
						sortIn(found, new Strip(across, level, run.getFirst().cell.z, List.copyOf(run)));
						run.clear();
					}

					run.add(part);
				}

				sortIn(found, new Strip(across, level, run.getFirst().cell.z, List.copyOf(run)));
			});
			planes.addAll(found);
		});
		return planes;
	}

	private static void sortIn(List<List<Strip>> planes, Strip strip) {
		List<Strip> joined = new ArrayList<>();

		for (List<Strip> plane : List.copyOf(planes)) {
			if (plane.stream().anyMatch(strip::overlaps)) {
				planes.remove(plane);
				joined.addAll(plane);
			}
		}

		joined.add(strip);
		planes.add(joined);
	}

	private static double aspectRatio(List<Strip> plane) {
		int from = plane.stream().mapToInt(Strip::across).min().orElse(0);
		int to = plane.stream().mapToInt(Strip::across).max().orElse(0);
		double span = to - from + 1;
		return span * span / area(plane);
	}

	private static double area(List<Strip> plane) {
		return plane.stream().mapToInt(strip -> strip.parts.size()).sum();
	}

	private void addWings(AircraftDesign.Builder builder) {
		for (List<Strip> plane : planes(false)) {
			double aspectRatio = aspectRatio(plane);
			plane.sort(Comparator.comparingInt(Strip::across));

			for (int i = 0; i < plane.size(); i++) {
				Strip strip = plane.get(i);
				double across = strip.across;
				double width = 1;

				// Two equal strips side by side fly like one that is twice as wide.
				if (i + 1 < plane.size() && plane.get(i + 1).across == strip.across + 1 && plane.get(i + 1).isLike(strip)
						&& Math.signum(strip.across) == Math.signum(strip.across + 1)) {
					across += 0.5;
					width = 2;
					i++;
				}

				addWing(builder, strip, across, width, aspectRatio);
			}
		}
	}

	private static void addWing(AircraftDesign.Builder builder, Strip strip, double across, double width, double aspectRatio) {
		double curved = strip.share(PartKind.WING, PartKind.AILERON);
		double elevator = strip.share(PartKind.ELEVATOR);
		double aileron = strip.share(PartKind.AILERON);
		ControlAxis control = elevator > 0 ? ControlAxis.PITCH : aileron > 0 ? ControlAxis.ROLL : ControlAxis.NONE;
		double deflection = Math.toRadians(elevator > 0 ? 25 : 20) * Math.sqrt(elevator > 0 ? elevator : aileron);
		double incidence = Math.toRadians(2) * curved;
		double dihedral = Math.toRadians(3) * curved * Math.signum(across);
		builder.surface(new AeroSurface.Shape(new Vector3(across, strip.level, quarterChord(strip)),
				new Vector3(0, Math.sin(incidence), Math.cos(incidence)), new Vector3(-Math.sin(dihedral), Math.cos(dihedral), 0),
				width * strip.parts.size(), aspectRatio, 0.25 * curved, control, deflection));
	}

	/** Lift acts a quarter of the way back from the leading edge. */
	private static double quarterChord(Strip strip) {
		return strip.front + 0.5 - 0.25 * strip.parts.size();
	}

	private void addFins(AircraftDesign.Builder builder) {
		for (List<Strip> plane : planes(true)) {
			// The tail boom below keeps the air from slipping around the lower end.
			double aspectRatio = 1.5 * aspectRatio(plane);

			for (Strip strip : plane) {
				double rudder = strip.share(PartKind.RUDDER);
				builder.surface(new AeroSurface.Shape(new Vector3(strip.level, strip.across, quarterChord(strip)), Vector3.FORWARD,
						Vector3.LEFT, strip.parts.size(), aspectRatio, 0, rudder > 0 ? ControlAxis.YAW : ControlAxis.NONE,
						Math.toRadians(25) * Math.sqrt(rudder)));
			}
		}
	}

	/** The first engines found from a hub along its axis, without any gap in between. */
	private List<Component> enginesBehind(Component hub, int dx, int dy, int dz) {
		List<Component> result = new ArrayList<>();

		for (int distance = 1; distance <= SHAFT_LENGTH; distance++) {
			Component part = parts.get(hub.cell.plus(dx * distance, dy * distance, dz * distance));

			if (part == null || !part.kind.isEngine() && !result.isEmpty()) {
				break;
			}

			if (part.kind.isEngine()) {
				result.add(part);
			}
		}

		return result;
	}

	private List<Component> enginesOf(Component hub) {
		if (hub.kind.isMainRotor()) {
			return enginesBehind(hub, 0, -1, 0);
		}

		int dx = Math.abs(hub.front.x);
		int dy = Math.abs(hub.front.y);
		int dz = Math.abs(hub.front.z);
		List<Component> behind = enginesBehind(hub, -dx, -dy, -dz);
		return behind.isEmpty() ? enginesBehind(hub, dx, dy, dz) : behind;
	}

	private void addDrives(AircraftDesign.Builder builder) {
		List<Component> tailRotors = new ArrayList<>();
		Set<Component> free = new HashSet<>();

		for (Component part : parts.values()) {
			if (part.kind.isEngine()) {
				free.add(part);
			} else if (part.kind == PartKind.TAIL_ROTOR) {
				tailRotors.add(part);
			}
		}

		idleBlades.addAll(tailRotors);
		// Helicopter rotors come first, propellers take what is left.
		connect(free, true);
		connect(free, false);
		driveWheels(free);
		idleEngines.addAll(free);

		for (Component tail : tailRotors) {
			// A long shaft through the tail boom, so the engine of the main rotor turns the tail rotor as well.
			drives.stream().filter(drive -> drive.turned.getFirst().kind.isMainRotor())
					.min(Comparator.comparingDouble(drive -> drive.turned.getFirst().cell.centre().minus(tail.cell.centre()).length()))
					.ifPresent(drive -> {
						drive.turned.add(tail);
						idleBlades.remove(tail);
					});
		}

		int mainRotors = 0;

		for (Drive drive : drives) {
			CombustionEngine.Design engine = engineDesign(drive.engines);
			double inertia = 0.8 * drive.engines.size();

			if (drive.turned.getFirst().kind == PartKind.DRIVE_WHEEL) {
				builder.wheelEngine(engine, inertia);
			} else if (drive.turned.getFirst().kind.isMainRotor()) {
				List<Rotor.Shape> shapes = new ArrayList<>();

				for (Component rotor : drive.turned) {
					// Neighbouring rotors turn against each other, which makes a tail rotor unnecessary.
					shapes.add(rotor.kind.isMainRotor() ? mainRotor(rotor, mainRotors++ % 2 == 0 ? 1 : -1) : tailRotor(rotor));
				}

				builder.rotorEngine(engine, 2 * inertia, shapes);
			} else {
				double torque = engine.maxTorque() / drive.turned.size();
				builder.propellerEngine(engine, inertia, drive.turned.stream().map(hub -> propeller(hub, torque)).toList());
			}
		}
	}

	private void connect(Set<Component> free, boolean rotors) {
		for (Component hub : parts.values()) {
			if (rotors ? !hub.kind.isMainRotor() : !hub.kind.isPropeller()) {
				continue;
			}

			List<Component> engines = enginesOf(hub);
			List<Component> unused = engines.stream().filter(free::contains).toList();

			if (!unused.isEmpty()) {
				List<Component> turned = new ArrayList<>();
				turned.add(hub);
				drives.add(new Drive(unused, turned));
				unused.forEach(free::remove);
				continue;
			}

			// An engine between two propellers turns both.
			Drive shared = drives.stream().filter(drive -> drive.turned.getFirst().kind.isMainRotor() == rotors
					&& engines.stream().anyMatch(drive.engines::contains)).findFirst().orElse(null);

			if (shared != null) {
				shared.turned.add(hub);
			} else {
				idleBlades.add(hub);
			}
		}
	}

	/** Lets all engines of a vehicle without propellers and rotors turn all its wheels together. */
	private void driveWheels(Set<Component> free) {
		List<Component> wheels = parts.values().stream().filter(part -> part.kind == PartKind.DRIVE_WHEEL).toList();

		if (drives.isEmpty() && !wheels.isEmpty() && !free.isEmpty()) {
			drives.add(new Drive(parts.values().stream().filter(free::contains).toList(), wheels));
			free.clear();
		}
	}

	/** A single engine of a kind, as trains use it. */
	public static CombustionEngine.Design engine(PartKind kind) {
		return engineDesign(List.of(Component.of(kind, new Cell(0, 0, 0), new Cell(0, 0, 1))));
	}

	private static CombustionEngine.Design engineDesign(List<Component> engines) {
		double torque = 0;
		double heatMass = 0;
		double cooling = 0;

		for (Component engine : engines) {
			boolean turbine = engine.kind == PartKind.TURBINE_ENGINE;
			torque += turbine ? 900 : 300;
			heatMass += turbine ? 90_000 : 40_000;
			cooling += turbine ? 2_900 : 1_000;
		}

		return new CombustionEngine.Design(torque, 600, RATED_RPM, 2900, heatMass, cooling);
	}

	/** Direction of the thrust: always forward or up, whichever way the player has put the block. */
	private static Vector3 thrustAxis(Component hub) {
		return hub.front.x != 0 ? new Vector3(hub.front.x, 0, 0) : new Vector3(0, Math.abs(hub.front.y), Math.abs(hub.front.z));
	}

	/** Each hub contains a gear that lets the propeller take up the whole power of the engine at its best speed. */
	private static Propeller.Shape propeller(Component hub, double torque) {
		boolean large = hub.kind == PartKind.LARGE_PROPELLER;
		double diameter = large ? 2.9 : 1.9;
		double pitch = large ? 1.0 : 0.8;
		int blades = large ? 3 : 2;
		double powerCoefficient = 0.045 * Math.pow(pitch / 0.8, 1.4) * Math.pow(blades / 2.0, 0.8);
		double power = torque * RATED_RPM * Math.PI / 30;
		double turns = Math.cbrt(power / (Atmosphere.SEA_LEVEL_DENSITY * Math.pow(diameter, 5) * powerCoefficient));
		double fastest = MAX_TIP_SPEED / (Math.PI * diameter);
		return new Propeller.Shape(hub.cell.centre(), thrustAxis(hub), diameter, pitch, blades, large ? 12 : 2.5,
				Math.min(turns, fastest) * 60 / RATED_RPM, hub.cell.x < 0 ? -1 : 1);
	}

	/** Radius of the blades in blocks. */
	public static double rotorRadius(PartKind kind) {
		return kind == PartKind.LARGE_MAIN_ROTOR ? 6.5 : kind == PartKind.MAIN_ROTOR ? 4.5 : 0.95;
	}

	private static Rotor.Shape mainRotor(Component hub, int spin) {
		boolean large = hub.kind == PartKind.LARGE_MAIN_ROTOR;
		return new Rotor.Shape(Rotor.Role.MAIN, hub.cell.centre(), Vector3.UP, rotorRadius(hub.kind), large ? 4 : 3, large ? 0.35 : 0.25,
				large ? 1300 : 260, large ? 0.125 : 0.18, spin, Math.toRadians(-2), Math.toRadians(14), Math.toRadians(MAX_ROTOR_TILT));
	}

	private static Rotor.Shape tailRotor(Component hub) {
		Vector3 axis = hub.front.x < 0 ? Vector3.LEFT.negated() : Vector3.LEFT;
		return new Rotor.Shape(Rotor.Role.TAIL, hub.cell.centre(), axis, 0.95, 2, 0.17, 1.2, 0.82, 1, Math.toRadians(-14), Math.toRadians(14), 0);
	}

	private void addWheels(AircraftDesign.Builder builder) {
		List<Component> wheels = parts.values().stream().filter(part -> part.kind == PartKind.LANDING_GEAR).toList();
		boolean middle = wheels.stream().anyMatch(wheel -> wheel.cell.x == 0);
		int foremost = wheels.stream().mapToInt(wheel -> wheel.cell.z).max().orElse(0);

		for (Component part : parts.values()) {
			// The spring gives way a little, so that the vehicle rests exactly where it was built.
			Vector3 bottom = part.cell.centre().plus(new Vector3(0, -0.5, 0));

			switch (part.kind) {
				case LANDING_GEAR -> {
					boolean steered = middle ? part.cell.x == 0 : part.cell.z == foremost;
					builder.wheel(new AircraftDesign.Wheel(bottom.minus(new Vector3(0, 0.09, 0)), 0.3, 0.03, steered));
				}
				case LANDING_SKID -> builder.wheel(new AircraftDesign.Wheel(bottom.minus(new Vector3(0, 0.045, 0)), 0.15, 0.6, false));
				case DRIVE_WHEEL -> builder.wheel(new AircraftDesign.Wheel(bottom.minus(new Vector3(0, 0.12, 0)), 0.4, 0.03,
						isSteered(part), CLIMBING_RADIUS, true));
				case PONTOON -> builder.floatAt(bottom);
				default -> {
				}
			}
		}
	}

	private void addTanks(AircraftDesign.Builder builder) {
		List<Component> tanks = parts.values().stream().filter(part -> part.kind == PartKind.FUEL_TANK).toList();

		if (!tanks.isEmpty()) {
			Vector3 middle = Vector3.ZERO;

			for (Component tank : tanks) {
				middle = middle.plus(tank.cell.centre(), 1.0 / tanks.size());
			}

			builder.tank(new AircraftDesign.Tank(middle, tanks.size() * BUCKETS_PER_TANK * ENERGY_PER_BUCKET, tanks.size() * FUEL_MASS_PER_TANK));
		}
	}

	/** Fills the envelope. A hole anywhere lets the gas of that chamber escape. */
	private void addGas(AircraftDesign.Builder builder) {
		Set<Cell> envelope = new HashSet<>();
		int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
		int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

		for (Component part : parts.values()) {
			if (part.kind == PartKind.ENVELOPE) {
				envelope.add(part.cell);
				int[] place = {part.cell.x, part.cell.y, part.cell.z};

				for (int axis = 0; axis < 3; axis++) {
					min[axis] = Math.min(min[axis], place[axis] - 1);
					max[axis] = Math.max(max[axis], place[axis] + 1);
				}
			}
		}

		if (envelope.isEmpty()) {
			return;
		}

		Set<Cell> outside = new HashSet<>();
		Deque<Cell> open = new ArrayDeque<>();
		Cell corner = new Cell(min[0], min[1], min[2]);
		outside.add(corner);
		open.add(corner);

		while (!open.isEmpty()) {
			Cell cell = open.removeFirst();

			for (Cell next : List.of(cell.plus(1, 0, 0), cell.plus(-1, 0, 0), cell.plus(0, 1, 0), cell.plus(0, -1, 0), cell.plus(0, 0, 1),
					cell.plus(0, 0, -1))) {
				if (next.x >= min[0] && next.x <= max[0] && next.y >= min[1] && next.y <= max[1] && next.z >= min[2] && next.z <= max[2]
						&& !envelope.contains(next) && outside.add(next)) {
					open.addLast(next);
				}
			}
		}

		Vector3 middle = Vector3.ZERO;

		for (int x = min[0]; x <= max[0]; x++) {
			for (int y = min[1]; y <= max[1]; y++) {
				for (int z = min[2]; z <= max[2]; z++) {
					Cell cell = new Cell(x, y, z);

					if (!outside.contains(cell) && (envelope.contains(cell) || !parts.containsKey(cell))) {
						gasVolume++;
						middle = middle.plus(cell.centre());
					}
				}
			}
		}

		builder.gas(new AircraftDesign.GasCell(middle.times(1.0 / gasVolume), gasVolume, GAS_LIFT));
	}
}

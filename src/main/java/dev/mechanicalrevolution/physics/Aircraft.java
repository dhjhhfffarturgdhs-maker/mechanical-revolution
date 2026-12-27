package dev.mechanicalrevolution.physics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import dev.mechanicalrevolution.power.CombustionEngine;

/**
 * The flight simulation of one vehicle.
 *
 * <p>Every wing, propeller, rotor, gas cell and wheel contributes a force at the place where it is mounted. The
 * sum of all forces moves the centre of mass and the sum of all torques turns the vehicle around it. Nothing is
 * scripted: a tail-heavy aircraft tips up, a lost wing makes it roll, and an engine failure turns it into a
 * glider, simply because the forces no longer balance.
 *
 * <p>Runs on the server only. Clients receive positions and {@link FlightTelemetry}.
 */
public final class Aircraft {
	private static final double DEFLECTION_PER_SECOND = 5.0;
	private static final double SAFE_IMPACT_SPEED = 4.0;
	private static final double SAFE_WHEEL_IMPACT_SPEED = 6.5;
	private static final double SAFE_WATER_IMPACT_SPEED = 8.0;
	private static final double DEADLY_IMPACT_SPEED = 18.0;
	private static final double TYRE_GRIP = 0.8;
	private static final double BRAKE_GRIP = 0.6;
	private static final double HULL_GRIP = 0.55;
	/** Driven wheels hold the ground better along than across, so that a fast vehicle slides before it falls over. */
	private static final double DRIVE_GRIP = 0.9;
	private static final double DRIVE_GRIP_ACROSS = 0.65;
	/**
	 * How far up towards the balance point the grip of driven wheels acts, as if a stabiliser held the vehicle upright. Cars
	 * made of whole blocks are far too tall to corner without it.
	 */
	private static final double ANTI_ROLL = 0.75;
	/** Highest step in blocks a driven wheel climbs. */
	private static final double HIGHEST_STEP = 1.15;
	/** Places along a tyre where it feels the ground, as a share of its radius. */
	private static final double[] TYRE = {-0.95, -0.7, -0.4, 0.0, 0.4, 0.7, 0.95};
	/** Largest push of a spring as a multiple of the weight it usually carries. */
	private static final double STIFFEST = 25.0;
	private static final double STIFFEST_DRIVEN = 5.0;
	/** Fastest spin in rad/s. A real airframe would have come apart long before. */
	private static final double MAX_SPIN = 20.0;
	/** Speed in m/s below which friction fades out, which keeps a parked vehicle from trembling. */
	private static final double GRIP_SPEED = 0.25;
	/** Share of its speed a vehicle keeps when it bounces off a wall. */
	private static final double BOUNCE = 0.15;
	/** Whatever is deeper than this in something solid does not look for a way out below. */
	private static final double THICKEST_ROOF = 3.0;
	/** Airships compress part of their gas to become heavier. This much of the lift always remains. */
	private static final double LEAST_GAS = 0.2;
	private static final double GAS_CHANGE_PER_SECOND = 0.3;
	private static final double GAS_CLIMB_RATE = 3.0;
	/** Largest difference in blade pitch between the rotors of a machine with two of them. */
	private static final double DIFFERENTIAL_PITCH = 0.25;
	/** How strongly the pedals share out the power between the engines on both sides. */
	private static final double SPLIT_THROTTLE = 0.5;

	/** A hard contact with the ground. */
	public record Impact(Vector3 worldPosition, double speed, double damage) {
	}

	private final AircraftDesign design;
	private final AeroSurface[] surfaces;
	private final Propeller[] propellers;
	private final Rotor[] rotors;
	private final PowerPlant[] engines;
	private final WheelDrive[] drives;
	private final double[] surfaceSigns;
	private final double[] rotorSigns;
	private final double[] engineSides;
	/** For machines with several main rotors: +1 in front or on the left, -1 behind or on the right, 0 in the middle. */
	private final double[] rotorsLengthways;
	private final double[] rotorsSideways;
	private final boolean coaxial;
	private final StabilityAssist assist = new StabilityAssist();
	private final RigidBody body;
	private final List<Impact> impacts = new ArrayList<>();

	private FlightSettings settings;
	private Vector3 centre;
	private double fuel;
	private double weighedFuel;
	private double hullHealth = 1.0;
	private double pitchDeflection;
	private double yawDeflection;
	private double rollDeflection;
	private double loadFactor = 1.0;
	private boolean onGround;
	private boolean afloat;
	/** Force in newtons for every driven wheel, positive forward. */
	private double traction;
	private double gasLevel;
	private double gasTrim;
	private final boolean[] touching;
	private final List<Vector3> strikes = new ArrayList<>();
	private FlightTelemetry telemetry;

	/**
	 * @param fuel filling of the tank from 0 to 1
	 */
	public Aircraft(AircraftDesign design, FlightSettings settings, double fuel) {
		this.design = Objects.requireNonNull(design, "design");
		this.settings = Objects.requireNonNull(settings, "settings");
		this.surfaces = design.surfaces().stream().map(AeroSurface::new).toArray(AeroSurface[]::new);
		this.propellers = design.propellers().stream().map(Propeller::new).toArray(Propeller[]::new);
		this.rotors = design.rotors().stream().map(Rotor::new).toArray(Rotor[]::new);
		this.drives = design.engines().stream().map(mount -> mount.wheels() ? new WheelDrive(mount.design()) : null).toArray(WheelDrive[]::new);
		this.engines = new PowerPlant[drives.length];

		for (int i = 0; i < engines.length; i++) {
			engines[i] = createEngine(design.engines().get(i), drives[i]);
		}

		this.surfaceSigns = new double[surfaces.length];
		this.rotorSigns = new double[rotors.length];
		this.engineSides = new double[engines.length];
		this.rotorsLengthways = new double[rotors.length];
		this.rotorsSideways = new double[rotors.length];
		this.coaxial = arrangeRotors();
		this.touching = new boolean[design.wheels().size() + design.hull().contacts().size() * 2 + design.floats().size() * 2];
		this.fuel = Math.clamp(fuel, 0.0, 1.0);
		this.weighedFuel = this.fuel;

		MassProperties mass = design.loaded(this.fuel);
		this.body = new RigidBody(mass.mass(), mass.inertia());
		this.centre = mass.centre();
		body.setPosition(centre);
		findControlDirections();
		setGasLevel(mass.mass() / Math.max(design.buoyancy(), 1.0e-9));
		telemetry = readInstruments(FlightControls.NEUTRAL, Vector3.ZERO);
	}

	private PowerPlant createEngine(AircraftDesign.EngineMount mount, @Nullable WheelDrive wheels) {
		List<DrivenRotor> driven = new ArrayList<>();

		if (wheels != null) {
			driven.add(wheels);
		}

		mount.propellers().forEach(index -> driven.add(propellers[index]));
		mount.rotors().forEach(index -> driven.add(rotors[index]));
		return new PowerPlant(new CombustionEngine(mount.design()), mount.inertia(), driven, !mount.rotors().isEmpty());
	}

	/**
	 * Finds out how several main rotors share the work.
	 *
	 * @return whether they sit above each other and turn the vehicle with different torque
	 */
	private boolean arrangeRotors() {
		double middleX = 0;
		double middleZ = 0;
		int count = 0;

		for (Rotor rotor : rotors) {
			if (rotor.shape().role() == Rotor.Role.MAIN) {
				middleX += rotor.shape().position().x();
				middleZ += rotor.shape().position().z();
				count++;
			}
		}

		boolean apart = false;

		for (int i = 0; i < rotors.length; i++) {
			if (rotors[i].shape().role() == Rotor.Role.MAIN) {
				double x = rotors[i].shape().position().x() - middleX / count;
				double z = rotors[i].shape().position().z() - middleZ / count;
				rotorsSideways[i] = Math.abs(x) > 1.0 ? Math.signum(x) : 0.0;
				rotorsLengthways[i] = Math.abs(z) > 1.0 ? Math.signum(z) : 0.0;
				apart |= rotorsSideways[i] != 0.0 || rotorsLengthways[i] != 0.0;
			}
		}

		return count > 1 && !apart;
	}

	/** Stick position from -1 to 1 that keeps a helicopter level although its weight does not hang exactly under the rotor. */
	private void trimHover() {
		double lift = 0;
		double noseUp = 0;
		double rightDown = 0;
		double pitchPower = 0;
		double rollPower = 0;

		for (int i = 0; i < rotors.length; i++) {
			Rotor.Shape shape = rotors[i].shape();

			if (shape.role() == Rotor.Role.MAIN) {
				Vector3 offset = shape.position().minus(centre);
				double tilting = (offset.y() + 0.12 * shape.radius()) * Math.tan(shape.maxTilt());
				double area = shape.radius() * shape.radius();
				lift += area;
				noseUp += area * offset.z();
				rightDown += area * offset.x();
				// Rotors share out their lift around a usual blade pitch of one half.
				pitchPower += area * (rotorsLengthways[i] != 0.0 ? DIFFERENTIAL_PITCH / 0.5 * Math.abs(offset.z()) : tilting);
				rollPower += area * (rotorsSideways[i] != 0.0 ? DIFFERENTIAL_PITCH / 0.5 * Math.abs(offset.x()) : tilting);
			}
		}

		if (lift > 0) {
			assist.setHoverTrim(Math.clamp(-noseUp / Math.max(pitchPower, 1.0e-6), -1.0, 1.0),
					Math.clamp(-rightDown / Math.max(rollPower, 1.0e-6), -1.0, 1.0));
		}
	}

	/** Works out which way each control surface has to move, based on where it sits. */
	private void findControlDirections() {
		for (int i = 0; i < surfaces.length; i++) {
			AeroSurface.Shape shape = surfaces[i].shape();
			Vector3 lever = shape.position().minus(centre).cross(shape.normal());
			surfaceSigns[i] = switch (shape.control()) {
				case NONE -> 0.0;
				case PITCH -> Math.signum(-lever.x());
				case YAW -> Math.signum(-lever.y());
				case ROLL -> Math.signum(lever.z());
			};
		}

		for (int i = 0; i < rotors.length; i++) {
			Rotor.Shape shape = rotors[i].shape();
			rotorSigns[i] = Math.signum(-shape.position().minus(centre).cross(shape.axis()).y());
		}

		boolean left = false;
		boolean right = false;

		for (int i = 0; i < engines.length; i++) {
			double side = design.engines().get(i).propellers().stream()
					.mapToDouble(index -> propellers[index].shape().position().x() - centre.x()).average().orElse(0.0);
			engineSides[i] = Math.abs(side) > 0.8 ? Math.signum(side) : 0.0;
			left |= engineSides[i] > 0.0;
			right |= engineSides[i] < 0.0;
		}

		if (!left || !right) {
			Arrays.fill(engineSides, 0.0);
		}

		trimHover();
	}

	/** Continues the flight of another vehicle, for example after this one has lost a part. */
	public void resume(Aircraft other) {
		fuel = other.fuel;
		weighedFuel = -1.0;
		body.setRotation(other.body.rotation());
		MassProperties mass = design.loaded(fuel);
		centre = mass.centre();
		body.setMass(mass.mass(), mass.inertia());
		body.setPosition(other.origin().plus(body.rotation().toWorld(centre)));
		body.setVelocity(other.body.velocityAt(centre.minus(other.centre)));
		body.setAngularVelocity(other.body.angularVelocity());
		hullHealth = other.hullHealth;
		gasLevel = other.gasLevel;
		gasTrim = other.gasTrim;
		weighedFuel = fuel;
		findControlDirections();

		for (int i = 0; i < Math.min(engines.length, other.engines.length); i++) {
			engines[i].resume(other.engines[i]);
		}

		telemetry = other.telemetry;
	}

	public void setSettings(FlightSettings settings) {
		this.settings = Objects.requireNonNull(settings, "settings");
	}

	/** Puts the vehicle somewhere without moving it there. */
	public void place(Vector3 origin, Rotation rotation) {
		body.setRotation(rotation);
		body.setPosition(origin.plus(body.rotation().toWorld(centre)));
		body.setVelocity(Vector3.ZERO);
		body.setAngularVelocity(Vector3.ZERO);
		telemetry = readInstruments(FlightControls.NEUTRAL, Vector3.ZERO);
	}

	/**
	 * Advances the simulation by one game tick.
	 *
	 * @param dt   length of the tick in seconds
	 * @param wind velocity of the air in world space in m/s
	 */
	public void step(double dt, FlightControls controls, Vector3 wind, Terrain terrain) {
		impacts.clear();
		double substep = dt / settings.substeps();

		for (int i = 0; i < settings.substeps(); i++) {
			substep(substep, controls, wind, terrain);
		}

		if (Math.abs(weighedFuel - fuel) > 0.01) {
			weighFuel();
		}

		telemetry = readInstruments(controls, wind);
	}

	/** Burnt fuel no longer weighs anything, so the balance point moves. */
	private void weighFuel() {
		Vector3 origin = origin();
		MassProperties mass = design.loaded(fuel);
		body.setMass(mass.mass(), mass.inertia());
		centre = mass.centre();
		body.setPosition(origin.plus(body.rotation().toWorld(centre)));
		weighedFuel = fuel;
		findControlDirections();
	}

	private void substep(double dt, FlightControls controls, Vector3 wind, Terrain terrain) {
		Rotation rotation = body.rotation();
		Vector3 position = body.position();
		Vector3 rate = body.angularVelocity();
		Vector3 airflow = rotation.toBody(body.velocity().minus(wind));
		double density = Atmosphere.density(position.y());
		double height = position.y() - terrain.surfaceHeight(position.x(), position.y(), position.z());

		moveControls(controls, rotation, rate, airflow, dt);

		Forces forces = new Forces();
		addSurfaces(forces, airflow, rate, density, dt);
		addEngines(forces, controls, airflow, rate, density, height, dt);
		addHullDrag(forces, airflow, rate, density);
		double addedMass = addGas(forces, rotation, density);
		strikes.clear();
		addGround(forces, controls, rotation, terrain, dt);
		addWater(forces, controls, rotation, terrain);
		// The instrument is a little slow, so that it does not flicker on a bumpy road.
		loadFactor += (forces.force.y() / (body.mass() * Atmosphere.GRAVITY) - loadFactor) * Math.min(1.0, 6.0 * dt);
		forces.add(rotation.toBody(Vector3.UP.times(-body.mass() * settings.gravity())));

		body.step(rotation.toWorld(forces.force), forces.torque, addedMass, dt);

		if (!strikes.isEmpty()) {
			Vector3 way = Vector3.ZERO;

			for (Vector3 strike : strikes) {
				Vector3 out = bounceOff(strike, terrain, dt);
				way = new Vector3(larger(way.x(), out.x()), larger(way.y(), out.y()), larger(way.z(), out.z()));
			}

			body.setPosition(body.position().plus(way));
		}

		double spin = body.angularVelocity().length();

		if (spin > MAX_SPIN) {
			body.setAngularVelocity(body.angularVelocity().times(MAX_SPIN / spin));
		}
	}

	private void moveControls(FlightControls controls, Rotation rotation, Vector3 rate, Vector3 airflow, double dt) {
		StabilityAssist.Output output;

		if (!controls.assist()) {
			output = assist.direct(controls);
		} else if (design.isRotorcraft()) {
			output = assist.rotorcraft(controls, rotation, rate, body.velocity(), onGround, dt);
		} else {
			output = assist.fixedWing(controls, rotation, rate, airflow, onGround, dt);
		}

		double step = DEFLECTION_PER_SECOND * dt;
		pitchDeflection += Math.clamp(output.pitch() - pitchDeflection, -step, step);
		yawDeflection += Math.clamp(output.yaw() - yawDeflection, -step, step);
		rollDeflection += Math.clamp(output.roll() - rollDeflection, -step, step);

		if (design.isAirship()) {
			regulateGas(controls, dt);
		}
	}

	/**
	 * Airships climb and sink by letting compressed gas into the envelope or pumping it out. With the stabilisation the
	 * stick asks for a climb rate and letting go holds the height, without it the stick moves the valves directly.
	 */
	private void regulateGas(FlightControls controls, double dt) {
		double target;

		if (!controls.assist()) {
			target = gasLevel + controls.pitch();
			gasTrim = gasLevel;
		} else if (onGround && controls.pitch() <= 0.0) {
			target = LEAST_GAS;
			gasTrim = gasLevel;
		} else {
			double error = controls.pitch() * GAS_CLIMB_RATE - body.velocity().y();
			gasTrim = Math.clamp(gasTrim + 0.06 * error * dt, LEAST_GAS, 1.0);
			target = gasTrim + 0.15 * error;
		}

		double step = GAS_CHANGE_PER_SECOND * dt;
		gasLevel = Math.clamp(gasLevel + Math.clamp(target - gasLevel, -step, step), LEAST_GAS, 1.0);
	}

	private void addSurfaces(Forces total, Vector3 airflow, Vector3 rate, double density, double dt) {
		Forces lift = new Forces();
		double stiffness = 0.0;

		for (int i = 0; i < surfaces.length; i++) {
			AeroSurface surface = surfaces[i];
			AeroSurface.Shape shape = surface.shape();
			Vector3 offset = shape.position().minus(centre);
			Vector3 motion = airflow.plus(rate.cross(offset));
			double command = switch (shape.control()) {
				case NONE -> 0.0;
				case PITCH -> pitchDeflection;
				case YAW -> yawDeflection;
				case ROLL -> rollDeflection;
			};
			double deflection = surfaceSigns[i] * command * shape.maxDeflection();
			lift.addAt(offset, surface.force(motion, density, deflection));

			double damping = 0.5 * density * motion.length() * shape.area() * shape.liftSlope();
			Vector3 lever = offset.cross(shape.normal());
			stiffness += damping * (1.0 / body.mass() + lever.dot(body.inertia().solve(lever)));
		}

		// A feather-light vehicle with huge wings reacts faster than the time step can follow. Softening the
		// forces in that rare case keeps it flyable instead of letting the numbers explode.
		double scale = settings.liftScale() * Math.min(1.0, 1.2 / Math.max(stiffness * dt, 1.0e-9));
		total.add(lift.force.times(scale));
		total.addTorque(lift.torque.times(scale));
	}

	private void addEngines(Forces total, FlightControls controls, Vector3 airflow, Vector3 rate, double density,
			double height, double dt) {
		for (Propeller propeller : propellers) {
			Vector3 offset = propeller.shape().position().minus(centre);
			propeller.setAirflow(airflow.plus(rate.cross(offset)), density);
		}

		for (int i = 0; i < rotors.length; i++) {
			Rotor rotor = rotors[i];
			Vector3 offset = rotor.shape().position().minus(centre);
			boolean main = rotor.shape().role() == Rotor.Role.MAIN;
			double collective = 0.5 + 0.5 * rotorSigns[i] * yawDeflection;
			double forward = 0.0;
			double left = 0.0;

			if (main) {
				// Rotors in a row change their lift instead of tilting, and tilt against each other to turn.
				collective = controls.throttle() + DIFFERENTIAL_PITCH * (pitchDeflection * rotorsLengthways[i] + rollDeflection * rotorsSideways[i])
						+ (coaxial ? 0.12 * rotor.shape().spin() * yawDeflection : 0.0);
				forward = rotorsLengthways[i] != 0.0 ? 0.0 : -pitchDeflection;
				left = rotorsSideways[i] != 0.0 ? 0.0 : -rollDeflection;
				forward += 0.6 * yawDeflection * rotorsSideways[i];
				left -= 0.6 * yawDeflection * rotorsLengthways[i];
			}

			rotor.update(airflow.plus(rate.cross(offset)), density, rate, Math.clamp(collective, 0.0, 1.0), Math.clamp(forward, -1.0, 1.0),
					Math.clamp(left, -1.0, 1.0), height + offset.y(), dt);
		}

		double fuelEnergy = fuel * design.tank().capacity();
		double airspeed = airflow.length();

		// While the air is too slow for the rudder, different power on both sides turns the vehicle.
		double split = SPLIT_THROTTLE * controls.yaw() * Math.clamp(1.0 - airspeed / 20.0, 0.0, 1.0);
		double speed = body.rotation().toBody(body.velocity()).z();
		traction = 0.0;

		for (int i = 0; i < engines.length; i++) {
			double throttle = Math.clamp(controls.throttle() + engineSides[i] * split, 0.0, 1.0);

			if (drives[i] != null) {
				drives[i].accelerate(controls.drive(), speed);
				traction += Math.signum(controls.drive()) * drives[i].force(speed);
				throttle = drives[i].throttle();
			}

			double burned = engines[i].step(dt, throttle, airspeed, density / Atmosphere.SEA_LEVEL_DENSITY, fuelEnergy);
			fuelEnergy = Math.max(0.0, fuelEnergy - burned * settings.fuelConsumption());
		}

		fuel = design.tank().capacity() > 0.0 ? fuelEnergy / design.tank().capacity() : 0.0;

		for (Propeller propeller : propellers) {
			Propeller.Shape shape = propeller.shape();
			total.addAt(shape.position().minus(centre), shape.axis().times(propeller.thrust()));
			total.addTorque(shape.axis().times(
					-shape.spin() * propeller.resistingTorque(propeller.omega()) * settings.torqueReaction()));
		}

		for (Rotor rotor : rotors) {
			Rotor.Shape shape = rotor.shape();
			total.addAt(shape.position().minus(centre), rotor.force().times(settings.liftScale()));
			total.addTorque(rotor.hubTorque().times(settings.liftScale()));
			total.addTorque(shape.axis().times(
					-shape.spin() * rotor.resistingTorque(rotor.omega()) * settings.torqueReaction()));
		}
	}

	private void addHullDrag(Forces total, Vector3 airflow, Vector3 rate, double density) {
		AircraftDesign.Hull hull = design.hull();
		Vector3 area = hull.dragArea().times(settings.dragScale());
		Vector3 offset = hull.centre().minus(centre);
		Vector3 motion = airflow.plus(rate.cross(offset));
		double pressure = 0.5 * density * motion.length();
		total.addAt(offset, new Vector3(-pressure * area.x() * motion.x(), -pressure * area.y() * motion.y(),
				-pressure * area.z() * motion.z()));

		// Turning pushes the ends of the hull sideways through the air.
		Vector3 half = hull.halfSize();
		double spin = rate.length();
		double around = 0.5 * density * (motion.length() + spin * half.length()) / 3.0;
		total.addTorque(new Vector3(
				-around * (area.y() * half.z() * half.z() + area.z() * half.y() * half.y()) * rate.x(),
				-around * (area.x() * half.z() * half.z() + area.z() * half.x() * half.x()) * rate.y(),
				-around * (area.x() * half.y() * half.y() + area.y() * half.x() * half.x()) * rate.z()));

		double speed = airflow.length();

		if (speed > settings.maxSpeed()) {
			total.add(airflow.times(-2.0 * body.mass() * (speed - settings.maxSpeed()) / speed));
		}
	}

	/** Returns the mass of the air that has to move out of the way of the envelope. */
	private double addGas(Forces total, Rotation rotation, double density) {
		double addedMass = 0.0;
		double ratio = density / Atmosphere.SEA_LEVEL_DENSITY;

		for (AircraftDesign.GasCell cell : design.gasCells()) {
			double lift = cell.volume() * cell.liftPerCubic() * ratio * settings.gravity() * hullHealth * gasLevel;
			total.addAt(cell.position().minus(centre), rotation.toBody(Vector3.UP.times(lift)));
			addedMass += 0.5 * density * cell.volume();
		}

		return addedMass;
	}

	private void addGround(Forces total, FlightControls controls, Rotation rotation, Terrain terrain, double dt) {
		onGround = false;
		int index = 0;
		List<AircraftDesign.Wheel> wheels = design.wheels();

		if (design.isGroundVehicle()) {
			index = drive(total, controls, rotation, terrain);
		} else {
			for (AircraftDesign.Wheel wheel : wheels) {
				double steering = wheel.steered() ? -0.6 * controls.yaw() * steeringDirection(wheel) : 0.0;
				Vector3 heading = rotation.toWorld(new Vector3(Math.sin(steering), 0, Math.cos(steering)));
				double brake = wheel.steered() ? 0.0 : controls.brake() * BRAKE_GRIP;
				touchGround(total, index++, wheel.position(), wheel.travel(), 0.3 * wheel.travel(), wheels.size(), heading,
						Math.min(TYRE_GRIP, wheel.rolling() + brake), Math.max(TYRE_GRIP, wheel.rolling()),
						SAFE_WHEEL_IMPACT_SPEED, rotation, terrain, dt);
			}
		}

		Vector3 forward = rotation.toWorld(Vector3.FORWARD);

		for (Vector3 contact : design.hull().contacts()) {
			touchGround(total, index++, contact, 0.5, 0.05, 4, forward, HULL_GRIP, HULL_GRIP, SAFE_IMPACT_SPEED,
					rotation, terrain, dt);
		}
	}

	/**
	 * Rolls over the ground on big wheels. They climb steps of one block, and the ground pushes at right angles to its average
	 * slope, so that going uphill costs exactly the energy the height is worth.
	 *
	 * @return number of wheels
	 */
	private int drive(Forces total, FlightControls controls, Rotation rotation, Terrain terrain) {
		List<AircraftDesign.Wheel> wheels = design.wheels();
		int count = wheels.size();
		double[] depths = new double[count];
		Vector3[] offsets = new Vector3[count];
		Vector3 ahead = rotation.toWorld(Vector3.FORWARD);
		long driven = wheels.stream().filter(AircraftDesign.Wheel::driven).count();
		double speed = Math.abs(body.velocity().dot(ahead));

		for (int i = 0; i < count; i++) {
			AircraftDesign.Wheel wheel = wheels.get(i);
			offsets[i] = wheel.position().minus(centre);
			Vector3 world = body.toWorldPoint(offsets[i]);
			depths[i] = groundUnder(world, wheel, ahead, terrain) - world.y();

			if (Double.isInfinite(depths[i])) {
				if (depths[i] > 0.0) {
					strikes.add(offsets[i]);
				}

				// Whatever is in the way does not carry the wheel.
				depths[i] = Double.NEGATIVE_INFINITY;
			}
		}

		Vector3 up = slope(offsets, depths, rotation);

		for (int i = 0; i < count; i++) {
			AircraftDesign.Wheel wheel = wheels.get(i);

			if (!(depths[i] > 0.0)) {
				touching[i] = false;
				continue;
			}

			// The faster it goes, the less the wheels turn in.
			double steering = wheel.steered() ? -0.6 * controls.yaw() * steeringDirection(wheel) / (1.0 + speed / 9.0) : 0.0;
			Vector3 heading = rotation.toWorld(new Vector3(Math.sin(steering), 0, Math.cos(steering)));
			roll(total, i, offsets[i], depths[i], wheel, count, heading, up, controls.brake(), wheel.driven() ? traction / driven : 0.0);
		}

		steady(total, controls, up, count);
		return count;
	}

	/**
	 * Keeps a vehicle on wheels from tumbling while it is in the air, and puts it back on its wheels when it lies on its side
	 * or roof and the driver holds the brake.
	 */
	private void steady(Forces total, FlightControls controls, Vector3 ground, int count) {
		int resting = 0;

		for (int i = 0; i < count; i++) {
			resting += touching[i] ? 1 : 0;
		}

		Vector3 wanted = body.rotation().toBody(ground);
		boolean fallen = wanted.y() < 0.93 && controls.brake() > 0.0 && body.velocity().length() < 3.0;

		// Exactly upside down there is no shortest way, so it takes the one over its side.
		Vector3 way = wanted.y() < -0.99 ? Vector3.FORWARD : Vector3.UP.cross(wanted);
		double strength = fallen ? 9.0 : resting > 0 ? 18.0 : 5.0;
		Vector3 turning = way.times(strength).minus(body.angularVelocity().times(fallen || resting > 0 ? 3.0 : 1.5));

		if (!fallen && resting > 0) {
			// On the ground the springs hold the balance lengthways. A stabiliser only keeps it from falling sideways.
			turning = new Vector3(0, 0, turning.z());
		}

		total.addTorque(body.inertia().times(turning));

		if (fallen) {
			total.add(wanted.times(0.9 * body.mass() * Atmosphere.GRAVITY));
		}
	}

	/**
	 * Height of the ground as a tyre feels it: steps lift it before its axle is above them.
	 *
	 * @return positive infinity if there is a wall that is too high to climb
	 */
	private static double groundUnder(Vector3 world, AircraftDesign.Wheel wheel, Vector3 ahead, Terrain terrain) {
		double highest = Double.NEGATIVE_INFINITY;
		double before = Double.NaN;

		for (double share : TYRE) {
			double way = share * wheel.radius();
			double height = terrain.surfaceHeight(world.x() + ahead.x() * way, world.y() + HIGHEST_STEP + 0.1, world.z() + ahead.z() * way);

			// On stairs the vehicle may lag behind by more than one step. Only a single high one is a wall.
			if (height - world.y() > HIGHEST_STEP && Math.abs(height - before) > HIGHEST_STEP) {
				return Double.POSITIVE_INFINITY;
			}

			before = height;
			highest = Math.max(highest, height - wheel.radius() * (1.0 - Math.sqrt(1.0 - share * share)));
		}

		return highest;
	}

	/** Direction at right angles to the plane through the ground below all wheels that touch it. */
	private Vector3 slope(Vector3[] offsets, double[] depths, Rotation rotation) {
		double heights = 0.0;
		double alongSum = 0.0;
		double acrossSum = 0.0;
		int count = 0;

		for (int i = 0; i < offsets.length; i++) {
			if (depths[i] > 0.0) {
				heights += rotation.toWorld(offsets[i]).y() + depths[i];
				alongSum += offsets[i].z();
				acrossSum += offsets[i].x();
				count++;
			}
		}

		if (count < 3) {
			return Vector3.UP;
		}

		double along = 0.0;
		double across = 0.0;
		double alongSquares = 1.0e-6;
		double acrossSquares = 1.0e-6;

		for (int i = 0; i < offsets.length; i++) {
			if (depths[i] > 0.0) {
				double height = rotation.toWorld(offsets[i]).y() + depths[i] - heights / count;
				double z = offsets[i].z() - alongSum / count;
				double x = offsets[i].x() - acrossSum / count;
				along += z * height;
				across += x * height;
				alongSquares += z * z;
				acrossSquares += x * x;
			}
		}

		Vector3 forward = rotation.toWorld(Vector3.FORWARD);
		Vector3 left = rotation.toWorld(Vector3.LEFT);
		return Vector3.UP.plus(new Vector3(forward.x(), 0, forward.z()).normalized(), -Math.clamp(along / alongSquares, -1.5, 1.5))
				.plus(new Vector3(left.x(), 0, left.z()).normalized(), -Math.clamp(across / acrossSquares, -1.5, 1.5)).normalized();
	}

	/** One tyre on the ground: spring, shock absorber, traction, brake and grip against sliding sideways. */
	private void roll(Forces total, int index, Vector3 offset, double depth, AircraftDesign.Wheel wheel, int sharing, Vector3 heading, Vector3 up,
			double brake, double pull) {
		Vector3 velocity = body.velocityAt(offset);
		double sinking = -velocity.dot(up);
		double carried = body.mass() / sharing;
		double weight = carried * Atmosphere.GRAVITY;
		double spring = weight / (0.3 * wheel.travel());
		double force = Math.clamp(spring * depth + 1.1 * Math.sqrt(spring * carried) * sinking, 0.0, STIFFEST_DRIVEN * weight);
		onGround = true;

		if (!touching[index]) {
			touching[index] = true;

			if (sinking > SAFE_WHEEL_IMPACT_SPEED) {
				impact(offset, body.toWorldPoint(offset), sinking, SAFE_WHEEL_IMPACT_SPEED);
			}
		}

		Vector3 along = heading.plus(up, -heading.dot(up)).normalized();
		Vector3 across = up.cross(along);
		double grip = Math.min(DRIVE_GRIP, wheel.rolling() + brake * DRIVE_GRIP);
		double push = Math.clamp(pull, -DRIVE_GRIP * force, DRIVE_GRIP * force) - force * grip * fadeIn(velocity.dot(along));
		total.addAt(offset, body.rotation().toBody(up.times(force)));
		total.addAt(new Vector3(offset.x(), offset.y() * (1.0 - ANTI_ROLL), offset.z()), body.rotation().toBody(along.times(push)
				.plus(across, -force * DRIVE_GRIP_ACROSS * fadeIn(velocity.dot(across)))));
	}

	private boolean hasWings() {
		return design.surfaces().stream().anyMatch(surface -> surface.camber() > 0);
	}

	/**
	 * Lets the vehicle float. The hull keeps it from sinking but brakes hard; pontoons lift it further out of the water and
	 * glide.
	 */
	private void addWater(Forces total, FlightControls controls, Rotation rotation, Terrain terrain) {
		afloat = false;
		int index = design.wheels().size() + design.hull().contacts().size();
		double weight = body.mass() * Atmosphere.GRAVITY;
		int floats = Math.max(3, design.floats().size());
		// Seaplanes glide over the water, everything without wings has to push it aside.
		boolean boat = !hasWings();
		double wave = boat ? 0.0016 * body.velocity().dot(body.velocity()) : 0.0;

		for (Vector3 bottom : design.floats()) {
			boolean rear = bottom.z() < centre.z();
			double steering = !rear ? 0.0 : controls.yaw() * (boat ? 0.35 / (1.0 + body.velocity().length() / 10.0) : 0.6);
			Vector3 heading = rotation.toWorld(new Vector3(Math.sin(steering), 0, Math.cos(steering)));
			// Braking lowers flaps into the water.
			swim(total, index++, bottom, 0.5, 1.8 * weight / floats, weight / floats, 0.06 + wave + 0.14 * controls.brake(),
					0.02 + 0.0016 * (boat ? body.velocity().length() : 0.0) + 0.04 * controls.brake(), boat ? 0.7 : 1.5, heading, rotation, terrain);
		}

		// Usually only the lowest corners get wet.
		int corners = Math.max(4, design.hull().contacts().size() / 2);
		Vector3 forward = rotation.toWorld(Vector3.FORWARD);

		// The hull above the pontoons only gets wet when they are far too small.
		double keel = design.floats().stream().mapToDouble(Vector3::y).min().orElse(-1.0e9) + 0.4;

		for (Vector3 corner : design.hull().contacts()) {
			if (corner.y() < keel) {
				index++;
				continue;
			}

			swim(total, index++, corner, 0.7, 2.0 * weight / corners, weight / corners, 1.5, 0.15, 1.5, forward, rotation, terrain);
		}

		onGround |= afloat;
	}

	/**
	 * Buoyancy and resistance of one point under water.
	 *
	 * @param draught   depth at which the buoyancy is complete
	 * @param most      buoyancy when completely under water
	 * @param share     part of the weight this point has to deal with
	 * @param brake     highest resistance along the vehicle as a multiple of the share
	 * @param thickness resistance per speed as a multiple of the share
	 * @param keel      highest resistance against drifting sideways as a multiple of the share
	 */
	private void swim(Forces total, int index, Vector3 point, double draught, double most, double share, double brake,
			double thickness, double keel, Vector3 heading, Rotation rotation, Terrain terrain) {
		Vector3 offset = point.minus(centre);
		Vector3 world = body.toWorldPoint(offset);
		double depth = terrain.waterHeight(world.x(), world.y(), world.z()) - world.y();

		if (!(depth > 0.0)) {
			touching[index] = false;
			return;
		}

		Vector3 velocity = body.velocityAt(offset);
		afloat = true;

		if (!touching[index]) {
			touching[index] = true;

			if (-velocity.y() > SAFE_WATER_IMPACT_SPEED) {
				impact(offset, world, -velocity.y(), SAFE_WATER_IMPACT_SPEED);
			}
		}

		Vector3 along = new Vector3(heading.x(), 0, heading.z()).normalized();
		Vector3 across = Vector3.UP.cross(along);
		double lift = most * Math.min(1.0, depth / draught) - share * Math.clamp(0.4 * velocity.y(), -4.0, 4.0);
		Vector3 push = Vector3.UP.times(lift)
				.plus(along, -share * Math.clamp(thickness * velocity.dot(along), -brake, brake));
		total.addAt(offset, rotation.toBody(push));
		// Without wings that hold a vehicle level, the keel must not pull it over.
		Vector3 grip = hasWings() ? offset : new Vector3(offset.x(), offset.y() * (1.0 - ANTI_ROLL), offset.z());
		total.addAt(grip, rotation.toBody(across.times(-share * Math.clamp(0.3 * velocity.dot(across), -keel, keel))));
	}

	/**
	 * Stops the vehicle where it has run into something steep, such as a wall or a cliff, or into a roof.
	 *
	 * @return how far the vehicle has to move to get out of it
	 */
	private Vector3 bounceOff(Vector3 offset, Terrain terrain, double dt) {
		Vector3 world = body.toWorldPoint(offset);
		Vector3 velocity = body.velocityAt(offset);
		Vector3 normal = Vector3.UP;
		double depth = 0.1;
		double risen = world.y() - terrain.underside(world.x(), world.y(), world.z());
		boolean found = risen <= 0.1 + Math.max(0.0, velocity.y()) * dt;

		// The way out is the side it came from, unless another one is much closer.
		for (double distance = 0.1; distance < 2.0 && !found; distance += 0.3) {
			for (Vector3 side : waysOut(velocity)) {
				if (isOpen(terrain, world.x() + side.x() * distance, world.y(), world.z() + side.z() * distance)) {
					normal = side;
					depth = distance;
					found = true;
					break;
				}
			}
		}

		if (normal == Vector3.UP && risen < THICKEST_ROOF) {
			normal = Vector3.UP.negated();
			depth = Math.max(risen, 0.0);
		}

		double into = -velocity.dot(normal);

		if (into > 0.0) {
			if (into > SAFE_IMPACT_SPEED) {
				impact(offset, world, into, SAFE_IMPACT_SPEED);
			}

			Vector3 direction = body.rotation().toBody(normal);
			Vector3 turning = body.inertia().solve(offset.cross(direction));
			double impulse = (1.0 + BOUNCE) * into / (1.0 / body.mass() + turning.cross(offset).dot(direction));
			body.setVelocity(body.velocity().plus(normal, impulse / body.mass()));
			body.setAngularVelocity(body.angularVelocity().plus(turning, impulse));
		}

		return normal.times(Math.min(depth, 0.2));
	}

	/** The four horizontal directions, beginning with the one against the movement. */
	private static List<Vector3> waysOut(Vector3 velocity) {
		Vector3 x = new Vector3(velocity.x() > 0 ? -1 : 1, 0, 0);
		Vector3 z = new Vector3(0, 0, velocity.z() > 0 ? -1 : 1);
		return Math.abs(velocity.x()) > Math.abs(velocity.z()) ? List.of(x, z, z.negated(), x.negated()) : List.of(z, x, x.negated(), z.negated());
	}

	private static double larger(double first, double second) {
		return Math.abs(first) > Math.abs(second) ? first : second;
	}

	/** Whether there is nothing at a place, or only a step that is low enough to get over it. */
	private static boolean isOpen(Terrain terrain, double x, double y, double z) {
		double underside = terrain.underside(x, y, z);
		double step = terrain.surfaceHeight(x, y + 1.0, z) - y;
		return underside == Double.POSITIVE_INFINITY || step <= 1.0 && step < y - underside;
	}

	/** A tail wheel has to turn the other way than a nose wheel. */
	private double steeringDirection(AircraftDesign.Wheel wheel) {
		return wheel.position().z() >= centre.z() ? 1.0 : -1.0;
	}

	/**
	 * Pushes a point out of the ground like a spring with a shock absorber.
	 *
	 * @param sag     how far the spring gives way under its share of the weight
	 * @param sharing number of points that usually carry the weight together
	 */
	private void touchGround(Forces total, int index, Vector3 point, double travel, double sag, int sharing,
			Vector3 heading, double gripAlong, double gripAcross, double safeSpeed, Rotation rotation, Terrain terrain, double dt) {
		Vector3 offset = point.minus(centre);
		Vector3 world = body.toWorldPoint(offset);
		double depth = terrain.surfaceHeight(world.x(), world.y() + travel + 0.5, world.z()) - world.y();

		if (!(depth > 0.0)) {
			touching[index] = false;
			return;
		}

		Vector3 velocity = body.velocityAt(offset);
		double risen = world.y() - terrain.underside(world.x(), world.y(), world.z());

		if (!(risen > 0.0)) {
			// That was a roof above it.
			touching[index] = false;
			return;
		}

		if (depth > travel + 0.5 || !touching[index] && cameFromBelow(risen, depth, velocity.y() * dt)) {
			strikes.add(offset);
			return;
		}

		double sinking = -velocity.y();
		double carried = body.mass() / sharing;
		double weight = carried * Atmosphere.GRAVITY;
		double spring = weight / sag;
		double damper = 1.1 * Math.sqrt(spring * carried);
		double force = spring * depth + damper * sinking;

		if (depth > travel) {
			force += 6.0 * spring * (depth - travel);
		}

		force = Math.clamp(force, 0.0, STIFFEST * weight);
		onGround = true;

		if (!touching[index]) {
			touching[index] = true;

			if (sinking > safeSpeed) {
				impact(offset, world, sinking, safeSpeed);
			}
		}

		Vector3 along = new Vector3(heading.x(), 0, heading.z()).normalized();
		Vector3 across = Vector3.UP.cross(along);
		Vector3 push = Vector3.UP.times(force)
				.plus(along, -force * gripAlong * fadeIn(velocity.dot(along)))
				.plus(across, -force * gripAcross * fadeIn(velocity.dot(across)));
		total.addAt(offset, rotation.toBody(push));
	}

	/**
	 * Whether a point has got into a roof from below instead of into a floor from above.
	 *
	 * @param risen how far it is above the lower side
	 * @param depth how far it is below the upper side
	 * @param way   how far it moves up in one step
	 */
	private static boolean cameFromBelow(double risen, double depth, double way) {
		if (way < 0.0 && depth <= 0.05 - way) {
			return false;
		}

		return risen < depth || risen <= 0.05 + way;
	}

	private static double fadeIn(double speed) {
		return speed / (Math.abs(speed) + GRIP_SPEED);
	}

	private void impact(Vector3 offset, Vector3 world, double speed, double safeSpeed) {
		double severity = Math.min(1.0, (speed - safeSpeed) / (DEADLY_IMPACT_SPEED - safeSpeed));
		double damage = severity * severity;
		impacts.add(new Impact(world, speed, damage));
		damage(offset.plus(centre), 3.0, damage);
	}

	/**
	 * Damages everything near a point, for example after a crash or an explosion.
	 *
	 * @param point  position in the coordinates of the design
	 * @param radius reach of the damage in blocks
	 * @param amount from 0 to 1
	 */
	public void damage(Vector3 point, double radius, double amount) {
		hullHealth = Math.max(0.0, hullHealth - 0.5 * amount);

		for (AeroSurface surface : surfaces) {
			surface.setHealth(surface.health() - amount * nearness(surface.shape().position(), point, radius));
		}

		for (Propeller propeller : propellers) {
			propeller.setHealth(propeller.health() - amount * nearness(propeller.shape().position(), point, radius));
		}

		for (Rotor rotor : rotors) {
			rotor.setHealth(rotor.health() - amount * nearness(rotor.shape().position(), point, radius));
		}
	}

	private static double nearness(Vector3 first, Vector3 second, double radius) {
		return Math.max(0.0, 1.0 - first.minus(second).length() / radius);
	}

	private FlightTelemetry readInstruments(FlightControls controls, Vector3 wind) {
		Rotation rotation = body.rotation();
		double heading = Math.toDegrees(rotation.yaw()) + 180.0;
		double hottest = 20.0;
		double condition = hullHealth;
		int parts = 1 + surfaces.length + propellers.length + rotors.length + engines.length;
		boolean stalled = false;

		for (AeroSurface surface : surfaces) {
			condition += surface.health();
			stalled |= surface.isStalled() && surface.shape().camber() > 0.0;
		}

		for (Propeller propeller : propellers) {
			condition += propeller.health();
		}

		for (Rotor rotor : rotors) {
			condition += rotor.health();
		}

		for (PowerPlant engine : engines) {
			condition += engine.engine().health();
			hottest = Math.max(hottest, engine.engine().temperature());
		}

		double airspeed = body.velocity().minus(wind).length();
		return new FlightTelemetry(airspeed, body.position().y(), body.velocity().y(), (heading + 360.0) % 360.0,
				Math.toDegrees(rotation.pitch()), Math.toDegrees(rotation.roll()),
				engines.length > 0 ? engines[0].rpm() : 0.0, hottest, controls.throttle(), fuel, condition / parts,
				loadFactor, stalled && airspeed > 3.0 && !onGround, onGround);
	}

	public void startEngines() {
		for (PowerPlant engine : engines) {
			engine.engine().start();
		}
	}

	public void stopEngines() {
		for (PowerPlant engine : engines) {
			engine.engine().stop();
		}
	}

	/** World position of the point the design's coordinates are relative to. */
	public Vector3 origin() {
		return body.position().minus(body.rotation().toWorld(centre));
	}

	/** Balance point in the coordinates of the design. */
	public Vector3 centreOfMass() {
		return centre;
	}

	public AircraftDesign design() {
		return design;
	}

	public RigidBody body() {
		return body;
	}

	public FlightTelemetry telemetry() {
		return telemetry;
	}

	/** Hard contacts during the last step. */
	public List<Impact> impacts() {
		return List.copyOf(impacts);
	}

	public List<AeroSurface> surfaces() {
		return List.of(surfaces);
	}

	public List<Propeller> propellers() {
		return List.of(propellers);
	}

	public List<Rotor> rotors() {
		return List.of(rotors);
	}

	public List<PowerPlant> engines() {
		return List.of(engines);
	}

	public double fuel() {
		return fuel;
	}

	/** Fills the tank to the given level from 0 to 1. */
	public void setFuel(double fuel) {
		this.fuel = Math.clamp(fuel, 0.0, 1.0);
		weighFuel();
	}

	/** Share of the gas that is in the envelope of an airship. */
	public double gasLevel() {
		return gasLevel;
	}

	public void setGasLevel(double level) {
		gasLevel = Double.isNaN(level) ? LEAST_GAS : Math.clamp(level, LEAST_GAS, 1.0);
		gasTrim = gasLevel;
	}

	/** Deflection of elevators, rudders and ailerons in the pilot's sense from -1 to 1. */
	public Vector3 deflections() {
		return new Vector3(pitchDeflection, yawDeflection, rollDeflection);
	}

	public boolean isOnGround() {
		return onGround;
	}

	public double hullHealth() {
		return hullHealth;
	}

	public void setHullHealth(double hullHealth) {
		this.hullHealth = Math.clamp(hullHealth, 0.0, 1.0);
	}

	/** Running total of forces and torques in vehicle space, taken around the centre of mass. */
	private static final class Forces {
		private Vector3 force = Vector3.ZERO;
		private Vector3 torque = Vector3.ZERO;

		void add(Vector3 value) {
			force = force.plus(value);
		}

		void addTorque(Vector3 value) {
			torque = torque.plus(value);
		}

		void addAt(Vector3 offset, Vector3 value) {
			force = force.plus(value);
			torque = torque.plus(offset.cross(value));
		}
	}
}

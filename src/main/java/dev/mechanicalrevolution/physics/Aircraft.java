package dev.mechanicalrevolution.physics;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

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
	private static final double DEADLY_IMPACT_SPEED = 18.0;
	private static final double TYRE_GRIP = 0.8;
	private static final double BRAKE_GRIP = 0.6;
	private static final double HULL_GRIP = 0.55;
	/** Fastest spin in rad/s. A real airframe would have come apart long before. */
	private static final double MAX_SPIN = 20.0;
	/** Speed in m/s below which friction fades out, which keeps a parked vehicle from trembling. */
	private static final double GRIP_SPEED = 0.25;

	/** A hard contact with the ground. */
	public record Impact(Vector3 worldPosition, double speed, double damage) {
	}

	private final AircraftDesign design;
	private final AeroSurface[] surfaces;
	private final Propeller[] propellers;
	private final Rotor[] rotors;
	private final PowerPlant[] engines;
	private final double[] surfaceSigns;
	private final double[] rotorSigns;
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
	private double loadFactor;
	private boolean onGround;
	private final boolean[] touching;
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
		this.engines = design.engines().stream().map(this::createEngine).toArray(PowerPlant[]::new);
		this.surfaceSigns = new double[surfaces.length];
		this.rotorSigns = new double[rotors.length];
		this.touching = new boolean[design.hull().contacts().size() + design.wheels().size()];
		this.fuel = Math.clamp(fuel, 0.0, 1.0);
		this.weighedFuel = this.fuel;

		MassProperties mass = design.loaded(this.fuel);
		this.body = new RigidBody(mass.mass(), mass.inertia());
		this.centre = mass.centre();
		body.setPosition(centre);
		findControlDirections();
		telemetry = readInstruments(FlightControls.NEUTRAL, Vector3.ZERO);
	}

	private PowerPlant createEngine(AircraftDesign.EngineMount mount) {
		List<DrivenRotor> driven = new ArrayList<>();
		mount.propellers().forEach(index -> driven.add(propellers[index]));
		mount.rotors().forEach(index -> driven.add(rotors[index]));
		return new PowerPlant(new CombustionEngine(mount.design()), mount.inertia(), driven, !mount.rotors().isEmpty());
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
		loadFactor = forces.force.y() / (body.mass() * Atmosphere.GRAVITY);
		addGround(forces, controls, rotation, terrain);
		forces.add(rotation.toBody(Vector3.UP.times(-body.mass() * settings.gravity())));

		body.step(rotation.toWorld(forces.force), forces.torque, addedMass, dt);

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
			double collective = main ? controls.throttle() : 0.5 + 0.5 * rotorSigns[i] * yawDeflection;
			rotor.update(airflow.plus(rate.cross(offset)), density, rate, collective, main ? -pitchDeflection : 0.0,
					main ? -rollDeflection : 0.0, height + offset.y(), dt);
		}

		double fuelEnergy = fuel * design.tank().capacity();
		double airspeed = airflow.length();

		for (PowerPlant engine : engines) {
			double burned = engine.step(dt, controls.throttle(), airspeed, density / Atmosphere.SEA_LEVEL_DENSITY,
					fuelEnergy);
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
			double lift = cell.volume() * cell.liftPerCubic() * ratio * settings.gravity() * hullHealth;
			total.addAt(cell.position().minus(centre), rotation.toBody(Vector3.UP.times(lift)));
			addedMass += 0.5 * density * cell.volume();
		}

		return addedMass;
	}

	private void addGround(Forces total, FlightControls controls, Rotation rotation, Terrain terrain) {
		onGround = false;
		int index = 0;
		List<AircraftDesign.Wheel> wheels = design.wheels();

		for (AircraftDesign.Wheel wheel : wheels) {
			double steering = wheel.steered() ? -0.6 * controls.yaw() * steeringDirection(wheel) : 0.0;
			Vector3 heading = rotation.toWorld(new Vector3(Math.sin(steering), 0, Math.cos(steering)));
			double brake = wheel.steered() ? 0.0 : controls.brake() * BRAKE_GRIP;
			touchGround(total, index++, wheel.position(), wheel.travel(), 0.3 * wheel.travel(), wheels.size(), heading,
					Math.min(TYRE_GRIP, wheel.rolling() + brake), Math.max(TYRE_GRIP, wheel.rolling()),
					SAFE_WHEEL_IMPACT_SPEED, rotation, terrain);
		}

		Vector3 forward = rotation.toWorld(Vector3.FORWARD);

		for (Vector3 contact : design.hull().contacts()) {
			touchGround(total, index++, contact, 0.5, 0.05, 4, forward, HULL_GRIP, HULL_GRIP, SAFE_IMPACT_SPEED,
					rotation, terrain);
		}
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
			Vector3 heading, double gripAlong, double gripAcross, double safeSpeed, Rotation rotation, Terrain terrain) {
		Vector3 offset = point.minus(centre);
		Vector3 world = body.toWorldPoint(offset);
		double depth = terrain.surfaceHeight(world.x(), world.y() + travel + 0.5, world.z()) - world.y();

		if (!(depth > 0.0)) {
			touching[index] = false;
			return;
		}

		Vector3 velocity = body.velocityAt(offset);
		double sinking = -velocity.y();
		double carried = body.mass() / sharing;
		double weight = carried * Atmosphere.GRAVITY;
		double spring = weight / sag;
		double damper = 1.1 * Math.sqrt(spring * carried);
		double force = spring * depth + damper * sinking;

		if (depth > travel) {
			force += 6.0 * spring * (depth - travel);
		}

		force = Math.clamp(force, 0.0, 25.0 * weight);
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

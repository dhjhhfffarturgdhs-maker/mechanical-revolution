package dev.mechanicalrevolution.physics;

import java.util.List;

import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.power.CombustionEngine;

/**
 * Movement of a whole train along its rails. The rails take care of everything sideways, so only one speed is left: what the
 * engines pull, minus friction, brakes and the weight on slopes.
 */
public final class TrainMotion {
	/** Rolling resistance of steel wheels as a share of the weight. */
	private static final double ROLLING = 0.004;
	private static final double DRAG_AREA = 2.6;
	private static final double SERVICE_BRAKE = 3.0;
	private static final double EMERGENCY_BRAKE = 6.0;
	private static final double ENGINE_INERTIA = 0.8;
	/** Slower than this a train without power is held by its parking brake. */
	private static final double PARKING = 0.12;

	private final double mass;
	private final double capacity;
	private final List<WheelDrive> drives;
	private final List<PowerPlant> engines;

	private double speed;
	private double fuel;

	/**
	 * @param mass     of all cars in kg
	 * @param engines  all engines on board
	 * @param capacity energy in joules of full tanks
	 */
	public TrainMotion(double mass, List<CombustionEngine.Design> engines, double capacity) {
		this.mass = mass;
		this.capacity = capacity;
		drives = engines.stream().map(WheelDrive::new).toList();
		this.engines = drives.stream().map(drive -> new PowerPlant(new CombustionEngine(engines.get(drives.indexOf(drive))), ENGINE_INERTIA, List.of(drive), false))
				.toList();
	}

	/** Force in newtons all engines can bring to the rails at a speed. */
	public static double pull(List<CombustionEngine.Design> engines, double speed) {
		return engines.stream().mapToDouble(engine -> WheelDrive.force(engine, speed)).sum();
	}

	/** Steepness, as sine of the angle, that the engines can master from a standstill. */
	public static double climb(double mass, List<CombustionEngine.Design> engines) {
		return pull(engines, 0) / (mass * Atmosphere.GRAVITY) - ROLLING;
	}

	/** Highest speed in m/s on level track. */
	public static double topSpeed(double mass, List<CombustionEngine.Design> engines) {
		double result = 0;

		while (result < WheelDrive.TOP_SPEED && pull(engines, result) > resistance(mass, result)) {
			result += 0.5;
		}

		return result;
	}

	private static double resistance(double mass, double speed) {
		return ROLLING * mass * Atmosphere.GRAVITY + 0.5 * Atmosphere.SEA_LEVEL_DENSITY * DRAG_AREA * speed * speed;
	}

	/**
	 * Moves the train on.
	 *
	 * @param wish            -1 is full power backward, 1 full power forward
	 * @param brake           from 0 to 1
	 * @param downhill        share of the weight that pulls forward: the mean sine of the slopes below all cars
	 * @param limit           speed in m/s that must not be exceeded; the train brakes by itself
	 * @param fuelConsumption factor from the settings
	 * @return way in metres, negative backward
	 */
	public double step(double dt, double wish, double brake, double downhill, double limit, double fuelConsumption) {
		boolean against = wish * speed < 0;
		// Close to the limit the accelerator goes back. Whoever wants to go the other way has to stop first.
		double demand = against ? 0 : wish * Math.clamp((limit - Math.abs(speed)) / 0.8, 0.0, 1.0);
		double energy = fuel * capacity;
		double force = downhill * mass * Atmosphere.GRAVITY;

		for (int index = 0; index < engines.size(); index++) {
			WheelDrive drive = drives.get(index);
			// The gearbox of a train has the same steps in both directions.
			drive.accelerate(Math.abs(demand), Math.abs(speed));
			force += Math.signum(demand) * drive.force(speed);
			double used = engines.get(index).step(dt, drive.throttle(), Math.abs(speed), 1.0, energy);
			energy = Math.max(0.0, energy - used * fuelConsumption);
		}

		fuel = capacity > 0 ? energy / capacity : 0;
		double before = speed;
		speed += dt * force / mass;

		// The brakes also hold the train back until its engines are strong enough for a slope.
		double brakes = against || wish != 0 && before == 0 && wish * force < 0 ? 1.0 : Math.clamp(brake, 0.0, 1.0);
		double friction = resistance(mass, before) / mass + brakes * (SERVICE_BRAKE + Math.abs(downhill) * Atmosphere.GRAVITY);
		double tooFast = Math.abs(speed) - limit;
		double slowed = dt * friction + (tooFast > 0 ? Math.min(tooFast, dt * EMERGENCY_BRAKE) : 0);
		speed = Math.abs(speed) <= slowed ? 0 : speed - Math.signum(speed) * slowed;

		if (demand == 0 && Math.abs(speed) < PARKING && Math.abs(before) < PARKING) {
			speed = 0;
		}

		return dt * (before + speed) / 2;
	}

	/** Stops at once, for example at the end of the track. */
	public void halt() {
		speed = 0;
	}

	public double mass() {
		return mass;
	}

	/** Forward speed in m/s. */
	public double speed() {
		return speed;
	}

	public void setSpeed(double speed) {
		this.speed = Double.isFinite(speed) ? speed : 0;
	}

	public double fuel() {
		return fuel;
	}

	/** Fills the tanks from 0 to 1. */
	public void setFuel(double share) {
		fuel = Math.clamp(share, 0.0, 1.0);
	}

	public void startEngines() {
		engines.forEach(engine -> engine.engine().start());
	}

	public void stopEngines() {
		engines.forEach(engine -> engine.engine().stop());
	}

	public boolean hasEngines() {
		return !engines.isEmpty();
	}

	public boolean isRunning() {
		return engines.stream().map(PowerPlant::engine).anyMatch(engine -> engine.state() == CombustionEngine.State.RUNNING
				|| engine.state() == CombustionEngine.State.STARTING);
	}

	/** Speed of the first engine in RPM. */
	public double engineRpm() {
		return engines.isEmpty() ? 0 : engines.getFirst().rpm();
	}

	public double hottest() {
		return engines.stream().mapToDouble(engine -> engine.engine().temperature()).max().orElse(20);
	}

	/** Position of the accelerator the engines feel. */
	public double throttle() {
		return drives.stream().mapToDouble(WheelDrive::throttle).max().orElse(0);
	}

	/** Engine speed in RPM below which it would stall. Only used to restore running engines. */
	public void resumeRunning() {
		for (int index = 0; index < engines.size(); index++) {
			CombustionEngine.Design design = engines.get(index).engine().design();
			engines.get(index).restore(RotationUnits.rpmToRadPerSecond(design.idleRpm()), true, 80, 1);
		}
	}
}

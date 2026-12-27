package dev.mechanicalrevolution.power;

import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.mechanics.TorqueSource;

/**
 * A piston engine burning liquid fuel. Used both for machines on the ground and for aircraft.
 *
 * <p>It has to be started, keeps itself running at idle, stalls when it is lugged down too far, burns fuel in
 * proportion to the work it does, and overheats without enough cooling air.
 */
public final class CombustionEngine implements TorqueSource {
	private static final double AMBIENT = 20.0;
	private static final double WORKING_TEMPERATURE = 90.0;
	private static final double OVERHEATING = 125.0;
	private static final double SEIZING = 160.0;
	private static final double STARTER_SECONDS = 1.2;
	private static final double IDLE_FUEL_SHARE = 0.06;
	/** Share of the fuel energy that reaches the crankshaft. */
	private static final double EFFICIENCY = 0.32;
	/** Share of the fuel energy that has to be carried away by the cooling. */
	private static final double WASTE_HEAT_SHARE = 0.28;

	/**
	 * @param maxTorque  best torque in N·m
	 * @param idleRpm    speed the engine keeps on its own
	 * @param torqueRpm  speed up to which it delivers its best torque
	 * @param maxRpm     speed at which the limiter cuts in
	 * @param heatMass   heat capacity in J/K; large blocks warm up slowly
	 * @param cooling    heat given off per degree in W/K at full cooling airflow
	 */
	public record Design(double maxTorque, double idleRpm, double torqueRpm, double maxRpm, double heatMass,
			double cooling) {
		public Design {
			if (!(maxTorque > 0.0 && idleRpm > 0.0 && torqueRpm > idleRpm && maxRpm > torqueRpm && heatMass > 0.0
					&& cooling > 0.0)) {
				throw new IllegalArgumentException("Engine needs positive values and idle < torque < max speed");
			}
		}

		/** Highest power in watts. */
		public double peakPower() {
			double best = 0.0;

			for (double rpm = torqueRpm; rpm <= maxRpm; rpm += (maxRpm - torqueRpm) / 32.0) {
				double omega = RotationUnits.rpmToRadPerSecond(rpm);
				best = Math.max(best, maxTorque * fullThrottleShare(rpm) * omega);
			}

			return best;
		}

		/** Temperature in °C the engine settles at when it works as hard as it can with full cooling airflow. */
		public double fullLoadTemperature() {
			double fuelPower = (peakPower() + idlePower()) / EFFICIENCY;
			// Below the working temperature the thermostat holds the heat back.
			return Math.max(WORKING_TEMPERATURE, AMBIENT + fuelPower * WASTE_HEAT_SHARE / cooling);
		}

		double idlePower() {
			return IDLE_FUEL_SHARE * maxTorque * RotationUnits.rpmToRadPerSecond(torqueRpm);
		}

		double fullThrottleShare(double rpm) {
			return Math.clamp((maxRpm - rpm) / (maxRpm - torqueRpm), 0.0, 1.0);
		}
	}

	/** Whether the engine is running and, if not, why. */
	public enum State {
		OFF,
		STARTING,
		RUNNING,
		OUT_OF_FUEL,
		STALLED,
		SEIZED
	}

	private final Design design;
	private State state = State.OFF;
	private double throttle;
	private double temperature = AMBIENT;
	private double starterTime;
	private double health = 1.0;
	private double airDensityRatio = 1.0;
	private int direction = 1;

	public CombustionEngine(Design design) {
		this.design = design;
	}

	/** Engages the starter. Does nothing while running or after the engine has seized. */
	public void start() {
		if (state != State.RUNNING && state != State.STARTING && state != State.SEIZED) {
			state = State.STARTING;
			starterTime = 0.0;
		}
	}

	public void stop() {
		if (state != State.SEIZED) {
			state = State.OFF;
		}
	}

	public void setThrottle(double throttle) {
		this.throttle = Math.clamp(throttle, 0.0, 1.0);
	}

	public void setDirection(int direction) {
		this.direction = direction < 0 ? -1 : 1;
	}

	/** Thin air at altitude means less oxygen and less torque. {@code 1} is sea level. */
	public void setAirDensityRatio(double ratio) {
		this.airDensityRatio = Math.clamp(ratio, 0.0, 1.2);
	}

	/** Condition from 0 (scrap) to 1 (new). A damaged engine is weaker. */
	public void setHealth(double health) {
		this.health = Math.clamp(health, 0.0, 1.0);
	}

	/**
	 * Advances fuel use, temperature and the starting sequence.
	 *
	 * @param omega         current crankshaft speed in rad/s
	 * @param fuelEnergy    energy in joules left in the tank
	 * @param coolingEffort cooling air or water from 0 (none) to 1 (full)
	 * @return energy in joules taken from the tank during this step
	 */
	public double step(double dt, double omega, double fuelEnergy, double coolingEffort) {
		double rpm = Math.abs(RotationUnits.radPerSecondToRpm(omega));
		double burned = 0.0;

		if (state == State.STARTING) {
			starterTime += dt;

			if (fuelEnergy <= 0.0) {
				state = State.OUT_OF_FUEL;
			} else if (starterTime >= STARTER_SECONDS && rpm >= 0.4 * design.idleRpm()) {
				state = State.RUNNING;
			} else if (starterTime >= 4.0 * STARTER_SECONDS) {
				// Something heavy holds the shaft and the starter gives up.
				state = State.STALLED;
			}
		} else if (state == State.RUNNING) {
			double work = Math.abs(torque(omega) * omega) * dt;
			burned = Math.min(fuelEnergy, (work + design.idlePower() * dt) / EFFICIENCY);

			if (fuelEnergy <= burned) {
				state = State.OUT_OF_FUEL;
			} else if (rpm < 0.35 * design.idleRpm()) {
				state = State.STALLED;
			}
		}

		updateTemperature(dt, burned, Math.clamp(coolingEffort, 0.0, 1.0));
		return burned;
	}

	private void updateTemperature(double dt, double burned, double coolingEffort) {
		// The thermostat keeps a cold engine from being cooled any further.
		double thermostat = Math.clamp((temperature - 60.0) / (WORKING_TEMPERATURE - 60.0), 0.1, 1.0);
		double conductance = design.cooling() * thermostat * (0.12 + 0.88 * coolingEffort);
		double decay = Math.exp(-conductance * dt / design.heatMass());
		temperature = AMBIENT + (temperature - AMBIENT) * decay + burned * WASTE_HEAT_SHARE / design.heatMass();

		if (temperature > OVERHEATING) {
			health = Math.max(0.0, health - dt * 0.004 * (temperature - OVERHEATING) / 10.0);
		}

		if (temperature > SEIZING || health <= 0.0) {
			state = State.SEIZED;
		}
	}

	@Override
	public double torque(double omega) {
		double rpm = direction * RotationUnits.radPerSecondToRpm(omega);

		if (state == State.STARTING) {
			// The starter motor turns the engine over to a little above idle speed.
			return direction * 0.25 * design.maxTorque() * Math.clamp(1.0 - rpm / (1.1 * design.idleRpm()), 0.0, 1.0);
		}

		if (state != State.RUNNING) {
			return 0.0;
		}

		double available = design.maxTorque() * design.fullThrottleShare(rpm) * airDensityRatio * conditionFactor();
		double idleGovernor = Math.clamp((1.15 * design.idleRpm() - rpm) / (0.3 * design.idleRpm()), 0.0, 1.0);
		return direction * available * Math.max(throttle, idleGovernor);
	}

	/** Torque in N·m with the throttle wide open, without looking at the direction. */
	public double fullThrottleTorque(double omega) {
		if (state != State.RUNNING) {
			return 0.0;
		}

		double rpm = direction * RotationUnits.radPerSecondToRpm(omega);
		return design.maxTorque() * design.fullThrottleShare(rpm) * airDensityRatio * conditionFactor();
	}

	/** Restores the state from a save file. */
	public void restore(boolean running, double temperature, double health) {
		this.temperature = Math.clamp(temperature, AMBIENT, SEIZING);
		this.health = Math.clamp(health, 0.0, 1.0);
		this.state = this.health <= 0.0 ? State.SEIZED : running ? State.RUNNING : State.OFF;
	}

	/** Damage and overheating both cost power. */
	private double conditionFactor() {
		double heat = Math.clamp((SEIZING - temperature) / (SEIZING - OVERHEATING), 0.0, 1.0);
		return (0.25 + 0.75 * health) * (0.4 + 0.6 * heat);
	}

	@Override
	public double maxTorque() {
		return switch (state) {
			case RUNNING -> design.maxTorque() * airDensityRatio * conditionFactor();
			case STARTING -> 0.25 * design.maxTorque();
			default -> 0.0;
		};
	}

	@Override
	public int direction() {
		return state == State.RUNNING || state == State.STARTING ? direction : 0;
	}

	public Design design() {
		return design;
	}

	public State state() {
		return state;
	}

	public double throttle() {
		return throttle;
	}

	public double temperature() {
		return temperature;
	}

	public double health() {
		return health;
	}

	public boolean isOverheating() {
		return temperature > OVERHEATING;
	}
}

package dev.mechanicalrevolution.physics;

import java.util.List;

import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.power.CombustionEngine;

/** One engine together with everything it turns. */
public final class PowerPlant {
	private final CombustionEngine engine;
	private final double engineInertia;
	private final List<DrivenRotor> driven;
	private final boolean governed;

	private double omega;

	/**
	 * @param engineInertia moment of inertia of crankshaft and flywheel in kg·m²
	 * @param driven        propellers and rotors on this engine
	 * @param governed      true for helicopters, where the engine keeps the rotor speed constant by itself
	 */
	PowerPlant(CombustionEngine engine, double engineInertia, List<DrivenRotor> driven, boolean governed) {
		this.engine = engine;
		this.engineInertia = engineInertia;
		this.driven = List.copyOf(driven);
		this.governed = governed;
	}

	/**
	 * Advances engine speed, temperature and fuel use.
	 *
	 * @param throttle position of the engine lever
	 * @param airspeed speed of the cooling air in m/s
	 * @return energy in joules taken from the tank
	 */
	double step(double dt, double throttle, double airspeed, double densityRatio, double fuelEnergy) {
		double ratedOmega = RotationUnits.rpmToRadPerSecond(engine.design().torqueRpm());

		if (governed) {
			engine.setThrottle((1.03 - omega / ratedOmega) * 25.0);
		} else {
			engine.setThrottle(throttle);
		}

		engine.setAirDensityRatio(densityRatio);
		double propWash = 0.5 * Math.min(1.0, omega / ratedOmega);
		double used = engine.step(dt, omega, fuelEnergy, 0.15 + propWash + airspeed / 40.0);

		double inertia = engineInertia;

		for (DrivenRotor rotor : driven) {
			inertia += rotor.gearRatio() * rotor.gearRatio() * rotor.inertia();
		}

		// Linearised implicit step: stable even for a light propeller on a strong engine.
		double net = netTorque(omega);
		double slope = Math.min(0.0, (netTorque(omega + 0.5) - net) / 0.5);
		omega = Math.max(0.0, omega + dt * net / (inertia - dt * slope));

		for (DrivenRotor rotor : driven) {
			rotor.setOmega(omega * rotor.gearRatio());
		}

		return used;
	}

	private double netTorque(double atOmega) {
		double torque = engine.torque(atOmega);

		if (!governed && engine.state() != CombustionEngine.State.RUNNING) {
			// A dead engine holds the propeller back. Helicopters have a freewheel for that reason.
			torque -= 0.06 * engine.design().maxTorque() * Math.min(1.0, atOmega / 20.0);
		}

		for (DrivenRotor rotor : driven) {
			torque -= rotor.gearRatio() * rotor.resistingTorque(atOmega * rotor.gearRatio());
		}

		return torque;
	}

	/** Continues where another engine of the same kind left off. */
	void resume(PowerPlant other) {
		restore(other.omega, other.engine.state() == CombustionEngine.State.RUNNING, other.engine.temperature(), other.engine.health());
	}

	/** Restores speed in rad/s and condition from a save file. */
	public void restore(double speed, boolean running, double temperature, double health) {
		omega = Double.isFinite(speed) ? Math.max(0.0, speed) : 0.0;
		engine.restore(running, temperature, health);

		for (DrivenRotor rotor : driven) {
			rotor.setOmega(omega * rotor.gearRatio());
		}
	}

	public CombustionEngine engine() {
		return engine;
	}

	/** Engine speed in rad/s. */
	public double omega() {
		return omega;
	}

	public double rpm() {
		return RotationUnits.radPerSecondToRpm(omega);
	}
}

package dev.mechanicalrevolution.power;

import dev.mechanicalrevolution.mechanics.TorqueSource;

/** A double-acting piston engine fed by a {@link SteamBoiler}. Its strength follows the boiler pressure. */
public final class SteamEngine implements TorqueSource {
	private static final double PASCAL_PER_BAR = 1.0e5;
	private static final double MECHANICAL_EFFICIENCY = 0.8;

	private final SteamBoiler boiler;
	private final double displacement;
	private final double ratedRpm;
	private final GovernedSource governor = new GovernedSource();

	/**
	 * @param displacement steam volume in m³ used per revolution
	 * @param ratedRpm     speed the governor holds
	 */
	public SteamEngine(SteamBoiler boiler, double displacement, double ratedRpm) {
		this.boiler = boiler;
		this.displacement = displacement;
		this.ratedRpm = ratedRpm;
	}

	/**
	 * Advances boiler and engine.
	 *
	 * @param omega     current speed of the engine shaft in rad/s
	 * @param regulator opening of the steam valve from 0 to 1
	 * @param direction direction selected with the reversing lever
	 */
	public void step(double dt, double firePower, double omega, double regulator, int direction) {
		double opening = Math.clamp(regulator, 0.0, 1.0);
		double fullTorque = fullTorque() * opening;
		governor.set(ratedRpm, fullTorque, fullTorque > 0.0 ? direction : 0);

		// The governor throttles the steam, so a lightly loaded engine also uses less of it.
		double effort = fullTorque > 0.0 ? Math.abs(governor.torque(omega)) / fullTorque : 0.0;
		double steam = displacement * Math.abs(omega) / (2.0 * Math.PI) * opening * effort;
		boiler.step(dt, firePower, boiler.pressure() > 1.0 ? steam : 0.0);
	}

	/** Torque in N·m at the current pressure with the valve wide open. */
	public double fullTorque() {
		return torqueAt(boiler.pressure(), displacement);
	}

	/** Torque in N·m of an engine that uses the given volume of steam in m³ per revolution. */
	public static double torqueAt(double pressure, double displacement) {
		return (pressure - 1.0) * PASCAL_PER_BAR * displacement / (2.0 * Math.PI) * MECHANICAL_EFFICIENCY;
	}

	public SteamBoiler boiler() {
		return boiler;
	}

	@Override
	public double torque(double omega) {
		return governor.torque(omega);
	}

	@Override
	public double maxTorque() {
		return governor.maxTorque();
	}

	@Override
	public int direction() {
		return governor.direction();
	}
}

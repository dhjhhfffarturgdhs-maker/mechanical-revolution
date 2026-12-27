package dev.mechanicalrevolution.power;

/**
 * A fire-tube boiler: burning fuel heats the water, hot water builds up pressure, and the engine draws steam.
 *
 * <p>Pressure follows the temperature of the water ({@code bar = (°C / 100)⁴}, a well-known approximation for
 * saturated steam). A full boiler takes longer to heat but rides out short breaks in firing.
 */
public final class SteamBoiler {
	private static final double WATER_HEAT = 4186.0;
	private static final double EVAPORATION_HEAT = 2.1e6;
	private static final double AMBIENT = 20.0;
	private static final double HEAT_LOSS = 9.0;
	private static final double FIREBOX_EFFICIENCY = 0.72;
	/** Steam density in kg/m³ for each bar of pressure. */
	private static final double STEAM_DENSITY = 0.52;
	/** Fraction of the tank below which the fire tubes run dry. */
	private static final double LOW_WATER = 0.15;
	private static final double DRY_HEATING = 14.0;
	private static final double DAMAGE_TEMPERATURE = 260.0;

	private final double waterCapacity;
	private final double reliefPressure;

	private double water;
	private double temperature = AMBIENT;
	private double tubeTemperature = AMBIENT;
	private boolean venting;

	/**
	 * @param waterCapacity  kilograms (litres) of water the boiler holds
	 * @param reliefPressure pressure in bar at which the safety valve opens
	 */
	public SteamBoiler(double waterCapacity, double reliefPressure) {
		if (!(waterCapacity > 0.0) || !(reliefPressure > 1.0)) {
			throw new IllegalArgumentException("Boiler needs a tank and a relief pressure above 1 bar");
		}

		this.waterCapacity = waterCapacity;
		this.reliefPressure = reliefPressure;
	}

	/** Adds water and returns how much fitted in. Cold water cools the boiler down. */
	public double fill(double kilograms) {
		double added = Math.clamp(kilograms, 0.0, waterCapacity - water);

		if (added > 0.0) {
			temperature = (temperature * water + AMBIENT * added) / (water + added);
			water += added;
		}

		return added;
	}

	/**
	 * Advances the boiler.
	 *
	 * @param firePower   heat released by the burning fuel in watts
	 * @param steamVolume volume of steam in m³ per second the engine takes at the current pressure
	 */
	public void step(double dt, double firePower, double steamVolume) {
		venting = false;
		double heat = firePower * FIREBOX_EFFICIENCY - HEAT_LOSS * (temperature - AMBIENT);

		if (isLowOnWater() && firePower > 0.0) {
			// Bare tubes glow instead of passing their heat on.
			tubeTemperature += DRY_HEATING * dt;
			heat *= 0.3;
		} else {
			tubeTemperature += (temperature - tubeTemperature) * Math.min(1.0, dt);
		}

		double drawn = Math.min(water, steamVolume * STEAM_DENSITY * pressure() * dt);
		water -= drawn;

		if (water > 1.0e-6) {
			temperature += (heat * dt - drawn * EVAPORATION_HEAT) / (water * WATER_HEAT);
			temperature = Math.max(AMBIENT, temperature);
		} else {
			water = 0.0;
			temperature += (AMBIENT - temperature) * Math.min(1.0, 0.2 * dt);
		}

		if (pressure() > reliefPressure) {
			venting = true;
			double relieved = 100.0 * Math.pow(reliefPressure, 0.25);
			double vented = Math.min(water, (temperature - relieved) * water * WATER_HEAT / EVAPORATION_HEAT);
			water -= vented;
			temperature = relieved;
		}
	}

	/** Absolute pressure in bar. Outside air is 1 bar, so there is only useful pressure above that. */
	public double pressure() {
		if (water <= 0.0 || temperature <= 100.0) {
			return 1.0;
		}

		double hundreds = temperature / 100.0;
		return hundreds * hundreds * hundreds * hundreds;
	}

	public double temperature() {
		return temperature;
	}

	public double water() {
		return water;
	}

	public double waterCapacity() {
		return waterCapacity;
	}

	public double reliefPressure() {
		return reliefPressure;
	}

	public boolean isVenting() {
		return venting;
	}

	public boolean isLowOnWater() {
		return water < LOW_WATER * waterCapacity;
	}

	/** Whether firing without water has overheated the tubes. The boiler needs repairs. */
	public boolean isDamaged() {
		return tubeTemperature > DAMAGE_TEMPERATURE;
	}

	/** Restores the state from a save file. */
	public void restore(double water, double temperature, double tubeTemperature) {
		this.water = Math.clamp(water, 0.0, waterCapacity);
		this.temperature = Math.max(AMBIENT, temperature);
		this.tubeTemperature = Math.max(AMBIENT, tubeTemperature);
	}

	public double tubeTemperature() {
		return tubeTemperature;
	}
}

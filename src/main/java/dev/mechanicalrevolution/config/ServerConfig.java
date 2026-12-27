package dev.mechanicalrevolution.config;

import java.util.EnumMap;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.fabricmc.loader.api.FabricLoader;

import dev.mechanicalrevolution.mechanics.NetworkSettings;
import dev.mechanicalrevolution.physics.Atmosphere;
import dev.mechanicalrevolution.physics.FlightSettings;

/**
 * Rules of the server, stored in {@code config/mechanical_revolution-server.json} and read when the game starts. In single
 * player the same file applies.
 */
public final class ServerConfig implements ConfigFile.Content {
	/** Numbers an administrator can change, with their default value and allowed range. */
	public enum Option {
		MACHINE_SPEED("machineSpeed", 1.0, 0.1, 20.0),
		POWER_GENERATION("powerGeneration", 1.0, 0.1, 20.0),
		STRESS_LIMIT("stressLimit", 1.0, 0.2, 10.0),
		FUEL_CONSUMPTION("fuelConsumption", 1.0, 0.0, 20.0),
		CONVEYOR_SPEED("conveyorSpeed", 1.0, 0.1, 5.0),
		FLUID_FLOW("fluidFlow", 1.0, 0.1, 10.0),
		EFFECT_RANGE("effectRange", 32, 0, 64),
		MAX_CONTRAPTION_BLOCKS("maxContraptionBlocks", 512, 1, 4096),
		MAX_AIRCRAFT_BLOCKS("maxAircraftBlocks", 1024, 8, 4096),
		AIRCRAFT_LIFT("aircraftLift", 1.0, 0.1, 10.0),
		AIRCRAFT_DRAG("aircraftDrag", 1.0, 0.0, 10.0),
		AIRCRAFT_GRAVITY("aircraftGravity", 1.0, 0.1, 3.0),
		AIRCRAFT_MAX_SPEED("aircraftMaxSpeed", 60.0, 10.0, 120.0),
		TRAIN_SPEED("trainSpeed", 20.0, 2.0, 25.0);

		private final String key;
		private final double standard;
		private final double min;
		private final double max;

		Option(String key, double standard, double min, double max) {
			this.key = key;
			this.standard = standard;
			this.min = min;
			this.max = max;
		}
	}

	private static ConfigFile<ServerConfig> file;

	private final Map<Option, Double> values = new EnumMap<>(Option.class);
	private boolean overloadProtection = true;
	private boolean partsBreak = true;
	private boolean crashDamage = true;
	private boolean electronicsNeedPower = true;

	private ServerConfig() {
		for (Option option : Option.values()) {
			values.put(option, option.standard);
		}
	}

	public static ServerConfig get() {
		if (file == null) {
			file = new ConfigFile<>(FabricLoader.getInstance().getConfigDir().resolve("mechanical_revolution-server.json"),
					new ServerConfig());
			file.load();
		}

		return file.content();
	}

	public double get(Option option) {
		return values.get(option);
	}

	/** Whether worn out shafts and gears break. */
	public boolean partsBreak() {
		return partsBreak;
	}

	/** Whether crashes damage aircraft and hurt their crew. */
	public boolean crashDamage() {
		return crashDamage;
	}

	/** Whether screens, packers and cameras have to be connected to an accumulator. */
	public boolean electronicsNeedPower() {
		return electronicsNeedPower;
	}

	public NetworkSettings networkSettings() {
		NetworkSettings standard = NetworkSettings.DEFAULT;
		return new NetworkSettings(get(Option.STRESS_LIMIT), standard.overloadGraceTicks(), standard.tripCooldownTicks(),
				overloadProtection, true, standard.wearSecondsAtDouble());
	}

	public FlightSettings flightSettings() {
		FlightSettings standard = FlightSettings.DEFAULT;
		return new FlightSettings(standard.substeps(), Atmosphere.GRAVITY * get(Option.AIRCRAFT_GRAVITY),
				get(Option.AIRCRAFT_LIFT), get(Option.AIRCRAFT_DRAG), standard.torqueReaction(),
				standard.fuelConsumption() * get(Option.FUEL_CONSUMPTION), get(Option.AIRCRAFT_MAX_SPEED));
	}

	@Override
	public void read(JsonObject json) {
		for (Option option : Option.values()) {
			if (json.get(option.key) instanceof JsonPrimitive value && value.isNumber()) {
				values.put(option, Math.clamp(value.getAsDouble(), option.min, option.max));
			}
		}

		overloadProtection = readFlag(json, "overloadProtection", overloadProtection);
		partsBreak = readFlag(json, "partsBreak", partsBreak);
		crashDamage = readFlag(json, "crashDamage", crashDamage);
		electronicsNeedPower = readFlag(json, "electronicsNeedPower", electronicsNeedPower);
	}

	private static boolean readFlag(JsonObject json, String key, boolean standard) {
		return json.get(key) instanceof JsonPrimitive value && value.isBoolean() ? value.getAsBoolean() : standard;
	}

	@Override
	public void write(JsonObject json) {
		values.forEach((option, value) -> json.addProperty(option.key, value));
		json.addProperty("overloadProtection", overloadProtection);
		json.addProperty("partsBreak", partsBreak);
		json.addProperty("crashDamage", crashDamage);
		json.addProperty("electronicsNeedPower", electronicsNeedPower);
	}
}

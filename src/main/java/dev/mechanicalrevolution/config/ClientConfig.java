package dev.mechanicalrevolution.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import dev.mechanicalrevolution.localization.LanguageChoice;

/**
 * Personal settings of a player, stored in {@code config/mechanical_revolution-client.json}.
 *
 * <p>Every entry is read on its own. A missing or misspelled value only resets that entry, never the whole file.
 */
public final class ClientConfig implements ConfigFile.Content {
	private LanguageChoice language = LanguageChoice.AUTO;
	private boolean itemExplanations = true;
	private boolean tiltCamera = true;
	private int machineVolume = 100;
	private int particles = 100;
	private int cameraSmoothness = 50;

	/** Language of all texts of this mod. */
	public LanguageChoice language() {
		return language;
	}

	public void setLanguage(LanguageChoice language) {
		this.language = language;
	}

	/** Whether items show a short explanation below their name. */
	public boolean itemExplanations() {
		return itemExplanations;
	}

	public void setItemExplanations(boolean itemExplanations) {
		this.itemExplanations = itemExplanations;
	}

	/** Whether the view of people on board banks together with an aircraft. */
	public boolean tiltsCamera() {
		return tiltCamera;
	}

	public void setTiltCamera(boolean tiltCamera) {
		this.tiltCamera = tiltCamera;
	}

	/** Loudness of all machines and engines in percent. */
	public int machineVolume() {
		return machineVolume;
	}

	public void setMachineVolume(int machineVolume) {
		this.machineVolume = machineVolume;
	}

	/** Amount of steam, smoke, sparks and splinters in percent. */
	public int particles() {
		return particles;
	}

	public void setParticles(int particles) {
		this.particles = particles;
	}

	/** How much time per tick the pictures of cameras may take, in percent of the most that makes sense. */
	public int cameraSmoothness() {
		return cameraSmoothness;
	}

	public void setCameraSmoothness(int cameraSmoothness) {
		this.cameraSmoothness = cameraSmoothness;
	}

	private static int percent(JsonObject json, String key, int standard) {
		return json.get(key) instanceof JsonPrimitive value && value.isNumber() ? Math.clamp(value.getAsInt(), 0, 100) : standard;
	}

	private static boolean flag(JsonObject json, String key, boolean standard) {
		return json.get(key) instanceof JsonPrimitive value && value.isBoolean() ? value.getAsBoolean() : standard;
	}

	@Override
	public void read(JsonObject json) {
		if (json.get("language") instanceof JsonPrimitive value && value.isString()) {
			language = LanguageChoice.byId(value.getAsString());
		}

		itemExplanations = flag(json, "itemExplanations", itemExplanations);
		tiltCamera = flag(json, "tiltCamera", tiltCamera);
		machineVolume = percent(json, "machineVolume", machineVolume);
		particles = percent(json, "particles", particles);
		cameraSmoothness = percent(json, "cameraSmoothness", cameraSmoothness);
	}

	@Override
	public void write(JsonObject json) {
		json.addProperty("language", language.id());
		json.addProperty("itemExplanations", itemExplanations);
		json.addProperty("tiltCamera", tiltCamera);
		json.addProperty("machineVolume", machineVolume);
		json.addProperty("particles", particles);
		json.addProperty("cameraSmoothness", cameraSmoothness);
	}
}

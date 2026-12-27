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

	@Override
	public void read(JsonObject json) {
		if (json.get("language") instanceof JsonPrimitive value && value.isString()) {
			language = LanguageChoice.byId(value.getAsString());
		}

		if (json.get("itemExplanations") instanceof JsonPrimitive value && value.isBoolean()) {
			itemExplanations = value.getAsBoolean();
		}
	}

	@Override
	public void write(JsonObject json) {
		json.addProperty("language", language.id());
		json.addProperty("itemExplanations", itemExplanations);
	}
}

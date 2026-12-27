package dev.mechanicalrevolution.localization;

import java.util.Locale;

/** Which language the texts of this mod use. Independent of the language of the game. */
public enum LanguageChoice {
	/** Follows the game. Players of any other language get Ukrainian, the first language of the mod. */
	AUTO(null),
	UKRAINIAN("uk_ua"),
	RUSSIAN("ru_ru");

	private static final LanguageChoice FALLBACK = UKRAINIAN;

	private final String code;

	LanguageChoice(String code) {
		this.code = code;
	}

	/**
	 * Works out the language file to use.
	 *
	 * @param gameLanguage language code selected in Minecraft, for example {@code en_us}
	 * @return {@code uk_ua} or {@code ru_ru}
	 */
	public String resolve(String gameLanguage) {
		if (this != AUTO) {
			return code;
		}

		if (gameLanguage != null) {
			// Minecraft has several spellings, such as pre-revolutionary Russian or Rusyn. Compare the main part only.
			String main = gameLanguage.toLowerCase(Locale.ROOT).split("_", 2)[0];

			if (main.equals("ru") || main.equals("rpr")) {
				return RUSSIAN.code;
			}
		}

		return FALLBACK.code;
	}

	/** Name used in the configuration file. */
	public String id() {
		return this == AUTO ? "auto" : code;
	}

	/** Reads a name from the configuration file. Unknown names fall back to {@link #AUTO}. */
	public static LanguageChoice byId(String id) {
		for (LanguageChoice choice : values()) {
			if (choice.id().equalsIgnoreCase(id)) {
				return choice;
			}
		}

		return AUTO;
	}
}

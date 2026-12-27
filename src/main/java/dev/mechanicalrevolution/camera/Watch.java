package dev.mechanicalrevolution.camera;

import java.util.Locale;

/** What a camera has to watch for. When it sees one, it gives a signal. */
public enum Watch {
	NOBODY, PLAYERS, MONSTERS, ANIMALS, EVERYBODY;

	/** The part of the name in the language files. */
	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Watch next() {
		return of(ordinal() + 1);
	}

	/** Accepts any number, because it may come from another computer. */
	public static Watch of(int number) {
		return values()[Math.floorMod(number, values().length)];
	}
}

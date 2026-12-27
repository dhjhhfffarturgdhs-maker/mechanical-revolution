package dev.mechanicalrevolution.blockentity;

/** A block entity with one number the player can set in a small window. */
public interface Adjustable {
	int minValue();

	int maxValue();

	/** Distance between two neighbouring positions of the slider. */
	int valueStep();

	int value();

	/** Called on the server with a value that is already inside the limits. */
	void setValue(int value);

	/** Name of the setting: the part behind {@code adjust.mechanical_revolution.} in the language files. */
	String valueName();
}

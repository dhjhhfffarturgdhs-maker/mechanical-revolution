package dev.mechanicalrevolution.blockentity;

import java.util.function.BiConsumer;

/** A block entity with readings for the engineer's display. Called on the client. */
public interface Inspectable {
	/**
	 * Adds lines to the display.
	 *
	 * @param lines receives the name of a reading (the part behind {@code reading.mechanical_revolution.}) and its value
	 */
	void inspect(BiConsumer<String, String> lines);
}

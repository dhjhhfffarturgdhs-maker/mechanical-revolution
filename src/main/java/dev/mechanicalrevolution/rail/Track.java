package dev.mechanicalrevolution.rail;

import org.jetbrains.annotations.Nullable;

/** Knows where rails lie. */
@FunctionalInterface
public interface Track {
	@Nullable Rail rail(Rail.Cell cell);
}

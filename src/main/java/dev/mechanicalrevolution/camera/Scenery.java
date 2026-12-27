package dev.mechanicalrevolution.camera;

import org.jetbrains.annotations.Nullable;

/** The world, as far as a camera has to know it. */
public interface Scenery {
	/** Whether a cube with an edge of 16 blocks contains nothing but air. Coordinates are those of the block divided by 16. */
	boolean isEmpty(int x, int y, int z);

	/** What stands at a place, or null if there is only air. */
	@Nullable Body body(int x, int y, int z);

	/** Light at a place: that of the sky from 0 to 15 multiplied by 16, plus that of lamps from 0 to 15. */
	int light(int x, int y, int z);
}

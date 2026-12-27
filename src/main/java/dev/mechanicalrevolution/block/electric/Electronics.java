package dev.mechanicalrevolution.block.electric;

import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** What all electronic devices have in common. */
public final class Electronics {
	/** Whether a device gets electricity. Its screen or its light shows that. */
	public static final BooleanProperty RUNNING = BooleanProperty.create("running");

	private Electronics() {
	}
}

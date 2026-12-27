package dev.mechanicalrevolution.kinetic;

import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/** What a block contributes to a rotation network. Implemented by blocks. */
public interface KineticPart {
	/** Inertia, friction and limits. */
	MechanicalSpec mechanicalSpec(BlockState state);

	/** Adds all places where a neighbour could connect. They must depend on nothing but the block's own state. */
	void addPorts(BlockState state, PortList ports);
}

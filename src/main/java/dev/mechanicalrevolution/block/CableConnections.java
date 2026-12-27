package dev.mechanicalrevolution.block;

import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.registry.ModBlocks;

/** Knows which blocks have a socket for power cables. */
final class CableConnections {
	private CableConnections() {
	}

	static boolean isElectric(BlockState state) {
		return state.is(ModBlocks.POWER_CABLE) || state.is(ModBlocks.ELECTRIC_MOTOR) || state.is(ModBlocks.GENERATOR)
				|| state.is(ModBlocks.ACCUMULATOR);
	}
}

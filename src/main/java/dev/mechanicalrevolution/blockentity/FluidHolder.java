package dev.mechanicalrevolution.blockentity;

import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;

/** A block entity with a tank that pipes and pumps can reach. */
public interface FluidHolder {
	SingleFluidStorage tank();
}

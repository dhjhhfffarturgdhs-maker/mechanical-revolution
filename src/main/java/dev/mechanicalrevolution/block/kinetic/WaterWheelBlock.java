package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import net.minecraft.world.level.block.entity.BlockEntityType;

/** A wheel three blocks across, driven by the water around it. */
public class WaterWheelBlock extends AxlePartBlock {
	public WaterWheelBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type, new Design(steel(25, 1.0), null, false, 12));
	}

	@Override
	protected boolean working() {
		return true;
	}
}

package dev.mechanicalrevolution.block.fluid;

import java.util.function.Supplier;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.kinetic.MachineBlock;

/** A pump with its inlet behind and its outlet in front. The shaft crosses it from side to side. */
public class PumpBlock extends MachineBlock {
	public PumpBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type, Design.of(2, 1.0, Axle.CROSS));
	}

	/** Direction in which the liquid leaves. */
	public static Direction flow(BlockState state) {
		return state.getValue(FACING);
	}
}

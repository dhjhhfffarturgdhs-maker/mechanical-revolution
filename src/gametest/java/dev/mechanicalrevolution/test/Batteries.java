package dev.mechanicalrevolution.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Electricity for tests. */
final class Batteries {
	/** After so many ticks every device has noticed a new accumulator. */
	static final int NOTICED = 45;

	private Batteries() {
	}

	/** Puts down a full accumulator. */
	static AccumulatorBlockEntity full(GameTestHelper helper, BlockPos pos) {
		AccumulatorBlockEntity result = empty(helper, pos);
		result.charge(AccumulatorBlockEntity.CAPACITY);
		return result;
	}

	static AccumulatorBlockEntity empty(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, ModBlocks.ACCUMULATOR);
		return helper.getBlockEntity(pos, AccumulatorBlockEntity.class);
	}
}

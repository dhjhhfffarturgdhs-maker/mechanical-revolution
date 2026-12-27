package dev.mechanicalrevolution.blockentity.kinetic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.kinetic.SwitchedAxleBlock;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Axle parts that react to redstone. Only the brake adds resistance. */
public class BrakeBlockEntity extends KineticBlockEntity {
	private static final double BRAKING_TORQUE = 2500;

	public BrakeBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SWITCHED_AXLE, pos, state);
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		BlockState state = getBlockState();
		boolean braking = state.getBlock() instanceof SwitchedAxleBlock block
				&& block.kind() == SwitchedAxleBlock.Kind.BRAKE && state.getValue(SwitchedAxleBlock.POWERED);
		return braking ? speed -> BRAKING_TORQUE : null;
	}
}

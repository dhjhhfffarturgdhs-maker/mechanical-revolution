package dev.mechanicalrevolution.blockentity.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Cuts ripe crops on a field in front of it and plants them again. */
public class HarvesterBlockEntity extends MachineBlockEntity {
	private static final int HALF_WIDTH = 2;
	private static final int DEPTH = 7;
	private static final double TICKS_PER_PLANT = 6;

	private int next;
	private int ripe;

	public HarvesterBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.HARVESTER, pos, state, MachineKind.HARVESTER);
	}

	@Override
	protected Direction outputSide(Direction front) {
		return front.getOpposite();
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		if (outputsFull()) {
			return false;
		}

		progress += rate / TICKS_PER_PLANT;

		if (progress >= 1.0) {
			progress = 0;
			// Looks at one place after the other, so a large field costs no more time per tick than a small one.
			ripe = CropHarvest.harvest(level, place(next++), stack -> outputOrDrop(level, stack)) ? (2 * HALF_WIDTH + 1) * DEPTH : Math.max(0, ripe - 1);
			next %= (2 * HALF_WIDTH + 1) * DEPTH;
		}

		return ripe > 0;
	}

	private BlockPos place(int index) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		int row = index / (2 * HALF_WIDTH + 1);
		int column = index % (2 * HALF_WIDTH + 1) - HALF_WIDTH;
		return worldPosition.relative(front, row + 1).relative(front.getClockWise(), column);
	}
}

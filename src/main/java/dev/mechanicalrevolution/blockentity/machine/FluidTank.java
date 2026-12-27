package dev.mechanicalrevolution.blockentity.machine;

import java.util.function.Predicate;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;

/** A tank inside a machine. Pipes can either fill it or empty it, never both. */
public class FluidTank extends SingleFluidStorage {
	private final long capacity;
	private final boolean input;
	private final Runnable onChange;
	private Predicate<FluidVariant> filter = variant -> true;

	public FluidTank(int buckets, boolean input, Runnable onChange) {
		capacity = buckets * FluidConstants.BUCKET;
		this.input = input;
		this.onChange = onChange;
	}

	/** Restricts what can be filled in. */
	public FluidTank accepting(Predicate<FluidVariant> accepted) {
		filter = accepted;
		return this;
	}

	public boolean isInput() {
		return input;
	}

	/** How full the tank is, from 0 to 1. */
	public double level() {
		return (double) amount / capacity;
	}

	/** Puts liquid in without asking whether pipes may do so. The caller has checked that it fits. */
	public void add(FluidVariant added, long droplets) {
		variant = added;
		amount = Math.min(capacity, amount + droplets);
		onChange.run();
	}

	/** Takes liquid out without asking whether pipes may do so. */
	public void remove(long droplets) {
		amount = Math.max(0, amount - droplets);

		if (amount == 0) {
			variant = FluidVariant.blank();
		}

		onChange.run();
	}

	/** Whether an amount of a liquid would fit in completely. */
	public boolean fits(FluidVariant added, long droplets) {
		return (amount == 0 || variant.equals(added)) && amount + droplets <= capacity;
	}

	@Override
	protected long getCapacity(FluidVariant any) {
		return capacity;
	}

	@Override
	protected boolean canInsert(FluidVariant inserted) {
		return input && filter.test(inserted);
	}

	@Override
	protected boolean canExtract(FluidVariant extracted) {
		return !input;
	}

	@Override
	protected void onFinalCommit() {
		onChange.run();
	}
}

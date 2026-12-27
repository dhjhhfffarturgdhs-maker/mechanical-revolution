package dev.mechanicalrevolution.blockentity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Burns furnace fuel from one slot of a container. */
public final class FuelBurner {
	private final Container container;
	private final int slot;
	private int ticksLeft;
	private int ticksTotal;

	public FuelBurner(Container container, int slot) {
		this.container = container;
		this.slot = slot;
	}

	/** Advances the fire by one tick and lights the next piece of fuel when wanted. Returns whether it burns. */
	public boolean tick(ServerLevel level, boolean wanted) {
		if (ticksLeft > 0) {
			ticksLeft--;
			return true;
		}

		ItemStack fuel = container.getItem(slot);

		if (!wanted || fuel.isEmpty()) {
			return false;
		}

		int duration = level.fuelValues().burnDuration(fuel);

		if (duration <= 0) {
			return false;
		}

		ItemStack remainder = fuel.getRecipeRemainder();
		ticksLeft = duration;
		ticksTotal = duration;
		fuel.shrink(1);
		container.setItem(slot, fuel.isEmpty() ? remainder : fuel);
		container.setChanged();
		return true;
	}

	public boolean isBurning() {
		return ticksLeft > 0;
	}

	/** Remaining share of the current piece of fuel. */
	public double remaining() {
		return ticksTotal == 0 ? 0.0 : (double) ticksLeft / ticksTotal;
	}

	public void save(ValueOutput output) {
		output.putInt("BurnLeft", ticksLeft);
		output.putInt("BurnTotal", ticksTotal);
	}

	public void load(ValueInput input) {
		ticksLeft = input.getIntOr("BurnLeft", 0);
		ticksTotal = input.getIntOr("BurnTotal", 0);
	}
}

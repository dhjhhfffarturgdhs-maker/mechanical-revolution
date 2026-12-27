package dev.mechanicalrevolution.recipe;

import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.material.Fluid;

/** What lies in a machine when it looks for a recipe. */
public record MachineInput(List<ItemStack> items, Fluid fluid, long droplets) implements RecipeInput {
	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public int size() {
		return items.size();
	}

	@Override
	public boolean isEmpty() {
		return droplets == 0 && items.stream().allMatch(ItemStack::isEmpty);
	}
}

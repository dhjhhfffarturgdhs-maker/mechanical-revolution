package dev.mechanicalrevolution.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Shapes ingots on a crafting table. It stays in the grid and wears out a little with every use. */
public class ForgeHammerItem extends Item {
	public ForgeHammerItem(Properties properties) {
		super(properties);
	}

	@Override
	public ItemStack getRecipeRemainder(ItemStack stack) {
		ItemStack hammer = stack.copyWithCount(1);

		if (!hammer.isDamageableItem()) {
			return hammer;
		}

		int damage = hammer.getDamageValue() + 1;

		if (damage >= hammer.getMaxDamage()) {
			return ItemStack.EMPTY;
		}

		hammer.setDamageValue(damage);
		return hammer;
	}
}

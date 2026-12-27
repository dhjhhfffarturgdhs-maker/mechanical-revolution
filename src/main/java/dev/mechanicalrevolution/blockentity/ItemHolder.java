package dev.mechanicalrevolution.blockentity;

import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Turns a block entity with a list of items into a container that hoppers and other mods understand. */
public interface ItemHolder extends Container {
	/** The items themselves. Has to return the same list every time. */
	NonNullList<ItemStack> items();

	@Override
	default int getContainerSize() {
		return items().size();
	}

	@Override
	default boolean isEmpty() {
		return items().stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	default ItemStack getItem(int slot) {
		return items().get(slot);
	}

	@Override
	default ItemStack removeItem(int slot, int count) {
		ItemStack result = ContainerHelper.removeItem(items(), slot, count);

		if (!result.isEmpty()) {
			setChanged();
		}

		return result;
	}

	@Override
	default ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(items(), slot);
	}

	@Override
	default void setItem(int slot, ItemStack stack) {
		items().set(slot, stack);
		stack.limitSize(getMaxStackSize(stack));
		setChanged();
	}

	@Override
	default void clearContent() {
		items().clear();
		setChanged();
	}

	@Override
	default boolean stillValid(Player player) {
		return this instanceof BlockEntity blockEntity && Container.stillValidBlockEntity(blockEntity, player);
	}

	/** Puts as much of a stack as possible into a range of slots and returns the rest. */
	default ItemStack store(ItemStack stack, int from, int to) {
		ItemStack rest = stack.copy();

		for (int slot = from; slot < to && !rest.isEmpty(); slot++) {
			ItemStack present = getItem(slot);

			if (present.isEmpty()) {
				setItem(slot, rest.split(getMaxStackSize(rest)));
			} else if (ItemStack.isSameItemSameComponents(present, rest)) {
				int moved = Math.min(rest.getCount(), getMaxStackSize(present) - present.getCount());

				if (moved > 0) {
					present.grow(moved);
					rest.shrink(moved);
					setChanged();
				}
			}
		}

		return rest;
	}

	/** Whether {@link #store} would leave nothing over. */
	default boolean fits(ItemStack stack, int from, int to) {
		int left = stack.getCount();

		for (int slot = from; slot < to && left > 0; slot++) {
			ItemStack present = getItem(slot);

			if (present.isEmpty()) {
				left -= getMaxStackSize(stack);
			} else if (ItemStack.isSameItemSameComponents(present, stack)) {
				left -= getMaxStackSize(present) - present.getCount();
			}
		}

		return left <= 0;
	}
}

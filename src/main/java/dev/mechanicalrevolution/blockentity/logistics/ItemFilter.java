package dev.mechanicalrevolution.blockentity.logistics;

import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.ItemHolder;
import dev.mechanicalrevolution.item.ParcelItem;

/** Up to nine pictures of items that are either wanted or unwanted. An empty filter lets everything through. */
public final class ItemFilter implements ItemHolder {
	public static final int SIZE = 9;

	private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private final Runnable onChange;
	private boolean excluding;

	public ItemFilter(Runnable onChange) {
		this.onChange = onChange;
	}

	@Override
	public NonNullList<ItemStack> items() {
		return items;
	}

	/** Whether the pictures show what is not wanted. */
	public boolean isExcluding() {
		return excluding;
	}

	public void toggle() {
		excluding = !excluding;
		setChanged();
	}

	/** Whether an item is wanted. */
	public boolean test(ItemStack stack) {
		boolean empty = true;

		for (ItemStack picture : items) {
			if (!picture.isEmpty()) {
				empty = false;

				if (ParcelItem.isAlike(picture, stack)) {
					return !excluding;
				}
			}
		}

		return empty || excluding;
	}

	@Override
	public void setChanged() {
		onChange.run();
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	public void save(ValueOutput output) {
		ValueOutput child = output.child("Filter");
		ContainerHelper.saveAllItems(child, items);
		child.putBoolean("Excluding", excluding);
	}

	public void load(ValueInput input) {
		ValueInput child = input.childOrEmpty("Filter");
		items.clear();
		ContainerHelper.loadAllItems(child, items);
		excluding = child.getBooleanOr("Excluding", false);
	}
}

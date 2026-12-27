package dev.mechanicalrevolution.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import dev.mechanicalrevolution.blockentity.logistics.ItemFilter;
import dev.mechanicalrevolution.item.ParcelItem;
import dev.mechanicalrevolution.machine.MachineMenu;
import dev.mechanicalrevolution.registry.ModMenus;

/** Window for choosing which items a sorter, loader or arm handles. */
public class FilterMenu extends AbstractContainerMenu {
	public static final int TOGGLE = 0;
	public static final int SLOTS_Y = 38;

	private final ItemFilter filter;
	private final BlockPos pos;
	private final DataSlot excluding = new DataSlot() {
		private int shown;

		@Override
		public int get() {
			return clientSide ? shown : filter.isExcluding() ? 1 : 0;
		}

		@Override
		public void set(int value) {
			shown = value;
		}
	};
	private final boolean clientSide;

	/** Shows a picture instead of holding an item. */
	private static final class PictureSlot extends Slot {
		private PictureSlot(ItemFilter filter, int index) {
			super(filter, index, 8 + index * 18, SLOTS_Y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public boolean mayPickup(Player player) {
			return false;
		}
	}

	/** Used by the client. */
	public FilterMenu(int id, Inventory inventory, BlockPos pos) {
		this(id, inventory, new ItemFilter(() -> {
		}), pos, true);
	}

	/** Used by the server. */
	public FilterMenu(int id, Inventory inventory, ItemFilter filter, BlockPos pos) {
		this(id, inventory, filter, pos, false);
	}

	private FilterMenu(int id, Inventory inventory, ItemFilter filter, BlockPos pos, boolean clientSide) {
		super(ModMenus.FILTER, id);
		this.filter = filter;
		this.pos = pos;
		this.clientSide = clientSide;

		for (int index = 0; index < ItemFilter.SIZE; index++) {
			addSlot(new PictureSlot(filter, index));
		}

		addStandardInventorySlots(inventory, 8, MachineMenu.INVENTORY_Y);
		addDataSlot(excluding);
	}

	public BlockPos pos() {
		return pos;
	}

	public boolean isExcluding() {
		return excluding.get() != 0;
	}

	@Override
	public void clicked(int index, int button, ClickType type, Player player) {
		if (index >= 0 && index < ItemFilter.SIZE) {
			ItemStack held = getCarried();
			slots.get(index).set(held.isEmpty() ? ItemStack.EMPTY : ParcelItem.picture(held));
			return;
		}

		super.clicked(index, button, type, player);
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (button == TOGGLE) {
			filter.toggle();
			return true;
		}

		return false;
	}

	/** Shift-clicking an item adds its picture to the filter. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		ItemStack stack = slots.get(index).getItem();

		if (index >= ItemFilter.SIZE && !stack.isEmpty()) {
			for (int slot = 0; slot < ItemFilter.SIZE; slot++) {
				if (ParcelItem.isAlike(filter.getItem(slot), stack)) {
					return ItemStack.EMPTY;
				}
			}

			for (int slot = 0; slot < ItemFilter.SIZE; slot++) {
				if (filter.getItem(slot).isEmpty()) {
					filter.setItem(slot, ParcelItem.picture(stack));
					break;
				}
			}
		}

		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return player.isWithinBlockInteractionRange(pos, 4.0);
	}
}

package dev.mechanicalrevolution.blockentity.logistics;

import java.util.Collections;
import java.util.Iterator;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;

/** Lets hoppers, machines and other mods lay items on a conveyor. One stack at a time, whenever there is room. */
public final class ConveyorStorage extends SnapshotParticipant<ItemStack> implements Storage<ItemVariant> {
	private final ConveyorBlockEntity belt;
	private final Direction direction;
	private ItemStack pending = ItemStack.EMPTY;

	/**
	 * @param side side of the belt from which items come
	 */
	public ConveyorStorage(ConveyorBlockEntity belt, Direction side) {
		this.belt = belt;
		// From above, items simply land on the belt as if they came from behind.
		direction = side.getAxis().isVertical() ? belt.travel() : side.getOpposite();
	}

	@Override
	public long insert(ItemVariant item, long maxAmount, TransactionContext transaction) {
		if (item.isBlank() || maxAmount <= 0 || !pending.isEmpty() || !belt.hasRoomFrom(direction, item.toStack())) {
			return 0;
		}

		int amount = (int) Math.min(maxAmount, item.toStack().getMaxStackSize());
		updateSnapshots(transaction);
		pending = item.toStack(amount);
		return amount;
	}

	@Override
	public boolean supportsExtraction() {
		return false;
	}

	@Override
	public long extract(ItemVariant item, long maxAmount, TransactionContext transaction) {
		return 0;
	}

	@Override
	public Iterator<StorageView<ItemVariant>> iterator() {
		return Collections.emptyIterator();
	}

	@Override
	protected ItemStack createSnapshot() {
		return pending;
	}

	@Override
	protected void readSnapshot(ItemStack snapshot) {
		pending = snapshot;
	}

	@Override
	protected void onFinalCommit() {
		if (!pending.isEmpty()) {
			belt.receive(pending, direction, 0, 0, true);
			pending = ItemStack.EMPTY;
		}
	}
}

package dev.mechanicalrevolution.warehouse;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;

import dev.mechanicalrevolution.item.ParcelItem;

/** How much of everything lies in a warehouse. */
public final class Stock {
	private final Map<ItemVariant, Long> amounts = new HashMap<>();
	private final Set<StorageView<ItemVariant>> counted = Collections.newSetFromMap(new IdentityHashMap<>());

	/** Adds the content of a storage. Slots that several packers or both halves of a chest have in common only count once. */
	public void add(Storage<ItemVariant> storage) {
		for (StorageView<ItemVariant> slot : storage.nonEmptyViews()) {
			if (counted.add(slot.getUnderlyingView()) && ParcelItem.mayPack(slot.getResource())) {
				amounts.merge(slot.getResource(), slot.getAmount(), Long::sum);
			}
		}
	}

	/** Leaves out what an open order is still going to take. */
	public void reserve(Order order) {
		for (Order.Line line : order.lines()) {
			amounts.computeIfPresent(line.item(), (item, amount) -> amount > line.amount() ? amount - line.amount() : null);
		}
	}

	public long amount(ItemVariant item) {
		return amounts.getOrDefault(item, 0L);
	}

	public Map<ItemVariant, Long> amounts() {
		return Collections.unmodifiableMap(amounts);
	}
}

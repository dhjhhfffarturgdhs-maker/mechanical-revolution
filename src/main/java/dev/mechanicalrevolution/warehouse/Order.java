package dev.mechanicalrevolution.warehouse;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

/** Goods somebody wants to have at an address. Every packer of the warehouse may send a part of them. */
public final class Order {
	/** Most different items in one order. */
	public static final int MOST_LINES = 9;
	public static final int MOST_ITEMS = 9999;

	public static final Codec<Order> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("address").forGetter(Order::address),
			Line.CODEC.listOf().fieldOf("lines").forGetter(Order::lines)).apply(instance, Order::new));

	/** Some items of one sort. */
	public record Line(ItemVariant item, int amount) {
		private static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				ItemVariant.CODEC.fieldOf("item").forGetter(Line::item),
				Codec.intRange(1, MOST_ITEMS).fieldOf("amount").forGetter(Line::amount)).apply(instance, Line::new));
	}

	private final String address;
	private final List<Line> lines;

	public Order(String address, List<Line> lines) {
		this.address = address;
		this.lines = new ArrayList<>(lines);
	}

	public String address() {
		return address;
	}

	/** What has not been sent yet. */
	public List<Line> lines() {
		return List.copyOf(lines);
	}

	public Order copy() {
		return new Order(address, lines);
	}

	public boolean isDone() {
		return lines.isEmpty();
	}

	public boolean isSameAs(Order other) {
		return address.equals(other.address) && lines.equals(other.lines);
	}

	/** The same order without what is not there. */
	public Order limitedTo(Stock stock) {
		List<Line> possible = new ArrayList<>();

		for (Line line : lines) {
			long available = stock.amount(line.item);

			if (available > 0) {
				possible.add(new Line(line.item, (int) Math.min(line.amount, available)));
			}
		}

		return new Order(address, possible);
	}

	/** Takes as much of the missing goods out of a storage as fits into one parcel. */
	public List<ItemStack> takeFrom(Storage<ItemVariant> storage) {
		List<ItemStack> parcel = new ArrayList<>();

		try (Transaction transaction = Transaction.openOuter()) {
			for (ListIterator<Line> iterator = lines.listIterator(); iterator.hasNext() && parcel.size() < Parcel.SLOTS;) {
				Line line = iterator.next();
				int stackSize = line.item.toStack().getMaxStackSize();
				int taken = (int) storage.extract(line.item, Math.min(line.amount, (Parcel.SLOTS - parcel.size()) * stackSize), transaction);

				for (int left = taken; left > 0; left -= stackSize) {
					parcel.add(line.item.toStack(Math.min(left, stackSize)));
				}

				if (taken >= line.amount) {
					iterator.remove();
				} else if (taken > 0) {
					iterator.set(new Line(line.item, line.amount - taken));
				}
			}

			transaction.commit();
		}

		return parcel;
	}
}

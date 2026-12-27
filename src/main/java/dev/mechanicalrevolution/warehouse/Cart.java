package dev.mechanicalrevolution.warehouse;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToLongFunction;

/**
 * What a player is going to order. Everything stays in the order in which it was chosen.
 *
 * @param <T> kind of goods
 */
public final class Cart<T> {
	private final Map<T, Integer> amounts = new LinkedHashMap<>();
	private final int mostKinds;
	private final int mostOfOneKind;

	public Cart(int mostKinds, int mostOfOneKind) {
		this.mostKinds = mostKinds;
		this.mostOfOneKind = mostOfOneKind;
	}

	/**
	 * Puts something in or takes it out.
	 *
	 * @param change    how many, negative to take them out
	 * @param available how many there are altogether
	 * @return whether anything has changed
	 */
	public boolean add(T item, int change, long available) {
		int before = amount(item);

		if (before == 0 && amounts.size() == mostKinds) {
			return false;
		}

		int after = (int) Math.clamp((long) before + change, 0, Math.min(available, mostOfOneKind));

		if (after > 0) {
			amounts.put(item, after);
		} else {
			amounts.remove(item);
		}

		return after != before;
	}

	/** Takes out what somebody else has got first. */
	public void limit(ToLongFunction<T> available) {
		amounts.replaceAll((item, amount) -> (int) Math.min(amount, available.applyAsLong(item)));
		amounts.values().removeIf(amount -> amount <= 0);
	}

	public int amount(T item) {
		return amounts.getOrDefault(item, 0);
	}

	public Map<T, Integer> amounts() {
		return Collections.unmodifiableMap(amounts);
	}

	public boolean isEmpty() {
		return amounts.isEmpty();
	}

	public void clear() {
		amounts.clear();
	}
}

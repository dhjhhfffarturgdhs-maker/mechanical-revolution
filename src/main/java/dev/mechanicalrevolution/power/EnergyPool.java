package dev.mechanicalrevolution.power;

import java.util.List;

/** Several stores that work like a single one. All of them take their share, so they fill and empty together. */
public final class EnergyPool {
	private final List<EnergyStore> stores;

	public EnergyPool(List<EnergyStore> stores) {
		this.stores = List.copyOf(stores);
	}

	public List<EnergyStore> stores() {
		return stores;
	}

	public double energy() {
		return stores.stream().mapToDouble(EnergyStore::energy).sum();
	}

	public double capacity() {
		return stores.stream().mapToDouble(EnergyStore::capacity).sum();
	}

	public double free() {
		return stores.stream().mapToDouble(store -> store.capacity() - store.energy()).sum();
	}

	/** Puts in up to the given amount and returns what fitted. */
	public double charge(double joules) {
		double free = free();

		if (free <= 0 || joules <= 0) {
			return 0;
		}

		double share = Math.min(1, joules / free);
		return stores.stream().mapToDouble(store -> store.charge((store.capacity() - store.energy()) * share)).sum();
	}

	/** Takes out up to the given amount and returns what was there. */
	public double drain(double joules) {
		double energy = energy();

		if (energy <= 0 || joules <= 0) {
			return 0;
		}

		double share = Math.min(1, joules / energy);
		return stores.stream().mapToDouble(store -> store.drain(store.energy() * share)).sum();
	}
}

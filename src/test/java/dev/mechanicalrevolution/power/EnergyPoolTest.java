package dev.mechanicalrevolution.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class EnergyPoolTest {
	private static final class Battery implements EnergyStore {
		private final double capacity;
		private double energy;

		private Battery(double capacity, double energy) {
			this.capacity = capacity;
			this.energy = energy;
		}

		@Override
		public double energy() {
			return energy;
		}

		@Override
		public double capacity() {
			return capacity;
		}

		@Override
		public double drain(double joules) {
			double taken = Math.clamp(joules, 0, energy);
			energy -= taken;
			return taken;
		}

		@Override
		public double charge(double joules) {
			double added = Math.clamp(joules, 0, capacity - energy);
			energy += added;
			return added;
		}
	}

	@Test
	void nothingAppearsOrDisappears() {
		Random random = new Random(5);
		EnergyPool pool = new EnergyPool(List.of(new Battery(100, 0), new Battery(500, 20), new Battery(50, 50)));
		double expected = pool.energy();

		for (int i = 0; i < 5000; i++) {
			double amount = 60 * random.nextDouble();

			if (random.nextBoolean()) {
				double added = pool.charge(amount);
				assertTrue(added <= amount + 1e-9);
				expected += added;
			} else {
				double taken = pool.drain(amount);
				assertTrue(taken <= amount + 1e-9);
				expected -= taken;
			}

			assertEquals(expected, pool.energy(), 1e-6);
			assertEquals(650, pool.energy() + pool.free(), 1e-6);
		}
	}

	@Test
	void takesEverythingWhenAskedForMore() {
		EnergyPool pool = new EnergyPool(List.of(new Battery(100, 30), new Battery(100, 10)));
		assertEquals(40, pool.drain(1000), 1e-9);
		assertEquals(0, pool.drain(5));
		assertEquals(200, pool.charge(1000), 1e-9);
		assertEquals(0, pool.charge(5));
	}

	@Test
	void storesFillTogether() {
		Battery full = new Battery(100, 100);
		Battery empty = new Battery(100, 0);
		EnergyPool pool = new EnergyPool(List.of(full, empty));

		for (int i = 0; i < 300; i++) {
			pool.drain(20);
			pool.charge(20);
		}

		assertEquals(full.energy(), empty.energy(), 1);
	}

	@Test
	void anEmptyNetworkGivesNothing() {
		EnergyPool pool = new EnergyPool(List.of());
		assertEquals(0, pool.charge(10));
		assertEquals(0, pool.drain(10));
		assertEquals(0, pool.capacity());
	}
}

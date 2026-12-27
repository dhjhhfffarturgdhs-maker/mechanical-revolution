package dev.mechanicalrevolution.warehouse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CartTest {
	private final Cart<String> cart = new Cart<>(3, 500);

	@Test
	void neverHoldsMoreThanThereIs() {
		assertTrue(cart.add("iron", 64, 100));
		assertTrue(cart.add("iron", 64, 100));
		assertEquals(100, cart.amount("iron"));
		assertFalse(cart.add("iron", 1, 100));
		assertTrue(cart.add("sand", 2000, 100_000));
		assertEquals(500, cart.amount("sand"), "the limit for one kind");
		assertFalse(cart.add("gold", 1, 0));
	}

	@Test
	void takingOutTheLastOneRemovesTheLine() {
		cart.add("iron", 5, 100);
		assertTrue(cart.add("iron", -3, 100));
		assertEquals(2, cart.amount("iron"));
		assertTrue(cart.add("iron", -64, 100));
		assertTrue(cart.isEmpty());
		assertFalse(cart.add("iron", -1, 100));
	}

	@Test
	void linesKeepTheirOrderAndAreLimited() {
		cart.add("c", 1, 9);
		cart.add("a", 1, 9);
		cart.add("b", 1, 9);
		assertFalse(cart.add("d", 1, 9), "there is no fourth line");
		assertTrue(cart.add("c", 1, 9), "but the first one can still grow");
		assertEquals(List.of("c", "a", "b"), List.copyOf(cart.amounts().keySet()));
	}

	@Test
	void followsTheStock() {
		cart.add("iron", 50, 100);
		cart.add("sand", 50, 100);
		cart.add("gold", 5, 100);
		Map<String, Long> stock = Map.of("iron", 20L, "gold", 99L);
		cart.limit(item -> stock.getOrDefault(item, 0L));
		assertEquals(Map.of("iron", 20, "gold", 5), cart.amounts());
	}

	@ParameterizedTest
	@CsvSource({"0, 0", "64, 64", "999, 999", "1000, 1.0к", "1999, 1.9к", "12345, 12к", "999999, 999к", "1000000, 1.0м", "2560000, 2.5м", "7000000000, 7.0г",
			"9000000000000000, 999г"})
	void shortNumbers(long amount, String expected) {
		assertEquals(expected, Amounts.brief(amount));
	}
}

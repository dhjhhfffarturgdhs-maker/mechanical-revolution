package dev.mechanicalrevolution.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WireCurveTest {
	@Test
	void hangsBetweenItsEnds() {
		WireCurve wire = new WireCurve(12, 3, -5);
		assertEquals(0, wire.point(0).x() + wire.point(0).y() + wire.point(0).z(), 1e-9);
		assertEquals(12, wire.point(1).x(), 1e-9);
		assertEquals(3, wire.point(1).y(), 1e-9);
		assertEquals(-5, wire.point(1).z(), 1e-9);
		assertEquals(1.5 - wire.sag(), wire.point(0.5).y(), 1e-9);
	}

	@Test
	void looksTheSameFromBothEnds() {
		WireCurve there = new WireCurve(9, -2, 4);
		WireCurve back = new WireCurve(-9, 2, -4);

		for (double share = 0; share <= 1; share += 0.05) {
			assertEquals(there.point(share).y(), -2 + back.point(1 - share).y(), 1e-9);
			assertEquals(there.point(share).x(), 9 + back.point(1 - share).x(), 1e-9);
		}
	}

	@Test
	void longWiresSagMoreButNotWithoutEnd() {
		assertTrue(new WireCurve(4, 0, 0).sag() < 0.12);
		assertTrue(new WireCurve(16, 0, 0).sag() > 0.6);
		assertEquals(1.8, new WireCurve(WireCurve.LONGEST, 0, 0).sag(), 1e-9);
	}

	@Test
	void costsWire() {
		assertEquals(1, WireCurve.cost(1));
		assertEquals(1, WireCurve.cost(4));
		assertEquals(2, WireCurve.cost(4.1));
		assertEquals(8, WireCurve.cost(WireCurve.LONGEST));
	}
}

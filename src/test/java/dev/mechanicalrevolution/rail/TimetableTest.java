package dev.mechanicalrevolution.rail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class TimetableTest {
	@Test
	void servesItsStationsInACircle() {
		Timetable timetable = new Timetable();
		timetable.setStops(List.of("Шахта", "Завод", "Порт"));
		StringBuilder order = new StringBuilder();

		for (int stop = 0; stop < 5; stop++) {
			order.append(timetable.goal()).append(' ');
			assertTrue(timetable.stopsAt(timetable.goal()));
			assertFalse(timetable.stopsAt("Полустанок"));
			timetable.depart();
		}

		assertEquals("Шахта Завод Порт Шахта Завод ", order.toString());
	}

	@Test
	void withoutStationsItStopsEverywhere() {
		Timetable timetable = new Timetable();
		assertNull(timetable.goal());
		assertTrue(timetable.stopsAt("anywhere"));
		timetable.depart();
		assertEquals(0, timetable.next());
	}

	@Test
	void namesAreCleaned() {
		assertEquals("Завод 2", Timetable.cleanName("  Завод\n 2 "));
		assertEquals("cколія", Timetable.cleanName("§cколія"));
		assertEquals(Timetable.LONGEST_NAME, Timetable.cleanName("x".repeat(500)).length());
		assertEquals(Timetable.MOST_STOPS, Timetable.clean(Collections.nCopies(50, "a")).size());
		assertEquals(List.of("a"), Timetable.clean(List.of("", "  ", "a")));
	}

	@Test
	void damagedDataStartsAnew() {
		Timetable timetable = new Timetable();
		timetable.restore(List.of("a", "b"), 7);
		assertEquals("a", timetable.goal());
		timetable.restore(List.of("a", "b"), 1);
		assertEquals("b", timetable.goal());
	}
}

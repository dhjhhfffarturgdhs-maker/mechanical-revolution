package dev.mechanicalrevolution.logistics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class CargoLineTest {
	/** Three blocks in a row whose last one delivers into a list, just like conveyors in front of a chest. */
	private static final class Row {
		private final List<CargoLine<String>> blocks = List.of(new CargoLine<>(), new CargoLine<>(), new CargoLine<>());
		private final List<String> chest = new ArrayList<>();
		private boolean chestFull;

		private void tick(double distance) {
			for (int index = 0; index < blocks.size(); index++) {
				CargoLine<String> next = index + 1 < blocks.size() ? blocks.get(index + 1) : null;
				blocks.get(index).advance(distance, 1.0, (cargo, overshoot) -> {
					if (next == null) {
						return !chestFull && chest.add(cargo.load());
					}

					if (!next.hasRoom(overshoot)) {
						return false;
					}

					next.add(cargo.load(), overshoot, cargo.side());
					return true;
				});
			}
		}

		private int count() {
			return blocks.stream().mapToInt(block -> block.cargo().size()).sum();
		}
	}

	@Test
	void itemsArriveInOrder() {
		Row row = new Row();
		List<String> sent = new ArrayList<>();

		for (int tick = 0; tick < 400; tick++) {
			if (sent.size() < 12 && row.blocks.getFirst().hasRoom(0)) {
				sent.add("item " + sent.size());
				row.blocks.getFirst().add(sent.getLast(), 0, 0);
			}

			row.tick(0.07);
		}

		assertEquals(sent, row.chest);
		assertEquals(0, row.count());
	}

	@Test
	void blockedLineFillsUpAndLosesNothing() {
		Row row = new Row();
		row.chestFull = true;
		int sent = 0;

		for (int tick = 0; tick < 600; tick++) {
			if (row.blocks.getFirst().hasRoom(0)) {
				row.blocks.getFirst().add("item " + sent++, 0, 0);
			}

			row.tick(0.07);
		}

		assertEquals(sent, row.count());
		assertTrue(row.count() >= 9, "only " + row.count() + " items fit on three blocks");
		assertFalse(row.blocks.getFirst().hasRoom(0));
		row.chestFull = false;

		for (int tick = 0; tick < 300; tick++) {
			row.tick(0.07);
		}

		assertEquals(sent, row.chest.size());
	}

	@Test
	void itemsNeverOvertakeOrOverlap() {
		Random random = new Random(7);
		Row row = new Row();

		for (int tick = 0; tick < 3000; tick++) {
			row.chestFull = random.nextInt(50) < 25 ? row.chestFull : random.nextBoolean();
			double entry = random.nextBoolean() ? 0 : 0.5;
			CargoLine<String> block = row.blocks.get(random.nextInt(3));

			if (random.nextInt(4) == 0 && block.hasRoom(entry)) {
				block.add("x", entry, entry == 0 ? 0 : 0.5);
			}

			row.tick(0.02 + random.nextDouble() * 0.3);

			for (CargoLine<String> line : row.blocks) {
				List<CargoLine.Cargo<String>> cargo = line.cargo();

				for (int index = 0; index < cargo.size(); index++) {
					double position = cargo.get(index).position();
					assertTrue(position >= 0 && position <= 1.0 + 1.0e-9, "item at " + position);

					if (index > 0) {
						assertTrue(cargo.get(index - 1).position() >= position, "items have changed places");
					}
				}
			}
		}
	}

	@Test
	void itemsFromTheSideSlideIntoTheMiddle() {
		CargoLine<String> line = new CargoLine<>();
		CargoLine.Cargo<String> cargo = line.add("x", 0.2, 0.5);
		line.advance(0.2, 1.0, (gone, overshoot) -> false);
		assertEquals(0.3, cargo.side(), 1.0e-9);
		assertEquals(0.4, cargo.side(0.5), 1.0e-9);
		line.advance(0.4, 1.0, (gone, overshoot) -> false);
		assertEquals(0.0, cargo.side(), 1.0e-9);
	}
}

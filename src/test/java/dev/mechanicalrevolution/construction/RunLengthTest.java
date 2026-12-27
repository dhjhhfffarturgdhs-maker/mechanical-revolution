package dev.mechanicalrevolution.construction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;

import org.junit.jupiter.api.Test;

class RunLengthTest {
	@Test
	void unpackingRestoresEverything() {
		Random random = new Random(7);

		for (int round = 0; round < 200; round++) {
			int[] numbers = new int[random.nextInt(400)];

			for (int index = 0; index < numbers.length; index++) {
				numbers[index] = index > 0 && random.nextInt(4) > 0 ? numbers[index - 1] : random.nextInt(5);
			}

			assertArrayEquals(numbers, RunLength.unpack(RunLength.pack(numbers), numbers.length));
		}
	}

	@Test
	void emptySpaceNeedsAlmostNothing() {
		assertEquals(2, RunLength.pack(new int[48 * 48 * 48]).length);
		assertEquals(0, RunLength.pack(new int[0]).length);
	}

	@Test
	void damagedDataDoesNoHarm() {
		assertArrayEquals(new int[] {4, 4, 0}, RunLength.unpack(new int[] {4, 2, 9}, 3));
		assertArrayEquals(new int[] {4, 4, 4}, RunLength.unpack(new int[] {4, Integer.MAX_VALUE, 5, Integer.MAX_VALUE}, 3));
		assertArrayEquals(new int[] {5, 0}, RunLength.unpack(new int[] {4, -7, 5, 1}, 2));
	}
}

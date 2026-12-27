package dev.mechanicalrevolution.construction;

import java.util.Arrays;

/** Shortens long rows of numbers in which the same number often stands several times in a row. */
public final class RunLength {
	private RunLength() {
	}

	/** Turns a row into pairs of a number and how often it follows. */
	public static int[] pack(int[] numbers) {
		int[] pairs = new int[2 * numbers.length];
		int size = 0;

		for (int number : numbers) {
			if (size > 0 && pairs[size - 2] == number) {
				pairs[size - 1]++;
			} else {
				pairs[size] = number;
				pairs[size + 1] = 1;
				size += 2;
			}
		}

		return Arrays.copyOf(pairs, size);
	}

	/**
	 * Turns pairs back into the row.
	 *
	 * @param length how long the row has to be. Missing numbers become 0 and superfluous ones are left out, so that damaged data
	 *               can never fill the memory
	 */
	public static int[] unpack(int[] pairs, int length) {
		int[] numbers = new int[length];
		int at = 0;

		for (int pair = 0; pair + 1 < pairs.length && at < length; pair += 2) {
			int end = (int) Math.min(length, (long) at + Math.max(0, pairs[pair + 1]));
			Arrays.fill(numbers, at, end, pairs[pair]);
			at = end;
		}

		return numbers;
	}
}

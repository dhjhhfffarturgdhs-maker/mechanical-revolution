package dev.mechanicalrevolution.warehouse;

/** Writes large numbers so short that they fit on the picture of an item. */
public final class Amounts {
	private static final String[] UNITS = {"", "к", "м", "г"};

	private Amounts() {
	}

	/** At most four signs, always rounded down, so that nobody hopes for more than there is. */
	public static String brief(long amount) {
		int unit = 0;
		long divisor = 1;

		while (amount / divisor >= 1000 && unit < UNITS.length - 1) {
			divisor *= 1000;
			unit++;
		}

		long whole = amount / divisor;

		if (unit == 0 || whole >= 10) {
			return Math.min(whole, 999) + UNITS[unit];
		}

		return whole + "." + amount % divisor / (divisor / 10) + UNITS[unit];
	}
}

package dev.mechanicalrevolution.warehouse;

/** Rules for the addresses on parcels. */
public final class Address {
	/** At the end of an address it stands for anything. */
	private static final char ANYTHING = '*';

	private Address() {
	}

	/**
	 * Whether a parcel belongs to a place.
	 *
	 * @param place   name of the place. An empty name accepts everything, one that ends with a star accepts everything that
	 *                begins like it
	 * @param address what is written on the parcel
	 */
	public static boolean matches(String place, String address) {
		if (place.isEmpty()) {
			return true;
		}

		int last = place.length() - 1;
		return place.charAt(last) == ANYTHING ? address.startsWith(place.substring(0, last).strip()) : place.equals(address);
	}
}

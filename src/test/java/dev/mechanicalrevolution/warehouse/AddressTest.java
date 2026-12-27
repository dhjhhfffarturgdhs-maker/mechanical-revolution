package dev.mechanicalrevolution.warehouse;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AddressTest {
	@ParameterizedTest
	@CsvSource({"Завод, Завод, true", "Завод, завод, false", "Завод, Завод 2, false", "Завод*, Завод 2, true", "Завод *, Завод, true", "*, Порт, true", "'', Порт, true",
			"Порт, '', false", "'', '', true"})
	void parcelsFindTheirPlace(String place, String address, boolean expected) {
		assertEquals(expected, Address.matches(place, address));
	}
}

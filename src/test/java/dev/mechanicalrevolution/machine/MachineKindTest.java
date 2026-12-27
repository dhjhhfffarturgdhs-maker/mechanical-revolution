package dev.mechanicalrevolution.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MachineKindTest {
	private static final int SLOT = 18;

	/** All slots have to lie in the field between the title and the readings without covering each other. */
	@ParameterizedTest
	@EnumSource(MachineKind.class)
	void slotsFitIntoTheWindow(MachineKind kind) {
		List<MachineKind.Place> places = kind.places();

		for (MachineKind.Place place : places) {
			assertTrue(place.x() >= 8 && place.x() + 16 <= 168, kind + " " + place);
			assertTrue(place.y() >= 20 && place.y() + 16 <= 78, kind + " " + place);
			boolean behindTank = kind.takesFluid() && place.x() < 25 || kind.givesFluid() && place.x() + 17 > 151;
			assertFalse(behindTank, kind + " " + place + " is hidden by a tank");

			for (MachineKind.Place other : places) {
				boolean apart = Math.abs(place.x() - other.x()) >= SLOT || Math.abs(place.y() - other.y()) >= SLOT;
				assertTrue(place == other || apart, kind + ": " + place + " covers " + other);
			}
		}
	}

	@ParameterizedTest
	@EnumSource(MachineKind.class)
	void slotsAreNumberedInOrder(MachineKind kind) {
		List<MachineKind.Place> places = kind.places();

		for (int index = 0; index < places.size(); index++) {
			assertEquals(index, places.get(index).index());
			MachineKind.Role role = places.get(index).role();
			assertEquals(index < kind.inputs(), role == MachineKind.Role.INPUT);
			assertEquals(index >= kind.firstOutput() && index < kind.firstOutput() + kind.outputs(),
					role == MachineKind.Role.OUTPUT);
			assertEquals(index == kind.fuelSlot(), role == MachineKind.Role.FUEL);
			assertEquals(kind.templateSlot() >= 0 && index >= kind.templateSlot(), role == MachineKind.Role.TEMPLATE);
		}
	}

	@Test
	void everyMachineHasItsOwnName() {
		assertEquals(18, MachineKind.values().length);
		assertEquals(18, List.of(MachineKind.values()).stream().map(MachineKind::id).distinct().count());
	}
}

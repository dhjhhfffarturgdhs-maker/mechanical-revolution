package dev.mechanicalrevolution.aviation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.aviation.Blueprint.Cell;
import dev.mechanicalrevolution.aviation.Blueprint.Component;
import dev.mechanicalrevolution.aviation.PreflightCheck.Level;
import dev.mechanicalrevolution.physics.AeroSurface;
import dev.mechanicalrevolution.physics.AircraftDesign;
import dev.mechanicalrevolution.physics.ControlAxis;

class BlueprintTest {
	private static double area(AircraftDesign design, ControlAxis control) {
		return design.surfaces().stream().filter(surface -> surface.control() == control).mapToDouble(AeroSurface.Shape::area).sum();
	}

	@Test
	void blocksBecomeWingsWithTheirRealSize() {
		AircraftDesign design = BuiltAircraft.trainer().blueprint().design();
		assertEquals(28 + 4, design.surfaces().stream().mapToDouble(AeroSurface.Shape::area).sum(), 1e-9, "wing 20, tail 8, fin 4");
		assertEquals(8, area(design, ControlAxis.ROLL), 1e-9, "two outer strips on each side");
		assertEquals(8, area(design, ControlAxis.PITCH), 1e-9);
		assertEquals(4, area(design, ControlAxis.YAW), 1e-9);
		AeroSurface.Shape wing = design.surfaces().stream().filter(surface -> surface.camber() > 0).findFirst().orElseThrow();
		assertEquals(11.0 * 11 / 20, wing.aspectRatio(), 1e-9, "the span reaches across the fuselage");
		assertEquals(1.0, wing.position().z(), 1e-9, "a quarter behind the leading edge");
	}

	@Test
	void enginesDriveWhatIsInLineWithThem() {
		Blueprint trainer = BuiltAircraft.trainer().blueprint();
		AircraftDesign design = trainer.design();
		assertEquals(1, design.engines().size());
		assertEquals(1, design.propellers().size());
		assertTrue(trainer.idleEngines().isEmpty() && trainer.idleBlades().isEmpty());

		Blueprint helicopter = BuiltAircraft.helicopter().blueprint();
		assertEquals(1, helicopter.design().engines().size());
		assertEquals(2, helicopter.design().engines().getFirst().rotors().size(), "main rotor and tail rotor");

		Blueprint pusher = new BuiltAircraft().layer(0, 2, "C", "f", "E", "E", "#", "P").blueprint();
		assertEquals(1, pusher.design().engines().size(), "engines in one line work together");
		assertEquals(600, pusher.design().engines().getFirst().design().maxTorque(), 1e-9);

		Blueprint broken = new BuiltAircraft().layer(0, 2, "C", "f", "E", " ", "P").blueprint();
		broken.design();
		assertEquals(1, broken.idleEngines().size(), "a gap interrupts the shaft");
		assertEquals(1, broken.idleBlades().size());
	}

	@Test
	void onlyAClosedEnvelopeHoldsGas() {
		Blueprint airship = BuiltAircraft.airship().blueprint();
		airship.design();
		assertEquals(7 * 5 * 13 - 8, airship.gasVolume(), "everything inside the shell");
		airship.parts().remove(new Cell(0, 6, 0));
		Blueprint leaking = new Blueprint(airship.parts().values().stream().toList());
		leaking.design();
		assertTrue(leaking.gasVolume() < 300, "only the cloth itself is left");
	}

	@Test
	void theCheckFindsMistakes() {
		assertTrue(PreflightCheck.of(BuiltAircraft.trainer().blueprint(), 1).isReady());
		assertTrue(PreflightCheck.of(BuiltAircraft.twin().blueprint(), 1).isReady());
		assertTrue(PreflightCheck.of(BuiltAircraft.helicopter().blueprint(), 1).isReady());
		assertTrue(PreflightCheck.of(BuiltAircraft.tandem().blueprint(), 1).isReady());
		assertTrue(PreflightCheck.of(BuiltAircraft.airship().blueprint(), 1).isReady());
		assertEquals(PreflightCheck.Type.AIRSHIP, PreflightCheck.of(BuiltAircraft.airship().blueprint(), 1).type());

		PreflightCheck empty = PreflightCheck.of(BuiltAircraft.trainer().blueprint(), 0);
		assertEquals(Level.PROBLEM, empty.line("fuel").level());

		PreflightCheck heavyTail = PreflightCheck.of(BuiltAircraft.trainer().layer(1, -3, "E").blueprint(), 1);
		assertNotNull(heavyTail.line("balance_tail_heavy"));
		assertNotNull(heavyTail.line("idle_engines"));

		PreflightCheck noTailRotor = PreflightCheck.of(new BuiltAircraft().layer(0, 0, "C").layer(1, 0, "f").layer(2, 0, "X").layer(3, 0, "M")
				.blueprint(), 1);
		assertNotNull(noTailRotor.line("no_tail_rotor"));
		assertNull(PreflightCheck.of(BuiltAircraft.tandem().blueprint(), 1).line("no_tail_rotor"));
	}

	@Test
	void turnedPartsAreReported() {
		Blueprint blueprint = BuiltAircraft.trainer().blueprint();
		blueprint.parts().replaceAll((cell, part) -> part.kind() == PartKind.AILERON ? Component.of(part.kind(), cell, new Cell(1, 0, 0)) : part);
		assertEquals("4", PreflightCheck.of(blueprint, 1).line("misaligned").value());
	}
}

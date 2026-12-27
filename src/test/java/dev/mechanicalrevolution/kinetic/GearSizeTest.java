package dev.mechanicalrevolution.kinetic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GearSizeTest {
	/** Every place where one gear expects a partner has to be expected from the other side as well. */
	@Test
	void meshingIsMutual() {
		for (GearSize size : GearSize.values()) {
			for (GearSize.Mesh mesh : size.meshes()) {
				assertTrue(mesh.partner().meshes().contains(new GearSize.Mesh(-mesh.u(), -mesh.v(), size)),
						size + " expects a partner at " + mesh);
			}
		}
	}

	/** Teeth of partners touch, but the wheels do not cut into each other. */
	@Test
	void partnersFitOnTheBlockGrid() {
		for (GearSize size : GearSize.values()) {
			for (GearSize.Mesh mesh : size.meshes()) {
				double distance = Math.hypot(mesh.u(), mesh.v());
				assertEquals(size.radius() + mesh.partner().radius(), distance, 0.09, size + " with " + mesh);
			}
		}
	}

	/** Same size of teeth everywhere, otherwise gears could not mesh. */
	@Test
	void teethHaveTheSameSize() {
		for (GearSize size : GearSize.values()) {
			assertEquals(16.0, size.teeth() / size.radius(), 1.0e-9);
		}
	}
}

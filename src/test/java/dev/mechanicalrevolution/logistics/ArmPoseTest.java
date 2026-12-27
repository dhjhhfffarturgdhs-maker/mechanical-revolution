package dev.mechanicalrevolution.logistics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class ArmPoseTest {
	@Test
	void clawReachesEveryPointInRange() {
		Random random = new Random(3);

		for (int attempt = 0; attempt < 500; attempt++) {
			double x = random.nextDouble() * 6 - 3;
			double y = random.nextDouble() * 6 - 3;
			double z = random.nextDouble() * 6 - 3;

			if (Math.sqrt(x * x + y * y + z * z) < 0.3) {
				continue;
			}

			ArmPose pose = ArmPose.reaching(ArmPose.Point.of(x, y, z));
			assertEquals(x, Math.sin(pose.turn()) * pose.clawDistance(), 1.0e-6);
			assertEquals(z, Math.cos(pose.turn()) * pose.clawDistance(), 1.0e-6);
			assertEquals(y, pose.clawHeight(), 1.0e-6);
			assertTrue(pose.shoulder() <= pose.elbow(), "the elbow bends down");
		}
	}

	@Test
	void movementStartsAndEndsAtItsPoints() {
		ArmPose.Point from = ArmPose.Point.of(-1, 0.5, -3);
		ArmPose.Point to = ArmPose.Point.of(1, -0.5, -2);
		assertEquals(from.height(), from.towards(to, 0).height(), 1.0e-9);
		ArmPose.Point end = from.towards(to, 1);
		assertEquals(to.distance(), end.distance(), 1.0e-9);
		assertEquals(to.height(), end.height(), 1.0e-9);
		assertEquals(0, Math.IEEEremainder(to.turn() - end.turn(), 2 * Math.PI), 1.0e-9);
		// Behind the arm the angle jumps from -180 to 180 degrees. The arm must not turn all the way around.
		assertTrue(Math.abs(end.turn() - from.turn()) < Math.PI);
		assertTrue(from.towards(to, 0.5).height() > 0.5, "the claw does not lift the item");
	}
}

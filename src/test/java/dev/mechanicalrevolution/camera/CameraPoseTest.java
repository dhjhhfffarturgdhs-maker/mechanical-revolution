package dev.mechanicalrevolution.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CameraPoseTest {
	private static final double HEIGHT = 0.75;

	@Test
	void looksLikeAPlayer() {
		assertArrayEquals(new double[] {-1, 0, 0, 0, 1, 0, 0, 0, 1}, new CameraPose(0, 0, 0).axes(), 1e-9, "south");
		double[] west = new CameraPose(90, 0, 0).axes();
		assertArrayEquals(new double[] {0, 0, -1, 0, 1, 0, -1, 0, 0}, west, 1e-9, "west");
		assertTrue(new CameraPose(0, 30, 0).axes()[7] < 0, "a positive pitch looks down");
	}

	@ParameterizedTest
	@CsvSource({"0,0", "35,20", "-170,-60", "90,85", "133,-12"})
	void axesAreAtRightAngles(double yaw, double pitch) {
		double[] axes = new CameraPose(yaw, pitch, 0).axes();

		for (int first = 0; first < 3; first++) {
			for (int second = first; second < 3; second++) {
				double product = 0;

				for (int i = 0; i < 3; i++) {
					product += axes[3 * first + i] * axes[3 * second + i];
				}

				assertEquals(first == second ? 1 : 0, product, 1e-9);
			}
		}
	}

	@Test
	void staysInItsLimits() {
		assertEquals(-90, new CameraPose(270, 0, 0).yaw(), 1e-9);
		assertEquals(170, new CameraPose(-190, 0, 0).yaw(), 1e-9);
		assertEquals(CameraPose.STEEPEST, new CameraPose(0, 200, 0).pitch());
		assertEquals(CameraPose.ZOOMS - 1, new CameraPose(0, 0, 9).zoom());
		assertEquals(0, new CameraPose(0, 0, -3).zoom());
	}

	@Test
	void seesWhatIsInFrontOfIt() {
		CameraPose pose = new CameraPose(0, 0, 0);
		assertTrue(pose.contains(0, 0, 10, HEIGHT));
		assertFalse(pose.contains(0, 0, -10, HEIGHT), "nothing behind it");
		assertTrue(pose.contains(7, 0, 10, HEIGHT));
		assertFalse(pose.contains(9, 0, 10, HEIGHT));
		assertTrue(pose.contains(0, 5, 10, HEIGHT));
		assertFalse(pose.contains(0, 7, 10, HEIGHT));
		assertFalse(pose.zoomed(2).contains(7, 0, 10, HEIGHT), "zooming makes the picture narrow");
	}

	@Test
	void swingsAroundItsDirection() {
		CameraPose pose = new CameraPose(100, 10, 1);
		double least = 1000;
		double most = -1000;

		for (int tick = 0; tick < 480; tick++) {
			CameraPose now = pose.swinging(tick);
			double away = new CameraPose(now.yaw() - 100, 0, 0).yaw();
			least = Math.min(least, away);
			most = Math.max(most, away);
			assertEquals(10, now.pitch());
		}

		assertEquals(-45, least, 0.1);
		assertEquals(45, most, 0.1);
		assertEquals(100, pose.swinging(0).yaw(), 1e-9);
	}
}

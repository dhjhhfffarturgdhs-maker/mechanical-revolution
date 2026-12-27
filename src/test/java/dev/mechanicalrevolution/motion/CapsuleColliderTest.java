package dev.mechanicalrevolution.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;

/** The test creature is as large as a player. */
class CapsuleColliderTest {
	private static final double RADIUS = 0.3;
	private static final double HEIGHT = 1.8;

	private static Function<Vector3, List<SolidBox>> of(SolidBox... boxes) {
		return point -> List.of(boxes);
	}

	private static CapsuleCollider.Result move(Vector3 from, Vector3 to, SolidBox... boxes) {
		return CapsuleCollider.move(from, to, Vector3.UP, RADIUS, HEIGHT, of(boxes));
	}

	private static SolidBox block(double x, double y, double z) {
		return new SolidBox(x, y, z, x + 1, y + 1, z + 1);
	}

	@Test
	void standsOnAFloorOfSeveralBlocks() {
		// Exactly on the seam between four blocks and in the middle of one.
		for (double x : new double[] {1.0, 0.5, 0.97}) {
			CapsuleCollider.Result result = move(new Vector3(x, 1.2, 1), new Vector3(x, 0.9, 1), block(0, 0, 0), block(1, 0, 0),
					block(0, 0, 1), block(1, 0, 1));
			assertEquals(1.0, result.position().y(), 0.002);
			assertEquals(x, result.position().x(), 0.002);
			assertNotNull(result.ground());
			assertTrue(result.touched());
		}
	}

	@Test
	void doesNotFallThroughAThinPlateAtHighSpeed() {
		SolidBox plate = new SolidBox(0, 0.9, 0, 1, 1.0, 1);
		CapsuleCollider.Result result = move(new Vector3(0.5, 4, 0.5), new Vector3(0.5, 0.1, 0.5), plate);
		assertEquals(1.0, result.position().y(), 0.002);
	}

	@Test
	void wallsStopSidewaysMovementButAllowSliding() {
		SolidBox[] wall = {block(2, 0, 0), block(2, 1, 0), block(2, 0, 1), block(2, 1, 1), block(2, 0, 2), block(2, 1, 2)};
		CapsuleCollider.Result result = move(new Vector3(1, 0, 0.5), new Vector3(2, 0, 2), wall);
		assertEquals(1.7, result.position().x(), 0.01);
		assertEquals(2.0, result.position().z(), 0.05);
		assertNull(result.ground());
	}

	@Test
	void headBumpsAgainstACeiling() {
		CapsuleCollider.Result result = move(new Vector3(0.5, 0, 0.5), new Vector3(0.5, 0.8, 0.5), block(0, 2, 0));
		assertEquals(0.2, result.position().y(), 0.01);
		assertNull(result.ground());
	}

	@Test
	void freeMovementIsNotChanged() {
		Vector3 goal = new Vector3(5, 3, 1);
		CapsuleCollider.Result result = move(new Vector3(5, 2, 0), goal, block(0, 0, 0));
		assertEquals(0, result.position().minus(goal).length(), 1.0e-9);
		assertFalse(result.touched());
	}

	/** Somebody inside a block, for example after a structure has turned into him, is freed. */
	@Test
	void creaturesInsideAreFreed() {
		CapsuleCollider.Result result = move(new Vector3(0.5, 0.6, 0.5), new Vector3(0.5, 0.6, 0.5), block(0, 0, 0));
		Vector3 feet = result.position();
		assertTrue(feet.y() >= 0.99 || Math.abs(feet.x() - 0.5) >= 0.79 || Math.abs(feet.z() - 0.5) >= 0.79, "still inside: " + feet);
	}

	/** On a bridge that is folded up by 30 degrees one can still stand, because friction is the business of the caller. */
	@Test
	void tiltedFloorsPushAlongTheirNormal() {
		Vector3 up = Rotation.around(Vector3.FORWARD, Math.toRadians(30)).toBody(Vector3.UP);
		SolidBox floor = new SolidBox(-5, -1, -5, 5, 0, 5);
		Vector3 start = up.times(0.3);
		CapsuleCollider.Result result = CapsuleCollider.move(start, start.minus(up.times(0.6)), up, RADIUS, HEIGHT, of(floor));
		assertNotNull(result.ground());
		// The lowest ball touches the floor with its side.
		assertEquals(RADIUS, result.position().plus(up, RADIUS).y(), 0.01);
	}

	@Test
	void framesConvertBackAndForth() {
		MovingFrame frame = new MovingFrame(new Vector3(0.5, 0.5, 0.5), new Vector3(100, 64, -30),
				Rotation.around(Vector3.UP, 1.1));
		Vector3 point = new Vector3(3, -2, 7);
		assertEquals(0, frame.toLocal(frame.toWorld(point)).minus(point).length(), 1.0e-9);
		assertEquals(0, frame.toWorld(new Vector3(0.5, 0.5, 0.5)).minus(new Vector3(100, 64, -30)).length(), 1.0e-9);
	}
}

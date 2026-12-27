package dev.mechanicalrevolution.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;

class RayTracerTest {
	private static final int RED = 0xFFFF0000;
	private static final int GREEN = 0xFF00FF00;
	private static final int BLUE = 0xFF0000FF;
	private static final double[] WHOLE = {0, 0, 0, 1, 1, 1};
	private static final Ambience NOON = Ambience.at(6000, 0);

	private record Place(int x, int y, int z) {
	}

	/** An empty world in which single blocks can be placed. */
	private static final class Blocks implements Scenery {
		private final Map<Place, Body> bodies = new HashMap<>();
		private int light = 15 << 4;
		private int looks;

		@Override
		public boolean isEmpty(int x, int y, int z) {
			return bodies.keySet().stream().noneMatch(place -> place.x >> 4 == x && place.y >> 4 == y && place.z >> 4 == z);
		}

		@Override
		public @Nullable Body body(int x, int y, int z) {
			looks++;
			return bodies.get(new Place(x, y, z));
		}

		@Override
		public int light(int x, int y, int z) {
			return light;
		}
	}

	private Blocks world;

	@BeforeEach
	void emptyWorld() {
		world = new Blocks();
	}

	private static Body cube(int color) {
		return Body.cube(Raster.of(color), 0);
	}

	private static Body box(int color, double... box) {
		List<Face> faces = new ArrayList<>();

		for (int side = 0; side < 6; side++) {
			faces.add(Face.side(side, box, Raster.of(color), -1, 0));
		}

		return Body.of(faces);
	}

	private float[] look(double dx, double dy, double dz, Guest... guests) {
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		return new RayTracer(world, NOON, List.of(guests), false).trace(0.5, 0.5, 0.5, dx / length, dy / length, dz / length).clone();
	}

	private static void assertColor(int color, float[] seen) {
		for (int channel = 0; channel < 3; channel++) {
			boolean wanted = (color >> 16 - 8 * channel & 0xFF) > 0;
			assertEquals(wanted, seen[channel] > 0.3, "channel " + channel + " is " + seen[channel]);
		}
	}

	@Test
	void seesTheSkyInAnEmptyWorld() {
		float[] zenith = look(0, 1, 0.3);
		assertTrue(zenith[2] > zenith[0] && zenith[2] > 0.8, "the sky is blue");
		float[] night = new RayTracer(world, Ambience.at(18000, 0), List.of(), false).trace(0.5, 0.5, 0.5, 0.6, 0.6, Math.sqrt(0.28));
		assertTrue(night[2] < 0.2, "the night is dark");
	}

	@Test
	void theNearerBlockHidesTheOther() {
		world.bodies.put(new Place(0, 0, 5), cube(GREEN));
		world.bodies.put(new Place(0, 0, 9), cube(RED));
		assertColor(GREEN, look(0, 0, 1));
		world.bodies.remove(new Place(0, 0, 5));
		assertColor(RED, look(0, 0, 1));
		world.bodies.clear();
		assertTrue(look(0, 0, 1)[2] > 0.5, "sky again");
	}

	@Test
	void theCameraDoesNotSeeItself() {
		world.bodies.put(new Place(0, 0, 0), cube(RED));
		world.bodies.put(new Place(0, 0, 3), cube(GREEN));
		assertColor(GREEN, look(0, 0, 1));
	}

	@Test
	void everySideHasItsOwnPicture() {
		int[] colors = {RED, GREEN, BLUE, 0xFFFFFF00, 0xFF00FFFF, 0xFFFF00FF};
		List<List<Face>> sides = new ArrayList<>();

		for (int side = 0; side < 6; side++) {
			sides.add(List.of(Face.side(side, WHOLE, Raster.of(colors[side]), -1, 0)));
		}

		Body cube = Body.cube(sides);
		// The side that is seen lies opposite to the direction of the look.
		int[][] ways = {{0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}};

		for (int side = 0; side < 6; side++) {
			world.bodies.clear();
			world.bodies.put(new Place(4 * ways[side][0], 4 * ways[side][1], 4 * ways[side][2]), cube);
			assertColor(colors[side], look(ways[side][0], ways[side][1], ways[side][2]));
		}
	}

	@Test
	void picturesAreTheRightWayUp() {
		// Red above green, seen from the north.
		Raster flag = new Raster(1, 2, new int[] {RED, GREEN});
		world.bodies.put(new Place(0, 0, 2), Body.cube(flag, 0));
		assertColor(RED, look(0, 0.15, 1));
		assertColor(GREEN, look(0, -0.15, 1));
	}

	@Test
	void looksThroughHolesAndGlass() {
		Raster fence = new Raster(2, 1, new int[] {0, RED});
		List<Face> faces = new ArrayList<>();

		for (int side = 0; side < 6; side++) {
			faces.add(Face.side(side, WHOLE, fence, -1, 0));
		}

		world.bodies.put(new Place(0, 0, 2), Body.of(faces));
		world.bodies.put(new Place(0, 0, 6), cube(GREEN));
		// From the north the left half of a picture is in the east.
		assertColor(GREEN, look(0.05, 0, 1));
		assertColor(RED, look(-0.05, 0, 1));
		world.bodies.put(new Place(0, 0, 2), box(0x40FFFFFF, WHOLE));
		float[] glass = look(0, 0, 1);
		assertTrue(glass[1] > 0.5 && glass[0] > 0.1 && glass[0] < 0.6, "glass is pale but lets the colour through");
	}

	@Test
	void smallThingsLeaveRoom() {
		world.bodies.put(new Place(0, 0, 3), box(RED, 0, 0, 0, 1, 0.4, 1));
		world.bodies.put(new Place(0, 0, 8), cube(BLUE));
		assertColor(BLUE, look(0, 0, 1));
		assertColor(RED, look(0, -0.05, 1));
	}

	@Test
	void waterGetsDarkerWithDepth() {
		for (int z = 2; z < 30; z++) {
			world.bodies.put(new Place(0, 0, z), Body.liquid(0x3050C0));
		}

		world.bodies.put(new Place(0, 0, 5), cube(RED));
		float shallow = look(0, 0, 1)[0];
		world.bodies.put(new Place(0, 0, 5), Body.liquid(0x3050C0));
		world.bodies.put(new Place(0, 0, 14), cube(RED));
		float deep = look(0, 0, 1)[0];
		assertTrue(shallow > 1.3 * deep, shallow + " and " + deep);
	}

	@Test
	void lightMakesThingsVisible() {
		world.bodies.put(new Place(0, 0, 4), cube(GREEN));
		float day = look(0, 0, 1)[1];
		world.light = 0;
		float dark = look(0, 0, 1)[1];
		world.light = 14;
		float[] lamp = look(0, 0, 1);
		assertTrue(day > 0.7 && dark < 0.1 && lamp[1] > 0.4, day + ", " + dark + ", " + lamp[1]);
		world.light = 0;
		float[] seen = new RayTracer(world, NOON, List.of(), true).trace(0.5, 0.5, 0.5, 0, 0, 1);
		assertTrue(seen[1] > 0.3, "night vision does not help");
		assertTrue(seen[RayTracer.NATURAL] < 0.1, "the camera has to know that it is dark");
	}

	@Test
	void creaturesHideBlocksAndAreHidden() {
		world.bodies.put(new Place(0, 0, 8), cube(BLUE));
		Figure figure = new Figure(List.of(boxFaces(GREEN)), 2, 0.5, 0.5, -0.5, 5.5, 0, 15 << 4, true);
		assertColor(GREEN, look(0, 0, 1, figure));
		assertColor(BLUE, look(0.03, 0, 1, new Figure(List.of(boxFaces(GREEN)), 2, 0.5, 3.5, -0.5, 5.5, 0, 15 << 4, true)));
		world.bodies.put(new Place(0, 0, 3), cube(RED));
		assertColor(RED, look(0, 0, 1, figure));
	}

	private static Face[] boxFaces(int color) {
		Face[] result = new Face[6];

		for (int side = 0; side < 6; side++) {
			result[side] = Face.side(side, new double[] {-0.3, 0, -0.3, 0.3, 2, 0.3}, Raster.of(color), -1, 0);
		}

		return result;
	}

	@Test
	void figuresTurnLikePlayers() {
		// Green in front, red everywhere else.
		Face[] faces = boxFaces(RED);
		faces[3] = Face.side(3, new double[] {-0.3, 0, -0.3, 0.3, 2, 0.3}, Raster.of(GREEN), -1, 0);
		assertColor(RED, look(0, 0, 1, new Figure(List.of(faces), 2, 0.5, 0.5, -0.5, 5.5, 0, 240, true)));
		assertColor(GREEN, look(0, 0, 1, new Figure(List.of(faces), 2, 0.5, 0.5, -0.5, 5.5, 180, 240, true)));
		// Somebody in the east who looks west looks at the camera.
		assertColor(GREEN, look(1, 0, 0, new Figure(List.of(faces), 2, 0.5, 5.5, -0.5, 0.5, 90, 240, true)));
		assertColor(RED, look(1, 0, 0, new Figure(List.of(faces), 2, 0.5, 5.5, -0.5, 0.5, -90, 240, true)));
	}

	@Test
	void structuresCanBeTurned() {
		// A beam of three blocks along x, whose last block is green.
		Structure.Grid beam = (x, y, z) -> y != 0 || z != 0 || x < 0 || x > 2 ? null : cube(x == 2 ? GREEN : RED);
		Vector3 pivot = new Vector3(0.5, 0.5, 0.5);
		Vector3 position = new Vector3(0.5, 0.5, 6.5);
		int[] low = {0, 0, 0};
		int[] high = {2, 0, 0};
		Structure straight = new Structure(beam, low, high, pivot, position, Rotation.IDENTITY, 240);
		assertColor(RED, look(0, 0, 1, straight));
		assertColor(GREEN, look(2, 0, 6, straight));
		// After a quarter turn around the vertical axis its green end points to the camera.
		Structure turned = new Structure(beam, low, high, pivot, position, Rotation.around(Vector3.UP, Math.PI / 2), 240);
		assertColor(GREEN, look(0, 0, 1, turned));
		assertTrue(look(2, 0, 6, turned)[2] > 0.5, "nothing is left at the old place");
	}

	@Test
	void emptyPartsOfTheWorldAreSkipped() {
		world.bodies.put(new Place(0, 0, 60), cube(GREEN));
		look(0, 0, 1);
		assertTrue(world.looks <= 16, "looked at " + world.looks + " places");
	}

	@Test
	void directionsAlongAxesAndCornersAreSafe() {
		for (int x = -3; x <= 3; x++) {
			for (int y = -3; y <= 3; y++) {
				for (int z = -3; z <= 3; z++) {
					if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) == 3) {
						world.bodies.put(new Place(x, y, z), cube(GREEN));
					}
				}
			}
		}

		// The room is closed, so no ray may escape.
		for (int i = -4; i <= 4; i++) {
			for (int j = -4; j <= 4; j++) {
				for (double[] way : new double[][] {{i, j, 4}, {i, 4, j}, {4, i, j}, {i, j, -4}, {i, -4, j}, {-4, i, j}}) {
					float[] seen = look(way[0], way[1], way[2]);
					assertFalse(seen[2] > 0.05, "a ray has escaped in direction " + way[0] + " " + way[1] + " " + way[2]);
				}
			}
		}
	}
}

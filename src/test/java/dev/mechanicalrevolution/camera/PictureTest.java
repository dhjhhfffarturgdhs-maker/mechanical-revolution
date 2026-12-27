package dev.mechanicalrevolution.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PictureTest {
	private static final CameraPose POSE = new CameraPose(0, 20, 0);

	/** A green plain under the open sky. */
	private static final class Plain implements Scenery {
		private final Body ground = Body.cube(Raster.of(0xFF40A030), 0);
		private int light = 15 << 4;

		@Override
		public boolean isEmpty(int x, int y, int z) {
			return y != 0 && y != -1;
		}

		@Override
		public @Nullable Body body(int x, int y, int z) {
			return y < 0 ? ground : null;
		}

		@Override
		public int light(int x, int y, int z) {
			return light;
		}
	}

	private static void take(Picture picture, Scenery world, long time, Guest... guests) {
		picture.begin(world, Ambience.at(time, 0), List.of(guests), POSE, 0.5, 4.5, 0.5);
		assertTrue(picture.isTaking());

		for (int line = 1; line < picture.height(); line++) {
			assertFalse(picture.takeLine(720), "finished too early");
		}

		assertTrue(picture.takeLine(720));
		assertFalse(picture.isTaking());
	}

	private static int channel(int color, int channel) {
		return color >> 16 - 8 * channel & 0xFF;
	}

	private static int at(Picture picture, double right, double down) {
		return picture.pixels()[(int) (down * picture.height()) * picture.width() + (int) (right * picture.width())];
	}

	@ParameterizedTest
	@ValueSource(ints = {64, 96, 160})
	void skyIsAboveAndGrassBelow(int width) {
		Picture picture = new Picture(width, width * 3 / 4);
		take(picture, new Plain(), 6000);
		int sky = at(picture, 0.5, 0.02);
		int grass = at(picture, 0.4, 0.8);
		assertTrue(channel(sky, 2) > channel(sky, 0), "the sky is " + Integer.toHexString(sky));
		assertTrue(channel(grass, 1) > 2 * channel(grass, 2), "the grass is " + Integer.toHexString(grass));

		for (int pixel : picture.pixels()) {
			assertEquals(0xFF, pixel >>> 24, "a hole in the picture");
		}
	}

	@Test
	void switchesToNightVisionAndBack() {
		Picture picture = new Picture(64, 48);
		Plain world = new Plain();
		take(picture, world, 6000);
		assertFalse(picture.hasNightVision());

		// The camera notices the darkness with one picture and uses its lamp for the next one.
		take(picture, world, 18000);
		take(picture, world, 18000);
		assertTrue(picture.hasNightVision());
		take(picture, world, 18000);
		int grass = at(picture, 0.4, 0.8);
		assertTrue(channel(grass, 1) > 60 && channel(grass, 1) > channel(grass, 0), "too dark: " + Integer.toHexString(grass));
		assertTrue(picture.hasNightVision(), "its own lamp must not make it switch back");

		world.light = 14;
		take(picture, world, 18000);
		take(picture, world, 18000);
		assertFalse(picture.hasNightVision(), "there is enough light again");
	}

	@Test
	void livingThingsShineAtNight() {
		Picture picture = new Picture(64, 48);
		Plain world = new Plain();
		Guest visitor = Creatures.figure("player", true, 0.6, 1.8, 0.5, 0, 9, 180, 0, 0);
		take(picture, world, 18000, visitor);
		take(picture, world, 18000, visitor);
		int seen = channel(at(picture, 0.5, 0.5), 1);
		int ground = channel(at(picture, 0.2, 0.5), 1);
		assertTrue(seen > ground + 60, "the visitor has a brightness of " + seen + " in front of " + ground);
	}

	@ParameterizedTest
	@ValueSource(strings = {"player", "zombie", "creeper", "cow", "sheep", "spider", "slime", "chicken", "bee", "cod", "squid", "horse", "something_new"})
	void everyCreatureCanBeSeen(String name) {
		Figure figure = Creatures.figure(name, true, 0.9, 1.3, 0, 0, 0, 30, 0.4, 240);
		Guest.Meeting meeting = new Guest.Meeting();
		int hits = 0;

		for (int column = -10; column <= 10; column++) {
			for (int row = 0; row < 14; row++) {
				hits += figure.meet(0.1 * column, 0.1 * row + 0.02, -10, 0, 0, 1, 100, meeting) ? 1 : 0;
			}
		}

		assertTrue(hits > 20, name + " covers only " + hits + " places");
		assertFalse(figure.meet(0, 5, -10, 0, 0, 1, 100, meeting), "nothing is above it");
		assertFalse(figure.meet(0, 0.7, -10, 0, 0, 1, 5, meeting), "it is too far away");
	}
}

package dev.mechanicalrevolution.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SunlightTest {
	private static final long NOON = 6000;
	private static final long MIDNIGHT = 18000;

	private static double flat(long time) {
		return Sunlight.yield(time, 0, 1, 0, 0);
	}

	private static double tracked(long time) {
		return Sunlight.yield(time, Sunlight.trackerTilt(time), 1, 0, 0);
	}

	@Test
	void noonIsBestAndNightGivesNothing() {
		assertEquals(0, Sunlight.angle(NOON), 1e-9);
		assertEquals(1, flat(NOON), 1e-9);
		assertEquals(0, flat(MIDNIGHT));
		assertEquals(0, tracked(MIDNIGHT));
		assertTrue(flat(1000) > 0 && flat(1000) < 0.6, "the morning sun is weak: " + flat(1000));
	}

	@Test
	void everyDayIsTheSame() {
		for (long time = 0; time < 24000; time += 250) {
			assertEquals(flat(time), flat(time + 24000 * 7), 1e-9);
		}
	}

	@Test
	void theSunRisesInTheEastAndSetsInTheWest() {
		assertTrue(Sunlight.angle(1000) < 0, "morning");
		assertTrue(Sunlight.angle(11000) > 0, "evening");
		// The day of the game lasts from about 23200 to 12800.
		assertTrue(flat(200) > 0 && flat(12500) > 0);
		assertEquals(0, flat(13000));
		assertEquals(0, flat(22900));
	}

	@Test
	void followingTheSunPaysOff() {
		double fixed = 0;
		double following = 0;

		for (long time = 0; time < 24000; time += 20) {
			assertTrue(tracked(time) >= flat(time) - 1e-9, "at " + time);
			fixed += flat(time);
			following += tracked(time);
		}

		assertTrue(following > 1.15 * fixed && following < 1.7 * fixed, "gain " + following / fixed);
	}

	/** Nothing may jump, because players see the panel turn. */
	@Test
	void trackersMoveSmoothly() {
		double before = Sunlight.trackerTilt(-1);

		for (long time = 0; time <= 24000; time++) {
			double now = Sunlight.trackerTilt(time);
			assertEquals(before, now, 0.004, "at " + time);
			assertTrue(Math.abs(now) <= Sunlight.GREATEST_TILT + 1e-9);
			before = now;
		}
	}

	@ParameterizedTest
	@ValueSource(longs = {1500, 6000, 9000})
	void cloudsAndRoofsTakeTheLight(long time) {
		double clear = flat(time);
		double rain = Sunlight.yield(time, 0, 1, 1, 0);
		double storm = Sunlight.yield(time, 0, 1, 1, 1);
		double roof = Sunlight.yield(time, 0, 0.8, 0, 0);
		assertEquals(0.3, rain / clear, 1e-9);
		assertEquals(0.1, storm / clear, 1e-9);
		assertTrue(roof < 0.25 * clear);
		assertEquals(0, Sunlight.yield(time, 0, 0, 0, 0), "a cave");
	}

	@Test
	void lampsNoticeTheNight() {
		assertEquals(15, Sunlight.naturalLight(NOON, 15, 0, 0), 1e-9);
		assertEquals(4, Sunlight.naturalLight(MIDNIGHT, 15, 0, 0), 1e-9);
		assertEquals(0, Sunlight.naturalLight(NOON, 0, 0, 0), "in a cave it is always dark");
		assertTrue(Sunlight.naturalLight(NOON, 15, 1, 0) > 8, "rain is not dark enough");
		assertTrue(Sunlight.naturalLight(NOON, 15, 1, 1) > 8);
		assertTrue(Sunlight.naturalLight(11000, 15, 0, 0) > 8 && Sunlight.naturalLight(14000, 15, 0, 0) < 8);
	}
}

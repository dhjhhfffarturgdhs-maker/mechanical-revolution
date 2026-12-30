package dev.dynamicnature.shaders.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GroundWaterTest {
    private static void run(GroundWater water, int seconds, double rain, double snow, double sunshine) {
        for (int i = 0; i < seconds * 20; i++) water.tick(rain, snow, 0.0, sunshine, 2.0);
    }

    @Test
    void heavyRainFillsPuddlesWithinAMinute() {
        GroundWater water = new GroundWater();
        run(water, 10, 1.0, 0.0, 0.0);
        assertTrue(water.amount(1.0F) > 0.1 && water.amount(1.0F) < 0.8, "after ten seconds " + water.amount(1.0F));
        run(water, 50, 1.0, 0.0, 0.0);
        assertEquals(1.0, water.amount(1.0F), 1.0e-9);
    }

    @Test
    void drizzleNeverMakesDeepPuddles() {
        GroundWater water = new GroundWater();
        run(water, 1200, 0.1, 0.0, 0.0);
        assertTrue(water.amount(1.0F) < 0.6, "drizzle " + water.amount(1.0F));
    }

    @Test
    void sunshineDriesTheGroundInAFewMinutes() {
        GroundWater water = new GroundWater();
        run(water, 60, 1.0, 0.0, 0.0);
        run(water, 30, 0.0, 0.0, 1.0);
        assertTrue(water.amount(1.0F) > 0.4, "it must still be wet when the sun comes out");
        run(water, 150, 0.0, 0.0, 1.0);
        assertEquals(0.0, water.amount(1.0F), 1.0e-9);
    }

    @Test
    void snowCoversPuddles() {
        GroundWater rained = new GroundWater();
        GroundWater snowed = new GroundWater();
        run(rained, 60, 1.0, 0.0, 0.0);
        run(snowed, 60, 1.0, 0.0, 0.0);
        run(rained, 20, 0.0, 0.0, 0.0);
        run(snowed, 20, 0.0, 1.0, 0.0);
        assertTrue(snowed.amount(1.0F) < rained.amount(1.0F) - 0.3, "snow must be faster");
    }

    @Test
    void theAmountIsAlwaysBetweenZeroAndOne() {
        GroundWater water = new GroundWater();
        for (int i = 0; i < 200_000; i++) {
            double phase = Math.sin(i * 0.0011);
            water.tick(Math.max(0.0, phase), Math.max(0.0, -phase), 0.5 + 0.5 * Math.sin(i * 0.0003), 0.5, 10.0);
            double amount = water.amount(0.5F);
            assertTrue(amount >= 0.0 && amount <= 1.0, "amount " + amount);
        }
    }
}

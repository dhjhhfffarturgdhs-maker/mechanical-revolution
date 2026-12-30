package dev.dynamicnature.environment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WindEffectsTest {
    @Test
    void aBreezeMovesNobodyAStormDoes() {
        double player = WindPush.weight(0.6, 1.8);
        assertEquals(0.0, WindPush.acceleration(5.0, player), 1.0e-9);
        double storm = WindPush.acceleration(35.0, player);
        // Walking accelerates by about 0.1 blocks per tick. The wind must stay weaker, so that one can still walk against it.
        assertTrue(storm > 0.0 && storm < 0.08, "push " + storm);
        assertTrue(WindPush.acceleration(35.0, WindPush.weight(0.4, 0.7)) > storm, "a chicken must be pushed more");
    }

    @Test
    void plantsLeanWithTheWind() {
        assertTrue(PlantBend.of(2.0, 1.0).isUpright(), "a breeze must not bend plants");
        PlantBend east = PlantBend.of(25.0, 0.0);
        assertTrue(east.east() > 0.2 && Math.abs(east.south()) < 1.0e-9, "wind towards the east");
        PlantBend south = PlantBend.of(25.0, Math.PI / 2);
        assertTrue(south.south() > 0.2 && Math.abs(south.east()) < 1.0e-9, "wind towards the south");
        PlantBend hurricane = PlantBend.of(200.0, 2.0);
        assertTrue(Math.hypot(hurricane.east(), hurricane.south()) < 0.5, "bent too far");
    }

    @Test
    void theRootStaysWhereItIs() {
        assertEquals(0.0, PlantBend.shareAt(0.0), 1.0e-9);
        assertEquals(0.0, PlantBend.shareAt(-0.1), 1.0e-9);
        assertEquals(1.0, PlantBend.shareAt(1.0), 1.0e-9);
        assertTrue(PlantBend.shareAt(0.5) < 0.5, "the lower part must bend less");
    }
}

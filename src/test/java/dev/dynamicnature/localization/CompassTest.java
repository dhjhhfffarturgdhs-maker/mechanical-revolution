package dev.dynamicnature.localization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CompassTest {
    @Test
    void directionsMatchMinecraft() {
        // In Minecraft x grows towards the east and z towards the south.
        assertEquals(Compass.E, Compass.towards(0.0));
        assertEquals(Compass.S, Compass.towards(Math.PI / 2));
        assertEquals(Compass.W, Compass.towards(Math.PI));
        assertEquals(Compass.N, Compass.towards(-Math.PI / 2));
        assertEquals(Compass.SE, Compass.towards(Math.PI / 4));
    }

    @Test
    void windIsNamedAfterItsOrigin() {
        assertEquals(Compass.W, Compass.windFrom(0.0));
        assertEquals(Compass.N, Compass.windFrom(Math.PI / 2));
    }
}

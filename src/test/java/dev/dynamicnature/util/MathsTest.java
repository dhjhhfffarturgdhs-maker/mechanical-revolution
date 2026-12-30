package dev.dynamicnature.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MathsTest {
    @Test
    void smoothWorksInBothDirections() {
        assertEquals(0.0, Maths.smooth(2.0, 4.0, 1.0), 1.0e-9);
        assertEquals(0.5, Maths.smooth(2.0, 4.0, 3.0), 1.0e-9);
        assertEquals(1.0, Maths.smooth(2.0, 4.0, 9.0), 1.0e-9);
        assertEquals(1.0, Maths.smooth(4.0, 2.0, 1.0), 1.0e-9);
        assertEquals(0.0, Maths.smooth(4.0, 2.0, 5.0), 1.0e-9);
    }

    @Test
    void inverseSmoothUndoesSmooth() {
        for (double x = 0.0; x <= 1.0; x += 0.05) {
            assertEquals(x, Maths.inverseSmooth(Maths.smooth(0.0, 1.0, x)), 1.0e-6);
        }
    }

    @Test
    void anglesTakeTheShortWay() {
        assertEquals(0.1, Maths.wrapAngle(Maths.TWO_PI + 0.1), 1.0e-9);
        double almostFull = Maths.TWO_PI - 0.2;
        assertEquals(0.0, Maths.wrapAngle(Maths.lerpAngle(0.5, almostFull, 0.2)), 1.0e-9);
    }

    @Test
    void noiseIsSmoothAndStaysInRange() {
        double last = Maths.noise(42L, 0.0, 0.5);
        for (int i = 1; i < 5000; i++) {
            double value = Maths.noise(42L, i * 0.01, 0.5);
            assertTrue(value >= 0.0 && value <= 1.0, "noise left the range: " + value);
            assertTrue(Math.abs(value - last) < 0.03, "noise jumped");
            last = value;
        }
    }
}

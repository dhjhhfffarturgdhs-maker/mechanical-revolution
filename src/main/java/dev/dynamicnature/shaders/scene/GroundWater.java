package dev.dynamicnature.shaders.scene;

import dev.dynamicnature.util.Maths;

/**
 * How wet the ground looks. Rain fills the puddles within half a minute, and sun, heat and wind dry them again.
 *
 * <p>This is only a picture on the own screen. The game itself knows nothing about puddles.</p>
 */
final class GroundWater {
    private static final double FILL = 1.0 / (20.0 * 28.0);
    private static final double DRY = 1.0 / (20.0 * 150.0);

    private double before;
    private double now;

    /** One tick. All values from 0 to 1, the wind in metres per second. */
    void tick(double rain, double snow, double heat, double sunshine, double wind) {
        before = now;
        // Light rain never fills the deep puddles, however long it lasts.
        double limit = Maths.clamp01(0.35 + 0.9 * rain);
        if (rain > 0.03) {
            now = Maths.approach(now, Math.max(limit, Math.min(now, limit + 0.1)), FILL * (0.35 + rain));
        } else {
            // Snow covers the puddles quickly.
            now = Math.max(0.0, now - DRY * (1.0 + 2.0 * heat + sunshine + 0.04 * wind + 6.0 * snow));
        }
    }

    double amount(float partialTick) {
        return Maths.lerp(partialTick, before, now);
    }

    void clear() {
        before = 0.0;
        now = 0.0;
    }
}

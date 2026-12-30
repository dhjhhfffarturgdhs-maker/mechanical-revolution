package dev.dynamicnature.tornado;

import dev.dynamicnature.util.Maths;

/**
 * The wind around a tornado as a formula: give it a position relative to the foot of the funnel and it returns the
 * wind there.
 *
 * <p>The model is a "Rankine vortex", the standard textbook picture of a whirlwind. Inside the core the air turns like
 * a solid disc, so the wind grows with the distance from the centre. Outside it becomes weaker again. Added to that are
 * air streaming in near the ground and a strong lift in the middle.</p>
 */
public final class TornadoField {
    /** Beyond this many core radii nothing is felt any more. */
    public static final double REACH_IN_CORES = 6.0;

    private static final double INFLOW = 0.42;
    private static final double LIFT = 0.55;

    private TornadoField() {}

    /** Wind in metres (blocks) per second. {@code y} points up. */
    public record Flow(double x, double y, double z) {
        public static final Flow NONE = new Flow(0.0, 0.0, 0.0);

        public double horizontalSpeed() {
            return Math.hypot(x, z);
        }
    }

    /**
     * @param dx         position relative to the centre, east-west
     * @param dy         height above the foot of the funnel
     * @param dz         position relative to the centre, north-south
     * @param coreRadius see {@link TornadoScale#coreRadius()}
     * @param maxWind    see {@link TornadoScale#maxWind()}
     * @param height     see {@link TornadoScale#height()}
     * @param strength   0 to 1; a dying tornado turns more slowly
     */
    public static Flow at(double dx, double dy, double dz, double coreRadius, double maxWind, double height, double strength) {
        if (strength <= 0.0 || dy < -6.0 || dy > height * 1.1) return Flow.NONE;

        double level = Maths.clamp01(dy / height);
        double core = radiusAt(level, coreRadius);
        double distance = Math.hypot(dx, dz);
        double reach = core * REACH_IN_CORES;
        if (distance >= reach) return Flow.NONE;

        double edge = Maths.smooth(reach, reach * 0.55, distance);
        double top = Maths.smooth(height * 1.1, height * 0.85, dy);
        double peak = maxWind * strength * edge * top;

        double spin = peak * (distance < core ? distance / core : Math.pow(core / distance, 0.75));
        double inflow = INFLOW * spin * Maths.smooth(0.55, 0.05, level) * Maths.smooth(core * 0.5, core * 1.2, distance);
        double lift = LIFT * peak * Math.exp(-Math.pow(distance / (core * 1.35), 2.0));

        if (distance < 1.0e-4) return new Flow(0.0, lift, 0.0);
        double nx = dx / distance;
        double nz = dz / distance;
        // Seen from above, tornadoes of the northern hemisphere turn counter-clockwise: east of the centre the wind blows north.
        return new Flow(nz * spin - nx * inflow, lift, -nx * spin - nz * inflow);
    }

    /** The funnel is narrow at the ground and opens towards the cloud. {@code level} goes from 0 (ground) to 1 (cloud). */
    public static double radiusAt(double level, double coreRadius) {
        double l = Maths.clamp01(level);
        return coreRadius * (1.0 + 0.5 * l + 2.3 * l * l * l);
    }

    /** Distance from the centre at which the tornado stops being felt near the ground. */
    public static double reach(double coreRadius) {
        return coreRadius * REACH_IN_CORES;
    }
}

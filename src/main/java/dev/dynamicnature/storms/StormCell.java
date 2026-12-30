package dev.dynamicnature.storms;

import dev.dynamicnature.util.Maths;

/**
 * One storm cell: a round area of heavy weather that travels over the world with the wind. You can see it coming, stand
 * in the middle of it and watch it leave.
 *
 * <p>A cell moves in a straight line at a constant speed. That is on purpose: a client that knows the cell once can
 * compute its position for the next minutes itself.</p>
 *
 * @param id        number to tell cells apart
 * @param tier      strength
 * @param x         centre, east-west
 * @param z         centre, north-south
 * @param velocityX blocks per second
 * @param velocityZ blocks per second
 * @param radius    size in blocks; the outer half is only the edge of the storm
 * @param age       seconds since the cell formed
 * @param lifetime  seconds the cell lives in total
 */
public record StormCell(int id, StormTier tier, double x, double z, double velocityX, double velocityZ,
                        double radius, double age, double lifetime) {
    private static final double GROWN_AT = 0.15;
    private static final double DECAY_FROM = 0.80;

    /** Where the cell will be after some seconds. */
    public StormCell advance(double seconds) {
        return new StormCell(id, tier, x + velocityX * seconds, z + velocityZ * seconds, velocityX, velocityZ,
                radius, age + seconds, lifetime);
    }

    /**
     * Ends the cell soon, for example because a command cleared the weather. The cell is moved into the last fifth of
     * its life, at the point where it has the same power as now, so that nothing jumps.
     */
    public StormCell fadeOut(double seconds) {
        double left = seconds * Maths.inverseSmooth(power());
        if (lifetime - age <= left) return this;
        double newLifetime = seconds / (1.0 - DECAY_FROM);
        return new StormCell(id, tier, x, z, velocityX, velocityZ, radius, newLifetime - left, newLifetime);
    }

    /** Cells grow at the beginning of their life and collapse at the end. 0 to 1. */
    public double power() {
        double part = age / lifetime;
        return Maths.smooth(0.0, GROWN_AT, part) * Maths.smooth(1.0, DECAY_FROM, part);
    }

    /** How much of the storm is felt at a position: 1 in the core, 0 outside. */
    public double influence(double px, double pz) {
        return Maths.smooth(radius, radius * 0.25, distanceTo(px, pz));
    }

    public double distanceTo(double px, double pz) {
        return Math.hypot(px - x, pz - z);
    }

    public boolean isOver() {
        return age >= lifetime;
    }
}

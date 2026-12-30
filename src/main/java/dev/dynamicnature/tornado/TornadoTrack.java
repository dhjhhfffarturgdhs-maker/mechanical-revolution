package dev.dynamicnature.tornado;

import dev.dynamicnature.util.Maths;

/**
 * Life and path of one tornado, without any game code. {@link TornadoEntity} owns a track on the server and simply
 * copies its position every tick.
 */
public final class TornadoTrack {
    /** Share of the life during which the funnel grows out of the cloud. */
    private static final double FORMING = 0.12;
    /** From this share of the life on, the tornado becomes thin and dies. */
    private static final double DYING = 0.84;

    private final TornadoScale scale;
    private final long seed;
    private final double lifetime;
    private double age;
    /** Seconds of the life that were skipped. The flickering must not jump because of them. */
    private double skipped;
    private double x;
    private double z;
    private double heading;
    private double speed;

    public TornadoTrack(TornadoScale scale, long seed, double x, double z, double heading, double age, double lifetime) {
        this.scale = scale;
        this.seed = seed;
        this.x = x;
        this.z = z;
        this.heading = heading;
        this.age = age;
        this.lifetime = Math.max(1.0, lifetime);
    }

    /**
     * Moves the tornado on.
     *
     * @param stormHeading direction in which the storm carries the tornado, in radians
     */
    public void tick(double seconds, double stormHeading) {
        age += seconds;
        // Slow noise makes the path bend and the speed change. Sometimes the tornado almost stands still.
        double wander = (Maths.noise(seed, age / 14.0, 0.5) * 2.0 - 1.0) * 1.5
                + (Maths.noise(seed ^ 0x5DEECE66DL, age / 4.5, 0.5) * 2.0 - 1.0) * 0.6;
        double turn = Maths.clamp(Maths.wrapAngle(stormHeading + wander - heading), -0.55 * seconds, 0.55 * seconds);
        heading = Maths.wrapAngle(heading + turn);

        double pace = Maths.lerp(Maths.noise(seed ^ 0xBB67AE85L, age / 11.0, 0.5), 0.6, 7.0);
        speed = pace * Maths.lerp(strength(), 0.4, 1.0);
        x += Math.cos(heading) * speed * seconds;
        z += Math.sin(heading) * speed * seconds;
    }

    /** 0 at the beginning and the end of the life, 1 in between. */
    public double strength() {
        double flicker = 0.88 + 0.12 * Maths.noise(seed ^ 0x3C6EF372L, (age - skipped) / 6.0, 0.5);
        return steadyStrength() * flicker;
    }

    private double steadyStrength() {
        double part = age / lifetime;
        return Maths.smooth(0.0, FORMING * 1.4, part) * Maths.smooth(1.0, DYING, part);
    }

    /** How far the funnel has come down from the cloud: 0 not at all, 1 touches the ground. */
    public double touchdown() {
        double part = age / lifetime;
        return Maths.smooth(0.0, FORMING, part) * Maths.smooth(1.0, 0.93, part);
    }

    public boolean isOver() {
        return age >= lifetime;
    }

    /** Lets the tornado die soon, but from the strength it has now, so that it does not flare up first. */
    public void dissipate() {
        double end = lifetime * (1.0 - (1.0 - DYING) * Maths.inverseSmooth(steadyStrength()));
        if (end <= age) return;
        skipped += end - age;
        age = end;
    }

    /** Keeps the tornado at a place it cannot leave, and lets it die there. */
    public void halt(double atX, double atZ) {
        x = atX;
        z = atZ;
        speed = 0.0;
        dissipate();
    }

    public TornadoScale scale() {
        return scale;
    }

    public long seed() {
        return seed;
    }

    public double lifetime() {
        return lifetime;
    }

    public double age() {
        return age;
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public double heading() {
        return heading;
    }

    /** Blocks per second. */
    public double speed() {
        return speed;
    }
}

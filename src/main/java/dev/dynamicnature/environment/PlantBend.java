package dev.dynamicnature.environment;

import dev.dynamicnature.util.Maths;

/**
 * How far plants lean with the wind.
 *
 * <p>Plants are part of the landscape, which is expensive to draw again. That is why the wind is rounded to a few
 * directions and strengths: the landscape only changes when the wind has really changed.</p>
 *
 * @param direction one of {@value #DIRECTIONS} directions
 * @param strength  0 (upright) to {@value #STRENGTHS}
 */
public record PlantBend(int direction, int strength) {
    public static final PlantBend UPRIGHT = new PlantBend(0, 0);

    static final int DIRECTIONS = 16;
    static final int STRENGTHS = 6;
    /** Below this wind in metres per second nothing bends. */
    private static final double GENTLE = 4.0;
    private static final double FULL = 30.0;
    /** How far the top of a plant of one block height is pushed aside in the strongest wind. */
    private static final double FARTHEST = 0.44;

    public static PlantBend of(double windSpeed, double windAngle) {
        int strength = (int) Math.round(Maths.clamp01((windSpeed - GENTLE) / (FULL - GENTLE)) * STRENGTHS);
        if (strength == 0) return UPRIGHT;
        int direction = Math.floorMod((int) Math.round(windAngle / Maths.TWO_PI * DIRECTIONS), DIRECTIONS);
        return new PlantBend(direction, strength);
    }

    public boolean isUpright() {
        return strength == 0;
    }

    /** Shift of the top of a plant of one block height towards east. */
    public double east() {
        return Math.cos(direction * Maths.TWO_PI / DIRECTIONS) * distance();
    }

    /** The same towards south. */
    public double south() {
        return Math.sin(direction * Maths.TWO_PI / DIRECTIONS) * distance();
    }

    private double distance() {
        return FARTHEST * strength / STRENGTHS;
    }

    /**
     * A plant bends like a rod that is fixed in the ground: hardly at the bottom, most at the top.
     *
     * @param height above the ground in blocks
     * @return the share of the shift at this height, 1 at a height of one block
     */
    public static double shareAt(double height) {
        return height <= 0.0 ? 0.0 : Math.pow(height, 1.6);
    }
}

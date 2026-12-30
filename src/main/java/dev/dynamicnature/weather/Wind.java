package dev.dynamicnature.weather;

/**
 * Wind at one place.
 *
 * @param speed metres (blocks) per second, without gusts
 * @param angle direction the wind blows to, in radians
 */
public record Wind(double speed, double angle) {
    public double x() {
        return Math.cos(angle) * speed;
    }

    public double z() {
        return Math.sin(angle) * speed;
    }
}

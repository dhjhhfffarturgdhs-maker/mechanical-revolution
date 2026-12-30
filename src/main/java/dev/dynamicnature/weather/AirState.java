package dev.dynamicnature.weather;

import dev.dynamicnature.util.Maths;

/**
 * The state of the air (and of the ground below it) in a dimension.
 *
 * @param humidity  from 0 (bone dry) to 1 (saturated)
 * @param pressure  air pressure in hectopascals. Low pressure brings bad weather, so a falling barometer is a forecast.
 * @param windSpeed metres (blocks) per second, without gusts
 * @param windAngle direction the wind blows <i>to</i>, in radians. 0 is east (+X), a quarter turn is south (+Z).
 * @param soil      water in the ground, from 0 (cracked earth) to 1 (soaked). Rain fills it, heat empties it.
 */
public record AirState(double humidity, double pressure, double windSpeed, double windAngle, double soil) {
    public static final AirState CALM = new AirState(0.5, 1018.0, 2.0, 0.6, 0.6);

    /** 0 while there is enough water in the ground, 1 in the worst drought. */
    public double drought() {
        return Maths.smooth(0.35, 0.08, soil);
    }
}

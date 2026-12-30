package dev.dynamicnature.localization;

/** The eight directions of the compass. Winds are named after the direction they come <i>from</i>. */
public enum Compass {
    E, SE, S, SW, W, NW, N, NE;

    private static final Compass[] VALUES = values();

    /** Direction in which an angle points. 0 is east (+X), a quarter turn is south (+Z), as in Minecraft. */
    public static Compass towards(double angle) {
        return VALUES[Math.floorMod((int) Math.round(angle / (Math.PI / 4.0)), VALUES.length)];
    }

    /** Where a wind comes from that blows into the direction {@code angle}. */
    public static Compass windFrom(double angle) {
        return towards(angle + Math.PI);
    }

    public String translationKey() {
        return "compass.dynamicnature." + name().toLowerCase(java.util.Locale.ROOT);
    }
}

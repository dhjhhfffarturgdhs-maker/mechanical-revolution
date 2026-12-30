package dev.dynamicnature.seasons;

import java.util.Locale;
import java.util.Optional;

/** The four seasons in the order in which they follow each other. */
public enum Season {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER;

    private static final Season[] VALUES = values();

    public Season next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    public Season previous() {
        return VALUES[(ordinal() + VALUES.length - 1) % VALUES.length];
    }

    /** Lower-case name for commands, files and translation keys, for example {@code "spring"}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Season> byId(String id) {
        for (Season season : VALUES) {
            if (season.id().equals(id)) return Optional.of(season);
        }
        return Optional.empty();
    }

    /** Never fails: an unknown number (from a damaged file or packet) becomes spring. */
    public static Season byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : SPRING;
    }
}

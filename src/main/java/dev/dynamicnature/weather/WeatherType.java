package dev.dynamicnature.weather;

import static dev.dynamicnature.weather.WeatherProfile.calm;

import java.util.Locale;
import java.util.Optional;

/**
 * All kinds of weather.
 *
 * <p><b>Adding your own weather</b> takes three steps: add a line here, say in {@link WeatherTransitions} after which
 * weather it may come, and translate {@code weather.dynamicnature.<name>} in the language files. Rain, wind, fog, sky,
 * sounds and temperature follow from the profile by themselves.</p>
 */
public enum WeatherType {
    CLEAR(calm().wind(0.5, 5.0).moisture(-0.10).pressure(1022).minutes(7, 18)),
    LIGHT_RAIN(calm().precipitation(0.40).wind(2, 7).fog(0.10).darkness(0.25).temperature(-2)
            .moisture(0.20).pressure(1008).minutes(4, 9)),
    HEAVY_RAIN(calm().precipitation(0.90).wind(5, 12).fog(0.24).darkness(0.50).temperature(-4)
            .moisture(0.25).pressure(1000).minutes(4, 9)),
    THUNDERSTORM(calm().precipitation(0.90).thunder(0.60).wind(8, 16).fog(0.22).darkness(0.65).temperature(-5)
            .moisture(0.25).pressure(994).minutes(4, 8)),
    SEVERE_THUNDERSTORM(calm().precipitation(1.00).thunder(1.00).wind(14, 25).fog(0.28).darkness(0.85).temperature(-7)
            .moisture(0.25).pressure(984).minutes(3, 7).extreme()),
    STRONG_WIND(calm().wind(13, 23).darkness(0.10).temperature(-2)
            .moisture(-0.10).pressure(1001).minutes(3, 8)),
    FOG(calm().wind(0, 3).fog(0.55).darkness(0.15).temperature(-1)
            .moisture(0.25).pressure(1019).minutes(4, 9)),
    DENSE_FOG(calm().wind(0, 2).fog(0.95).darkness(0.25).temperature(-2)
            .moisture(0.30).pressure(1020).minutes(3, 7)),
    SNOWFALL(calm().precipitation(0.45).wind(2, 7).fog(0.20).darkness(0.20).temperature(-4)
            .moisture(0.10).pressure(1009).minutes(5, 11)),
    HEAVY_SNOWFALL(calm().precipitation(0.90).wind(5, 12).fog(0.45).darkness(0.35).temperature(-6)
            .moisture(0.15).pressure(1001).minutes(4, 9)),
    BLIZZARD(calm().precipitation(1.00).wind(18, 30).fog(0.85).darkness(0.50).temperature(-12)
            .moisture(0.10).pressure(985).minutes(4, 8).extreme()),
    EXTREME_FROST(calm().wind(1, 5).fog(0.12).temperature(-18)
            .moisture(-0.30).pressure(1034).minutes(6, 13).extreme()),
    HEAT_WAVE(calm().wind(0, 4).fog(0.05).temperature(12)
            .moisture(-0.35).pressure(1028).minutes(8, 16).extreme()),
    TORNADO(calm().precipitation(0.75).thunder(0.85).wind(20, 32).fog(0.12).darkness(0.90).temperature(-6)
            .moisture(0.20).pressure(972).minutes(3, 6).extreme()),
    SUPERSTORM(calm().precipitation(1.00).thunder(1.00).wind(26, 40).fog(0.36).darkness(1.00).temperature(-8)
            .moisture(0.30).pressure(966).minutes(4, 8).extreme());

    private static final WeatherType[] VALUES = values();

    private final WeatherProfile profile;

    WeatherType(WeatherProfile.Builder profile) {
        this.profile = profile.build();
    }

    public WeatherProfile profile() {
        return profile;
    }

    public boolean extreme() {
        return profile.extreme();
    }

    /** Weather that comes with moving storm cells: it gets worse when a cell arrives and better when it has passed. */
    public boolean hasStormCells() {
        return profile.thunder() > 0.0;
    }

    public boolean isWet() {
        return profile.precipitation() > 0.0;
    }

    /** Lower-case name for commands, files and translation keys, for example {@code "heavy_rain"}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "weather.dynamicnature." + id();
    }

    public static Optional<WeatherType> byId(String id) {
        for (WeatherType type : VALUES) {
            if (type.id().equals(id)) return Optional.of(type);
        }
        return Optional.empty();
    }

    /** Never fails: an unknown number (from a damaged file or packet) becomes clear weather. */
    public static WeatherType byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : CLEAR;
    }
}

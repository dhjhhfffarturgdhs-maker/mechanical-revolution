package dev.dynamicnature.seasons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.util.Colors;
import org.junit.jupiter.api.Test;

class SeasonPaletteTest {
    private static final int GREEN = 0xFF59AE30;

    private static SeasonPalette.Mood mood(Season season, double seasonality, double snow) {
        return new SeasonPalette.Mood(SeasonBlend.only(season), seasonality, 0.0, snow);
    }

    @Test
    void summerKeepsTheNormalColour() {
        assertEquals(GREEN, SeasonPalette.leaves(GREEN, mood(Season.SUMMER, 1.0, 0.0), 0.5, false));
    }

    @Test
    void autumnGoesFromYellowToRed() {
        int early = SeasonPalette.leaves(GREEN, mood(Season.AUTUMN, 1.0, 0.0), 0.0, false);
        int late = SeasonPalette.leaves(GREEN, mood(Season.AUTUMN, 1.0, 0.0), 0.7, false);
        assertTrue(Colors.red(early) > 180 && Colors.green(early) > 140, "the first trees should be yellow");
        assertTrue(Colors.red(late) > 150 && Colors.green(late) < 110, "later trees should be red");
        int birch = SeasonPalette.leaves(GREEN, mood(Season.AUTUMN, 1.0, 0.0), 1.0, true);
        assertTrue(Colors.green(birch) > 110, "birches never turn red");
    }

    @Test
    void theTropicsStayGreen() {
        for (Season season : Season.values()) {
            assertEquals(GREEN, SeasonPalette.leaves(GREEN, mood(season, 0.2, 0.0), 0.5, false));
        }
    }

    @Test
    void sprucesKeepTheirColourButNotUnderSnow() {
        assertEquals(GREEN, SeasonPalette.evergreen(GREEN, mood(Season.AUTUMN, 1.0, 0.0)));
        int snowy = SeasonPalette.evergreen(GREEN, mood(Season.WINTER, 1.0, 1.0));
        assertTrue(Colors.luminance(snowy) > Colors.luminance(GREEN) * 1.3, "snow should brighten spruces");
    }

    @Test
    void droughtMakesGrassYellow() {
        int dry = SeasonPalette.grass(GREEN, new SeasonPalette.Mood(SeasonBlend.only(Season.SUMMER), 1.0, 1.0, 0.0));
        assertTrue(Colors.red(dry) > Colors.red(GREEN) + 40, "dry grass should be more yellow");
    }
}

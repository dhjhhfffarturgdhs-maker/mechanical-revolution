package dev.dynamicnature.weather;

import dev.dynamicnature.seasons.SeasonBlend;

/**
 * Everything the weather engine knows about the world when it decides what comes next.
 *
 * @param seasons shares of the seasons
 * @param zone    climate of the region where the players are
 * @param celsius average temperature of the day in that region, without the influence of the weather
 * @param day     whether the sun is up. Thunderstorms like warm afternoons, fog likes the night.
 * @param rules   the settings
 */
public record WeatherContext(SeasonBlend seasons, ClimateZone zone, double celsius, boolean day, WeatherRules rules) {}

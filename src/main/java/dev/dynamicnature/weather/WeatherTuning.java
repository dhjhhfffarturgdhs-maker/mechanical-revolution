package dev.dynamicnature.weather;

/**
 * The server settings that clients must know. With them a client computes the same local weather as the server and
 * moves its own player by the same rules.
 *
 * @param stormIntensity     multiplies rain, thunder and darkness of storms
 * @param wind               multiplies the wind inside storm cells
 * @param windMovesPlayers   whether strong wind pushes players
 * @param tornadoLiftPlayers whether tornadoes pull players in
 */
public record WeatherTuning(double stormIntensity, double wind, boolean windMovesPlayers, boolean tornadoLiftPlayers) {
    public static final WeatherTuning DEFAULT = new WeatherTuning(1.0, 1.0, true, true);
}

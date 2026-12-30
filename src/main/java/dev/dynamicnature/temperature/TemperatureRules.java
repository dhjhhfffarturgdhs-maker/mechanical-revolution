package dev.dynamicnature.temperature;

/**
 * The temperature settings.
 *
 * @param enabled    whether the body temperature of players is simulated at all
 * @param difficulty 0.5 is gentle, 1 is normal, 2 is harsh
 * @param effects    whether cold and heat make players slow, weak or hungry
 * @param damage     whether the most extreme stage hurts
 */
public record TemperatureRules(boolean enabled, double difficulty, boolean effects, boolean damage) {
    public static final TemperatureRules DEFAULT = new TemperatureRules(true, 1.0, true, true);
}

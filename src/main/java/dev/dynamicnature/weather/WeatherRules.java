package dev.dynamicnature.weather;

/**
 * The settings the weather engine needs. They come from the config file, but this class does not know that.
 *
 * @param enabled          whether the engine controls the weather at all
 * @param frequency        how often it is not clear: 1 is normal, 2 is twice as often
 * @param duration         multiplies how long every weather lasts
 * @param stormIntensity   multiplies rain, thunder and darkness of storms
 * @param wind             multiplies the wind
 * @param lightning        multiplies the number of lightning strikes
 * @param extremes         whether rare extreme weather may happen by itself
 * @param tornadoFrequency how often a severe storm produces a tornado; 0 means never
 */
public record WeatherRules(
        boolean enabled, double frequency, double duration, double stormIntensity, double wind, double lightning,
        boolean extremes, double tornadoFrequency) {
    public static final WeatherRules DEFAULT = new WeatherRules(true, 1.0, 1.0, 1.0, 1.0, 1.0, true, 1.0);
}

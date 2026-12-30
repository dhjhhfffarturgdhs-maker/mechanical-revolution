package dev.dynamicnature.configuration;

/**
 * Settings of the built-in shaders.
 *
 * @param quality how much work they may do; {@link SceneQuality#OFF} switches them off completely
 * @param shadows blocks and leaves throw shadows
 * @param water   water and puddles mirror the world
 * @param clouds  soft clouds that follow the weather, instead of Minecraft's flat ones
 * @param mist    multiplies ground mist and light shafts, 0 = off
 * @param glow    multiplies the glow around bright things, 0 = off
 * @param colors  how strongly season and weather colour the picture, 0 = not at all
 * @param lens    rain drops in the view and shimmering air in the heat
 */
public record SceneSettings(SceneQuality quality, boolean shadows, boolean water, boolean clouds, double mist, double glow,
                            double colors, boolean lens) {
    public static final SceneSettings DEFAULT = new SceneSettings(SceneQuality.MEDIUM, true, true, true, 1.0, 1.0, 1.0, true);
}

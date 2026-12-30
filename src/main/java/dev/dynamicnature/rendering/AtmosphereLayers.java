package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.shaders.scene.SceneShaders;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;

/**
 * The top layer in Minecraft's stack of sky, fog, cloud and light values.
 *
 * <p>Every method receives the value that Minecraft has computed so far and returns the changed one. Minecraft asks
 * once per tick and blends between the ticks itself. Because the vanilla values are changed, and not the drawing, this
 * also reaches shader packs: they receive the new fog colour and light as their input.</p>
 */
public final class AtmosphereLayers {
    private static final float LOWER_CLOUDS_BY = 34.0F;

    private AtmosphereLayers() {}

    /** Called by the mixin while the client creates a world. */
    public static void addTo(EnvironmentAttributeSystem.Builder builder) {
        Hook.SKY.use();
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR,
                (color, tick) -> isActive() ? SkyPalette.sky(color, mood(), season()) : color);
        builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR,
                (color, tick) -> isActive() ? SkyPalette.fog(color, mood(), season()) : color);
        builder.addTimeBasedLayer(EnvironmentAttributes.CLOUD_COLOR,
                (color, tick) -> hideOwnClouds(isActive() ? SkyPalette.clouds(color, mood()) : color));
        builder.addTimeBasedLayer(EnvironmentAttributes.CLOUD_HEIGHT,
                (height, tick) -> isActive() ? height - LOWER_CLOUDS_BY * (float) mood().darkness() : height);
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_FACTOR,
                (factor, tick) -> isActive() ? factor * (float) SkyPalette.daylight(mood()) : factor);
        builder.addTimeBasedLayer(EnvironmentAttributes.STAR_BRIGHTNESS,
                (brightness, tick) -> isActive() ? brightness * (float) (1.0 - mood().darkness()) : brightness);
    }

    /** Minecraft does not draw invisible clouds at all. The colour itself is still needed by the built-in shaders. */
    private static int hideOwnClouds(int color) {
        return SceneShaders.drawsClouds() ? color & 0x00FFFFFF : color;
    }

    private static boolean isActive() {
        return ClientNature.get().isActive() && ClientSettings.get().skyColors();
    }

    private static SeasonBlend season() {
        return ClientNature.get().snapshot().date().blend();
    }

    /** What the weather does to the sky at the camera. */
    public static SkyPalette.Mood mood() {
        LocalWeather weather = ClientNature.get().weather();
        double surface = weather.get(Value.SURFACE);
        return new SkyPalette.Mood(weather.get(Value.DARKNESS), weather.get(Value.STORM), weather.get(Value.FOG) * surface,
                weather.get(Value.SNOW) * surface, weather.get(Value.DUST) * surface, weather.get(Value.HEAT), weather.get(Value.TORNADO));
    }
}

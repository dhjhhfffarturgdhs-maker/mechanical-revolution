package dev.dynamicnature.shaders;

import com.mojang.logging.LogUtils;
import dev.dynamicnature.configuration.ClientSettings;
import java.util.List;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/**
 * Decides which effects are drawn when a shader pack is active.
 *
 * <p>No mod can control every shader pack: a pack replaces the drawing of the sky, the fog and the light with its own
 * programs. What reliably works is to give the pack correct input. This mod sets Minecraft's own rain and thunder
 * strength, fog colour and fog distance, and packs read them as {@code rainStrength}, {@code fogColor} and so on. In
 * {@linkplain #useCompatibleEffects() compatible mode} the mod additionally leaves out effects that packs draw better
 * themselves or that would disturb them.</p>
 */
public final class ShaderSupport {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Names under which shader mods for Fabric are known. */
    private static final List<String> SHADER_MODS = List.of("iris", "optifabric", "canvas");

    private static ShaderBridge bridge = ShaderBridge.NONE;

    private ShaderSupport() {}

    /** Called once when all mods are loaded. */
    public static void detect() {
        bridge = IrisBridge.find().orElseGet(ShaderSupport::withoutApi);
        LOGGER.info("Shader support: {}", bridge.name());
    }

    /** A shader mod without the Iris API gives no information, so the careful answer is that shaders are always on. */
    private static ShaderBridge withoutApi() {
        for (String id : SHADER_MODS) {
            if (FabricLoader.getInstance().isModLoaded(id)) return new UnknownShaderMod(id);
        }
        return ShaderBridge.NONE;
    }

    private record UnknownShaderMod(String name) implements ShaderBridge {
        @Override
        public boolean isShaderPackActive() {
            return true;
        }
    }

    /** {@code true} if only the simple effects should be drawn that work together with every shader pack. */
    public static boolean useCompatibleEffects() {
        return switch (ClientSettings.get().shaders()) {
            case AUTOMATIC -> bridge.isShaderPackActive();
            case COMPATIBLE -> true;
            case ALL_EFFECTS -> false;
        };
    }

    /** Whether a shader pack of another mod is drawing. The built-in shaders of this mod then stay out of its way. */
    public static boolean isShaderPackActive() {
        return bridge.isShaderPackActive();
    }

    /** Name of the shader mod that was found, or nothing. */
    public static Optional<String> detectedName() {
        return bridge == ShaderBridge.NONE ? Optional.empty() : Optional.of(bridge.name());
    }

    static void warn(String message, Throwable problem) {
        LOGGER.warn(message, problem);
    }
}

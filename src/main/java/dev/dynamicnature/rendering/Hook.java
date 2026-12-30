package dev.dynamicnature.rendering;

import dev.dynamicnature.DynamicNature;
import java.util.ArrayList;
import java.util.List;

/**
 * The places where a mixin hooks the client side of the mod into Minecraft.
 *
 * <p>If another mod changes the same place, a mixin may silently not work. The game goes on without that effect, and
 * this list makes it possible to say in the log which one is missing.</p>
 */
public enum Hook {
    SKY, DAYLIGHT, FOG, CAMERA, SHADERS;

    private volatile boolean used;

    /** Called by the mixins every time they run. */
    public void use() {
        used = true;
    }

    boolean isUsed() {
        return used;
    }

    public static List<Hook> missing() {
        List<Hook> missing = new ArrayList<>();
        for (Hook hook : values()) {
            if (!hook.used) missing.add(hook);
        }
        return missing;
    }

    static void report() {
        List<Hook> missing = missing();
        if (!missing.isEmpty()) {
            DynamicNature.LOGGER.warn("These effects could not be connected with the game, probably because of another mod: {}", missing);
        }
    }
}

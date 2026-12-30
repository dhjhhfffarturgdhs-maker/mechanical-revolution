package dev.dynamicnature.particles;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.util.Maths;
import net.minecraft.client.Minecraft;

/**
 * Limits how many particles the mod creates.
 *
 * <p>Every tick there is a fixed amount of "tickets", and each new particle costs one. How many there are depends on the
 * settings of the mod, on Minecraft's own particle option, and on the frame rate: if the game becomes slow, the number
 * goes down by itself until it runs smoothly again.</p>
 */
public final class ParticleBudget {
    private static final double SMALLEST_SHARE = 0.15;

    private static double adaptiveShare = 1.0;
    private static int tickets;

    private ParticleBudget() {}

    /** Called at the start of every client tick. */
    public static void refill(Minecraft minecraft) {
        ClientSettings settings = ClientSettings.get();
        if (settings.adaptive()) {
            // Slowly up, quickly down: a slow game must recover fast, and the change must not be visible.
            boolean slow = minecraft.getFps() < settings.targetFps();
            adaptiveShare = Maths.clamp(adaptiveShare + (slow ? -0.02 : 0.004), SMALLEST_SHARE, 1.0);
        } else {
            adaptiveShare = 1.0;
        }
        tickets = (int) Math.round(settings.maxParticles() * vanillaShare(minecraft) * adaptiveShare);
    }

    private static double vanillaShare(Minecraft minecraft) {
        return switch (minecraft.options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.15;
        };
    }

    static boolean take() {
        if (tickets <= 0) return false;
        tickets--;
        return true;
    }

    /** What the number of attempts should be multiplied by. Effects use it to scale evenly. */
    public static double density() {
        return ClientSettings.get().particleDensity() * adaptiveShare;
    }
}

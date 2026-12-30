package dev.dynamicnature.simulation;

import net.minecraft.server.MinecraftServer;

/**
 * Lets the weather of a test run ahead. The game itself cannot run faster than 20 ticks per second in a test window.
 *
 * <p>This class is in the same package as the simulation, because players and other mods must not have this door.</p>
 */
public final class FastForward {
    private FastForward() {}

    public static void run(MinecraftServer server, int ticks) {
        ServerNature nature = ServerNature.get(server.overworld());
        if (nature == null) throw new AssertionError("the mod is not active in the overworld");
        for (int i = 0; i < ticks; i++) nature.tick();
    }
}

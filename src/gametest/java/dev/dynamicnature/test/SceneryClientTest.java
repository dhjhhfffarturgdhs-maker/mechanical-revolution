package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;

/** Takes pictures of an ordinary world in different seasons and weathers, without and with the built-in shaders. */
@SuppressWarnings("UnstableApiUsage")
public class SceneryClientTest implements FabricClientGameTest {
    private static final String SEED = System.getProperty("dynamicnature.test.seed", "dynamicnature");

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(SceneryClientTest::settings).create()) {
            TestServerContext server = world.getServer();
            world.getClientWorld().waitForChunksRender();
            Stage.prepare(context, server, "spectator", 8);
            Stage.shaders(context, SceneQuality.OFF);
            Stage.display(context, false);
            server.runCommand("dn season summer 50");
            server.runCommand("dn weather clear 0.3 200");
            server.runCommand("time set 3000");

            // First a look around, to find good places.
            int[] spawn = server.computeOnServer(running -> new int[] {running.getPlayerList().getPlayers().getFirst().getBlockX(), running.getPlayerList().getPlayers().getFirst().getBlockZ()});
            System.out.println("the world begins at " + spawn[0] + ", " + spawn[1]);
            for (int yaw = 0; yaw < 360; yaw += 90) {
                look(context, world, spawn[0], spawn[1], yaw, 5);
                Stage.picture(context, "around-" + yaw);
            }
            look(context, world, spawn[0], spawn[1], 45, 5);
            Stage.compare(context, "summer", SceneQuality.HIGH);
        }
    }

    private static void settings(WorldCreationUiState creator) {
        creator.setSeed(SEED);
        creator.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        creator.getGameRules().set(GameRules.ADVANCE_TIME, false, null);
        creator.getGameRules().set(GameRules.SPAWN_MOBS, false, null);
    }

    /** Puts the camera on the ground at a place and waits until everything around it is drawn. */
    private static void look(ClientGameTestContext context, TestSingleplayerContext world, int x, int z, int yaw, int pitch) {
        int y = world.getServer().computeOnServer(running -> {
            running.overworld().getChunk(x >> 4, z >> 4);
            return running.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        });
        world.getServer().runCommand("tp @a " + (x + 0.5) + " " + y + " " + (z + 0.5) + " " + yaw + " " + pitch);
        context.waitTicks(10);
        world.getClientWorld().waitForChunksRender();
        context.waitTicks(20);
    }
}

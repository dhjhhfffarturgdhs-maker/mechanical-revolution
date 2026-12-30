package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;

/** Takes pictures of an ordinary world in different seasons and weathers, without and with the built-in shaders. */
@SuppressWarnings("UnstableApiUsage")
public class SceneryClientTest implements FabricClientGameTest {
    private static final String SEED = "dynamicnature";
    private static final int EAST = -90;
    private static final int WEST = 90;

    @Override
    public void runTest(ClientGameTestContext context) {
        Stage.small(context);
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(SceneryClientTest::settings).create()) {
            TestServerContext server = world.getServer();
            Stage.prepare(context, server, "spectator", 10);
            Stage.shaders(context, SceneQuality.OFF);
            Stage.display(context, false);
            Viewpoint.Map map = survey(context, server);
            Viewpoint east = choose(map, "east", EAST);
            Viewpoint west = choose(map, "west", WEST);

            go(context, world, east);
            weather(context, server, "summer", "clear 0.3", 3000, 900);
            Stage.compare(context, "summer-day", SceneQuality.HIGH);
            weather(context, server, "autumn", "fog 0.4", 700, 900);
            Stage.compare(context, "autumn-morning", SceneQuality.HIGH);
            weather(context, server, "spring", "rain 1", 5000, 1500);
            Stage.compare(context, "spring-rain", SceneQuality.HIGH);
            weather(context, server, "spring", "clear 0.4", 9500, 700);
            Stage.compare(context, "after-the-rain", SceneQuality.HIGH);
            weather(context, server, "winter", "snow 1", 4000, 3500);
            Stage.compare(context, "winter-snowfall", SceneQuality.HIGH);
            weather(context, server, "winter", "clear 0.3", 18000, 900);
            Stage.compare(context, "winter-night", SceneQuality.HIGH);
            weather(context, server, "winter", "clear 0.3", 2500, 100);
            Stage.compare(context, "winter-day", SceneQuality.HIGH);

            go(context, world, west);
            weather(context, server, "summer", "clear 0.4", 12300, 1500);
            Stage.compare(context, "sunset", SceneQuality.HIGH);
            weather(context, server, "summer", "superstorm 1", 7000, 1500);
            Stage.compare(context, "storm", SceneQuality.HIGH);
            weather(context, server, "autumn", "clear 0.5", 8000, 1500);
            Stage.compare(context, "autumn-day-medium", SceneQuality.MEDIUM);
            Stage.compare(context, "autumn-day-low", SceneQuality.LOW);
        }
    }

    private static void settings(WorldCreationUiState creator) {
        creator.setSeed(SEED);
        creator.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        creator.getGameRules().set(GameRules.ADVANCE_TIME, false, null);
        creator.getGameRules().set(GameRules.SPAWN_MOBS, false, null);
    }

    /** Explores the land around the start. The rows are done one by one, so that the game does not stand still. */
    private static Viewpoint.Map survey(ClientGameTestContext context, TestServerContext server) {
        int[] start = server.computeOnServer(running -> {
            ServerPlayer player = running.getPlayerList().getPlayers().getFirst();
            return new int[] {player.getBlockX(), player.getBlockZ()};
        });
        System.out.println("the world begins at " + start[0] + ", " + start[1]);
        Viewpoint.Map map = new Viewpoint.Map(start[0], start[1]);
        for (int row = 0; row < map.rows(); row++) {
            int now = row;
            server.runOnServer(running -> map.survey(running.overworld(), now));
            context.waitTick();
        }
        return map;
    }

    private static Viewpoint choose(Viewpoint.Map map, String name, int yaw) {
        List<Viewpoint> best = map.best(yaw, 45, 3);
        System.out.println("places that look " + name + ": " + best);
        return best.getFirst();
    }

    /** Puts the camera at a place and waits until everything around it is drawn. */
    private static void go(ClientGameTestContext context, TestSingleplayerContext world, Viewpoint place) {
        world.getServer().runCommand(place.command(4));
        context.waitTicks(40);
        world.getClientWorld().waitForChunksRender(20 * 3600);
        context.waitTicks(40);
    }

    private static void weather(ClientGameTestContext context, TestServerContext server, String season, String weather, int time, int ticks) {
        server.runCommand("dn season " + season + " 55");
        server.runCommand("dn weather " + weather + " 200");
        server.runCommand("time set " + time);
        Stage.hurry(context, server, ticks);
        // Leaves and grass get their new colours little by little.
        context.waitTicks(400);
    }
}

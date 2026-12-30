package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.gamerules.GameRules;

/** An ordinary world, always the same one, in which pictures of seasons and storms are taken. */
@SuppressWarnings("UnstableApiUsage")
record Scenery(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, Viewpoint east, Viewpoint west) {
    private static final String SEED = "dynamicnature";
    private static final int VIEW = 10;

    /** Creates the world, looks for beautiful places and starts the test. */
    static void visit(ClientGameTestContext context, BiConsumer<Scenery, TestServerContext> test) {
        Stage.small(context);
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(Scenery::settings).create()) {
            TestServerContext server = world.getServer();
            Stage.prepare(context, server, "spectator", VIEW);
            Stage.shaders(context, SceneQuality.OFF);
            Stage.display(context, false);
            Viewpoint.Map map = survey(context, server);
            Scenery scenery = new Scenery(context, world, server, choose(map, "east", -90), choose(map, "west", 90));
            test.accept(scenery, server);
        }
    }

    private static void settings(WorldCreationUiState creator) {
        creator.setSeed(SEED);
        creator.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        creator.getGameRules().set(GameRules.ADVANCE_TIME, false, null);
        creator.getGameRules().set(GameRules.SPAWN_MOBS, false, null);
    }

    /** Explores the land around the next forest. The rows are done one by one, so that the game does not stand still. */
    private static Viewpoint.Map survey(ClientGameTestContext context, TestServerContext server) {
        BlockPos forest = server.computeOnServer(running -> {
            var found = running.overworld().findClosestBiome3d(biome -> biome.is(Biomes.FOREST), new BlockPos(0, 64, 0), 6400, 32, 64);
            return found == null ? BlockPos.ZERO : found.getFirst();
        });
        System.out.println("there is a forest at " + forest);
        Viewpoint.Map map = new Viewpoint.Map(forest.getX(), forest.getZ());
        for (int row = 0; row < map.rows(); row++) {
            int now = row;
            server.runOnServer(running -> map.survey(running.overworld(), now));
            context.waitTick();
        }
        return map;
    }

    private static Viewpoint choose(Viewpoint.Map map, String name, int yaw) {
        List<Viewpoint> best = map.best(yaw, 60, 3);
        System.out.println("places that look " + name + ": " + best);
        return best.getFirst();
    }

    /** Puts the camera at a place and waits until everything around it is drawn. */
    void go(Viewpoint place, int pitch) {
        server.runCommand(place.command(pitch));
        context.waitTicks(20);
        Stage.waitForLand(context, world);
    }

    /** @param weather name and strength */
    void weather(String season, int percent, String weather, int time, int ticks) {
        server.runCommand("dn season " + season + " " + percent);
        server.runCommand("dn weather " + weather + " 200");
        server.runCommand("time set " + time);
        Stage.hurry(context, server, ticks);
        // Leaves and grass get their new colours little by little.
        context.waitTicks(160);
        Stage.waitForLand(context, world);
    }

    void picture(String name, SceneQuality quality) {
        Stage.compare(context, name, quality);
    }
}

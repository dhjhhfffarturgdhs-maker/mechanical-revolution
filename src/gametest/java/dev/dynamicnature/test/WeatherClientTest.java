package dev.dynamicnature.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.registry.ModEntities;
import dev.dynamicnature.registry.ModItems;
import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.temperature.TemperatureSystem;
import dev.dynamicnature.weather.WeatherType;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Plays on an empty meadow: every weather, a tornado, freezing, clothes, keys and the other dimensions. */
@SuppressWarnings("UnstableApiUsage")
public class WeatherClientTest implements FabricClientGameTest {
    /** The client runs faster than the server here, so waiting for the server takes very many ticks. */
    private static final int PATIENCE = 20 * 3600;

    @Override
    public void runTest(ClientGameTestContext context) {
        Stage.small(context);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            TestServerContext server = world.getServer();
            world.getClientWorld().waitForChunksRender();
            Stage.prepare(context, server, "creative", 8);
            Stage.shaders(context, SceneQuality.OFF);
            context.waitTicks(20);
            Stage.checkConnections(context);

            everyWeather(context, server);
            keys(context);
            body(context, server);
            tornado(context, server);
            otherDimensions(context, world);
        }
    }

    private static void everyWeather(ClientGameTestContext context, TestServerContext server) {
        for (WeatherType type : WeatherType.values()) {
            if (type == WeatherType.TORNADO) continue;
            server.runCommand("dn weather " + type.id() + " 1 60");
            context.waitTicks(25);
            WeatherType seen = context.computeOnClient(minecraft -> ClientNature.get().snapshot().weather().type());
            Stage.check(seen == type, "the server has " + type + ", the client " + seen);
        }
        server.runCommand("dn weather clear");
        context.waitTicks(20);
    }

    /** Presses the three keys of the mod like a player. */
    private static void keys(ClientGameTestContext context) {
        Stage.shaders(context, SceneQuality.LOW);
        context.waitTicks(5);
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitTicks(3);
        Stage.check(context.computeOnClient(minecraft -> ClientSettings.get().scene().quality()) == SceneQuality.OFF, "the key J does not switch the shaders off");
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitTicks(3);
        Stage.check(context.computeOnClient(minecraft -> ClientSettings.get().scene().quality()) == SceneQuality.LOW, "the key J does not bring the old quality back");
        context.getInput().pressKey(InputConstants.KEY_N);
        context.waitTicks(3);
        Stage.check(context.computeOnClient(minecraft -> minecraft.screen != null), "the key N does not open the menu");
        context.setScreen(() -> null);
        Stage.shaders(context, SceneQuality.OFF);
    }

    /** Lets the player freeze, once without clothes and once in a fur. */
    private static void body(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("gamemode survival @a");
        server.runCommand("dn season winter 50");
        server.runCommand("dn weather extreme_frost 1 60");
        context.waitTicks(400);
        double naked = body(server);
        Stage.large(context);
        Stage.picture(context, "body-freezing");
        Stage.small(context);
        server.runCommand("kill @a");
        context.waitTicks(5);
        context.runOnClient(minecraft -> {
            if (minecraft.player != null) minecraft.player.respawn();
        });
        context.waitFor(minecraft -> minecraft.player != null && minecraft.player.isAlive(), 200);
        context.setScreen(() -> null);
        server.runOnServer(running -> {
            ServerPlayer player = running.getPlayerList().getPlayers().getFirst();
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.FUR_HAT));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.FUR_COAT));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.FUR_TROUSERS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.FUR_BOOTS));
        });
        context.waitTicks(400);
        double dressed = body(server);
        System.out.println("body after 20 seconds of extreme frost: " + naked + " without clothes, " + dressed + " in a fur");
        Stage.check(naked < -0.03, "nobody freezes in extreme frost: " + naked);
        Stage.check(dressed > naked, "the fur does not help: " + dressed + " and " + naked);
        server.runCommand("gamemode creative @a");
        server.runCommand("dn weather clear");
        server.runCommand("dn season summer 50");
        context.waitTicks(20);
    }

    private static double body(TestServerContext server) {
        return server.computeOnServer(running -> TemperatureSystem.lastReading(running.getPlayerList().getPlayers().getFirst()).body());
    }

    private static void tornado(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 5000");
        server.runCommand("dn weather tornado 1 60");
        Stage.hurry(context, server, 900);
        server.runCommand("dn tornado clear");
        server.runCommand("kill @e[type=dynamicnature:tornado]");
        server.runCommand("summon dynamicnature:tornado 60 -60 0");
        context.waitTicks(500);
        double[] place = server.computeOnServer(running -> {
            var tornado = running.overworld().getEntities(ModEntities.TORNADO, one -> !one.isRemoved()).stream().findFirst();
            return tornado.map(one -> new double[] {one.getX(), one.getZ()}).orElse(new double[] {60, 0});
        });
        // Always from the same distance, wherever it has gone.
        server.runCommand("tp @a " + (place[0] - 55) + " -60 " + place[1] + " -90 -14");
        context.waitTicks(20);
        Stage.compare(context, "tornado", SceneQuality.LOW);
        int seen = context.computeOnClient(minecraft -> {
            int count = 0;
            for (var entity : minecraft.level.entitiesForRendering()) {
                if (entity.getType() == ModEntities.TORNADO) count++;
            }
            return count;
        });
        Stage.check(seen > 0, "the client does not see the tornado");
        server.runCommand("dn tornado clear");
        server.runCommand("dn weather clear");
        server.runCommand("kill @e[type=dynamicnature:tornado]");
        Stage.shaders(context, SceneQuality.OFF);
        context.waitTicks(10);
    }

    /** The mod only works in the overworld. The Nether and the End must stay as they are, and the way back must work. */
    private static void otherDimensions(ClientGameTestContext context, TestSingleplayerContext world) {
        TestServerContext server = world.getServer();
        server.runCommand("gamemode spectator @a");
        for (String dimension : new String[] {"the_nether", "the_end"}) {
            server.runCommand("execute in minecraft:" + dimension + " run tp @a 0 80 0 0 20");
            context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension().identifier().getPath().equals(dimension), PATIENCE);
            world.getClientWorld().waitForChunksRender(PATIENCE);
            context.waitTicks(20);
            Stage.check(!context.computeOnClient(minecraft -> ClientNature.get().isActive()), "there is weather in " + dimension);
            Stage.compare(context, dimension, SceneQuality.LOW);
            Stage.shaders(context, SceneQuality.OFF);
        }
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 -60 0.5 0 0");
        context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension().identifier().getPath().equals("overworld"), PATIENCE);
        context.waitTicks(20);
        Stage.check(context.computeOnClient(minecraft -> ClientNature.get().isActive()), "after coming back there is no weather any more");
    }
}

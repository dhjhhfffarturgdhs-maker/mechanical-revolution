package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.weather.WeatherType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;

/** Plays on a dedicated server. Only there do all packets really go through a network. */
@SuppressWarnings("UnstableApiUsage")
public class ServerClientTest implements FabricClientGameTest {
    /** A server of its own only starts for somebody who has agreed to the EULA of Minecraft. */
    private static boolean mayStartServer() {
        try {
            return Files.readString(Path.of("eula.txt")).lines().anyMatch(line -> line.strip().equals("eula=true"));
        } catch (IOException missing) {
            return false;
        }
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!mayStartServer()) {
            System.out.println("The test on a dedicated server is skipped. It needs -Pminecraft_eula=true, which means that you agree to https://aka.ms/MinecraftEULA");
            return;
        }
        Stage.small(context);
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(); TestServerConnection connection = server.connect()) {
            connection.getClientWorld().waitForChunksRender();
            Stage.prepare(context, server, "creative", 6);
            Stage.shaders(context, SceneQuality.OFF);
            server.runCommand("dn season autumn 30");
            server.runCommand("dn weather storm 1 60");
            context.waitTicks(40);
            Season season = context.computeOnClient(minecraft -> ClientNature.get().snapshot().date().season());
            WeatherType weather = context.computeOnClient(minecraft -> ClientNature.get().snapshot().weather().type());
            System.out.println("over the network the client has heard: " + season + ", " + weather);
            Stage.check(season == Season.AUTUMN, "the client believes that it is " + season);
            Stage.check(weather == WeatherType.THUNDERSTORM, "the client believes in " + weather);
            context.waitTicks(200);
            Stage.large(context);
            Stage.picture(context, "server");
            server.runCommand("dn weather clear");
            context.waitTicks(20);
        }
        context.waitTicks(20);
        Stage.check(!context.computeOnClient(minecraft -> ClientNature.get().isActive()), "the weather of the server goes on in the menu");
    }
}

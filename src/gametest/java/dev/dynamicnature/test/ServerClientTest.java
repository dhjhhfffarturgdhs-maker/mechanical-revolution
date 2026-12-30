package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.weather.WeatherType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;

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
        // The usual setting of a server: whoever floats for more than four seconds is thrown out as a cheater.
        Properties properties = new Properties();
        properties.setProperty("allow-flight", "false");
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties); TestServerConnection connection = server.connect()) {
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
            Stage.small(context);
            fly(context, server);
        }
        context.waitTicks(20);
        Stage.check(!context.computeOnClient(minecraft -> ClientNature.get().isActive()), "the weather of the server goes on in the menu");
    }

    /** A tornado keeps a player in the air for longer than the server allows. That is no cheating. */
    private static void fly(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 600 4 true");
        server.runCommand("dn tornado spawn ef5");
        context.waitTicks(500);
        // At first he only sees it, so that his game gets to know it.
        server.runCommand("execute at @e[type=dynamicnature:tornado,limit=1] run tp @a ~-70 ~ ~");
        context.waitTicks(40);
        server.runCommand("execute at @e[type=dynamicnature:tornado,limit=1] run tp @a ~4 ~ ~");
        Report flight = Report.during(context, 260);
        System.out.println("on the server the player was up to " + flight.text("highest") + " high and " + flight.text("longestFlight") + " ticks in the air");
        Stage.check(flight.number("longestFlight") > 90.0, "the flight was too short to say anything: " + flight.text("longestFlight"));
        server.runCommand("kill @e[type=dynamicnature:tornado]");
    }
}

package dev.mechanicalrevolution.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;

/** Plays on a dedicated server. Only there do all messages really go through a network. */
@SuppressWarnings("UnstableApiUsage")
public class ServerClientTest implements FabricClientGameTest {
	/** A server of its own only starts for somebody who has agreed to the EULA of Minecraft. */
	private static boolean mayStartServer() {
		try {
			return Files.readString(Path.of("eula.txt")).lines().anyMatch(line -> line.strip().equals("eula=true"));
		} catch (IOException exception) {
			return false;
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!mayStartServer()) {
			System.out.println("The test on a dedicated server is skipped. It needs -Pminecraft_eula=true, which means that you agree to https://aka.ms/MinecraftEULA");
			return;
		}

		try (TestDedicatedServerContext server = context.worldBuilder().createServer(); TestServerConnection connection = server.connect()) {
			connection.getClientWorld().waitForChunksRender();
			Stage.prepare(context, server, "creative");
			WindowClientTest.openEverything(context, server, false);
			CameraClientTest.look(context, server, "server-");
			Stage.build(server, "car", new BlockPos(100, -60, 0));
			VehicleClientTest.drive(context, server, "server-car", new BlockPos(101, -59, 2), options -> options.keyUp, 60, 6);
			// Every block tells the players about itself.
			Stage.exhibit(server);
			server.runCommand("tp @a 19 -50 -8 0 45");
			context.waitTicks(80);
			context.takeScreenshot("server-showroom");
			Stage.check(context.computeOnClient(minecraft -> minecraft.player instanceof LocalPlayer && minecraft.level != null), "the connection is lost");
		}
	}
}

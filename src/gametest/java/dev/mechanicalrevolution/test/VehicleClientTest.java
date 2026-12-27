package dev.mechanicalrevolution.test;

import java.util.function.Function;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.client.flight.PilotInput;
import dev.mechanicalrevolution.client.gui.AircraftScreen;

/** Gets into vehicles like a player, drives and flies them with the keyboard and takes pictures on the way. */
@SuppressWarnings("UnstableApiUsage")
public class VehicleClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			Stage.prepare(context, world.getServer(), "creative");
			Stage.build(world.getServer(), "car", new BlockPos(0, -60, 0));
			drive(context, world.getServer(), "car", new BlockPos(1, -59, 2), options -> options.keyUp, 80, 8);
			Stage.build(world.getServer(), "helicopter", new BlockPos(60, -60, 0));
			drive(context, world.getServer(), "helicopter", new BlockPos(61, -59, 0), options -> options.keyJump, 160, 4);
			Stage.build(world.getServer(), "train", new BlockPos(120, -60, 0));
			world.getServer().runCommand("fill 121 -60 -100 121 -60 -1 minecraft:stone");
			world.getServer().runCommand("fill 121 -59 -100 121 -59 -1 minecraft:rail[shape=north_south]");
			drive(context, world.getServer(), "train", new BlockPos(121, -57, 4), options -> options.keyUp, 160, 8);
			Stage.build(world.getServer(), "trainer", new BlockPos(180, -60, 0));
			drive(context, world.getServer(), "trainer", new BlockPos(185, -59, 4), options -> options.keyJump, 240, 30);
			world.getServer().runCommand("fill 230 -61 -70 250 -61 20 minecraft:water");
			Stage.build(world.getServer(), "boat", new BlockPos(240, -60, 0));
			drive(context, world.getServer(), "boat", new BlockPos(241, -59, 1), options -> options.keyJump, 200, 8);
		}
	}

	/** Clicks the cockpit, reads the check and takes a seat. */
	static void board(ClientGameTestContext context, TestServerContext server, String name, BlockPos cockpit) {
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("tp @a " + (cockpit.getX() + 3.5) + " -60 " + (cockpit.getZ() + 0.5) + " 90 10");
		context.waitTicks(20);
		Stage.click(context, cockpit);
		context.waitTicks(10);
		Stage.check(context.computeOnClient(minecraft -> minecraft.screen instanceof AircraftScreen), name + ": there is no check before the start");
		context.takeScreenshot("vehicle-" + name + "-check");
		context.clickScreenButton("aircraft.mechanical_revolution.board");
		context.waitTicks(30);
		Stage.check(context.computeOnClient(minecraft -> PilotInput.isPilot()), name + ": the player does not sit in the cockpit");
		context.takeScreenshot("vehicle-" + name + "-inside");
	}

	static void drive(ClientGameTestContext context, TestServerContext server, String name, BlockPos cockpit, Function<Options, KeyMapping> key,
			int ticks, double least) {
		board(context, server, name, cockpit);
		Vec3 start = context.computeOnClient(minecraft -> minecraft.player.position());
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.getInput().holdKeyFor(key, ticks);
		context.takeScreenshot("vehicle-" + name);
		double way = context.computeOnClient(minecraft -> minecraft.player.position().distanceTo(start));
		Stage.check(way > least, name + ": has only moved " + way + " blocks");
		server.runCommand("ride @a dismount");
		context.waitTicks(10);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
	}
}

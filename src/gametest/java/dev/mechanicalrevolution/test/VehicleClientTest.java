package dev.mechanicalrevolution.test;

import java.util.function.Function;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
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
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("time set noon");
			ShowroomClientTest.build(world, "car", new BlockPos(0, -60, 0));
			drive(context, world, "car", new BlockPos(1, -59, 2), options -> options.keyUp, 80, 8);
			ShowroomClientTest.build(world, "helicopter", new BlockPos(60, -60, 0));
			drive(context, world, "helicopter", new BlockPos(61, -59, 0), options -> options.keyJump, 160, 4);
		}
	}

	private static void drive(ClientGameTestContext context, TestSingleplayerContext world, String name, BlockPos cockpit,
			Function<Options, KeyMapping> key, int ticks, double least) {
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		world.getServer().runCommand("tp @a " + (cockpit.getX() + 3.5) + " -60 " + (cockpit.getZ() + 0.5) + " 90 10");
		context.waitTicks(20);
		WindowClientTest.click(context, cockpit);
		context.waitTicks(10);
		check(context.computeOnClient(minecraft -> minecraft.screen instanceof AircraftScreen), name + ": there is no check before the start");
		context.takeScreenshot("vehicle-" + name + "-check");
		context.clickScreenButton("aircraft.mechanical_revolution.board");
		context.waitTicks(30);
		check(context.computeOnClient(minecraft -> PilotInput.isPilot()), name + ": the player does not sit in the cockpit");
		context.takeScreenshot("vehicle-" + name + "-inside");
		Vec3 start = context.computeOnClient(minecraft -> minecraft.player.position());
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.getInput().holdKeyFor(key, ticks);
		ShowroomClientTest.shoot(context, "vehicle-" + name);
		double way = context.computeOnClient(minecraft -> minecraft.player.position().distanceTo(start));
		check(way > least, name + ": has only moved " + way + " blocks");
		world.getServer().runCommand("ride @a dismount");
		context.waitTicks(10);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}

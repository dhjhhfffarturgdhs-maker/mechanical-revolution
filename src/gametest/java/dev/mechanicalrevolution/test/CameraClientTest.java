package dev.mechanicalrevolution.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.block.electric.CameraBlock;
import dev.mechanicalrevolution.block.electric.MonitorBlock;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.Watch;
import dev.mechanicalrevolution.client.camera.CameraStudio;
import dev.mechanicalrevolution.client.gui.CameraViewScreen;
import dev.mechanicalrevolution.client.gui.MonitorScreen;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Looks at a small yard through a camera: on a wall of monitors, in the window and on the full screen, by day and by night. */
@SuppressWarnings("UnstableApiUsage")
public class CameraClientTest implements FabricClientGameTest {
	private static final BlockPos BATTERY = new BlockPos(0, -60, 0);
	private static final BlockPos CAMERA = BATTERY.offset(2, 2, 0);

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("time set noon");
			ShowroomClientTest.build(world, "car", new BlockPos(-5, -60, 9));
			ShowroomClientTest.build(world, "bricks_scene", new BlockPos(4, -60, 13));
			ShowroomClientTest.build(world, "solar_field", new BlockPos(-6, -60, 17));
			world.getServer().runCommand("summon minecraft:cow 1.5 -60 9.5 {NoAI:1b,Rotation:[60f,0f]}");
			world.getServer().runCommand("summon minecraft:villager 4.5 -60 8.5 {NoAI:1b,Rotation:[160f,0f]}");
			world.getServer().runCommand("summon minecraft:creeper 7.5 -60 11.5 {NoAI:1b,Rotation:[140f,0f]}");
			world.getServer().runOnServer(server -> screens(server.overworld()));
			world.getServer().runCommand("tp @a 2.5 -60 3.6 180 -8");
			context.waitTicks(120);
			ShowroomClientTest.shoot(context, "camera-wall");
			WindowClientTest.click(context, BATTERY.offset(2, 0, 0));
			context.waitTicks(40);
			check(context.computeOnClient(minecraft -> minecraft.screen instanceof MonitorScreen), "the monitor has no window");
			check(context.computeOnClient(minecraft -> CameraStudio.lastPicture(CAMERA) != null), "the camera has taken no picture");
			context.takeScreenshot("camera-window");
			context.clickScreenButton("screen.mechanical_revolution.monitor.large");
			context.waitTicks(10);
			check(context.computeOnClient(minecraft -> minecraft.screen instanceof CameraViewScreen), "the picture does not fill the screen");
			ShowroomClientTest.shoot(context, "camera-full");
			WindowClientTest.close(context);
			WindowClientTest.close(context);
			check(context.computeOnClient(minecraft -> minecraft.screen == null && minecraft.getCameraEntity() == minecraft.player
					&& !minecraft.options.hideGui), "the player does not look through his own eyes again");
			ShowroomClientTest.shoot(context, "camera-after");
			world.getServer().runCommand("time set midnight");
			WindowClientTest.click(context, BATTERY.offset(1, 1, 0));
			context.waitTicks(120);
			context.takeScreenshot("camera-night");
			WindowClientTest.close(context);
		}
	}

	/** Six monitors with a camera on top and an accumulator next to them. */
	private static void screens(ServerLevel level) {
		level.setBlock(BATTERY, ModBlocks.ACCUMULATOR.defaultBlockState(), Block.UPDATE_ALL);

		if (level.getBlockEntity(BATTERY) instanceof AccumulatorBlockEntity battery) {
			battery.charge(battery.capacity());
		}

		for (int x = 1; x <= 3; x++) {
			for (int y = 0; y < 2; y++) {
				level.setBlock(BATTERY.offset(x, y, 0), ModBlocks.MONITOR.defaultBlockState().setValue(MonitorBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
			}
		}

		level.setBlock(CAMERA, ModBlocks.CAMERA.defaultBlockState().setValue(CameraBlock.FACING, Direction.UP), Block.UPDATE_ALL);

		if (level.getBlockEntity(CAMERA) instanceof CameraBlockEntity camera) {
			camera.setUp("Двір", new CameraPose(0, 12, 0), false, Watch.NOBODY);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}

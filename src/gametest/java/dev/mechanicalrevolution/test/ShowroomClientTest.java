package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.registry.ModBlocks;

/** Puts all blocks of the mod and some machines of the encyclopedia into a world and takes pictures of them. */
@SuppressWarnings("UnstableApiUsage")
public class ShowroomClientTest implements FabricClientGameTest {
	private static final int COLUMNS = 14;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			world.getServer().runCommand("gamemode spectator @a");
			world.getServer().runCommand("time set noon");
			world.getServer().runOnServer(server -> {
				List<Block> blocks = ModBlocks.all();

				for (int index = 0; index < blocks.size(); index++) {
					server.overworld().setBlock(new BlockPos(index % COLUMNS * 2, -58, index / COLUMNS * 2), blocks.get(index).defaultBlockState(), Block.UPDATE_ALL);
				}
			});
			picture(context, world, "showroom", "tp @a 13 -44 -6 0 50");
			build(world, "trainer", new BlockPos(100, -59, 0));
			picture(context, world, "airplane", "tp @a 96 -52 -8 -35 30");
			build(world, "helicopter", new BlockPos(140, -59, 0));
			picture(context, world, "helicopter", "tp @a 133 -52 -7 -40 25");
			build(world, "factory_2", new BlockPos(180, -59, 0));
			picture(context, world, "factory", "tp @a 184 -53 7 180 40");
			build(world, "conveyor_line", new BlockPos(220, -59, 0));
			picture(context, world, "conveyor", "tp @a 221 -55 9 180 40");
		}
	}

	private static void build(TestSingleplayerContext world, String scene, BlockPos corner) {
		world.getServer().runOnServer(server -> {
			ServerLevel level = server.overworld();

			for (GuideGameTest.Placed placed : GuideGameTest.scene(scene, corner)) {
				level.setBlock(placed.pos(), placed.state(), Block.UPDATE_ALL);
			}
		});
	}

	private static void picture(ClientGameTestContext context, TestSingleplayerContext world, String name, String place) {
		world.getServer().runCommand(place);
		context.waitTicks(20);
		world.getClientWorld().waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot(name);
	}
}

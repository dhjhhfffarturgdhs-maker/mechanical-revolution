package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

import dev.mechanicalrevolution.client.flight.PilotInput;

/** Leaves a world full of machines at the wheel of a car, comes back and finds everything as it was. */
@SuppressWarnings("UnstableApiUsage")
public class SaveClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		TestWorldSave save;
		Vec3 left;

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			Stage.prepare(context, world.getServer(), "creative");
			Stage.exhibit(world.getServer());
			Stage.build(world.getServer(), "warehouse_scene", new BlockPos(0, -60, 40));
			Stage.build(world.getServer(), "car", new BlockPos(20, -60, -20));
			VehicleClientTest.board(context, world.getServer(), "saved-car", new BlockPos(21, -59, -18));
			context.waitTicks(40);
			left = context.computeOnClient(minecraft -> minecraft.player.position());
			save = world.getWorldSave();
		}

		try (TestSingleplayerContext world = save.open()) {
			world.getClientWorld().waitForChunksRender();
			context.waitTicks(60);
			context.takeScreenshot("save-after");
			Vec3 found = context.computeOnClient(minecraft -> minecraft.player.position());
			Stage.check(context.computeOnClient(minecraft -> PilotInput.isPilot()), "the player does not sit in his car any more");
			Stage.check(found.distanceTo(left) < 1, "the player was at " + left + " and is at " + found);
			world.getServer().runOnServer(server -> compare(server.overworld()));
		}
	}

	private static void compare(ServerLevel level) {
		List<Block> blocks = Stage.allBlocks();

		for (int index = 0; index < blocks.size(); index++) {
			Block block = blocks.get(index);
			BlockPos pos = Stage.place(index);
			Stage.check(level.getBlockState(pos).is(block), block + " has become " + level.getBlockState(pos));
			Stage.check(!block.defaultBlockState().hasBlockEntity() || level.getBlockEntity(pos) != null, block + " has lost its content");
		}
	}
}

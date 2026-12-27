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
	/** Tells what everybody is waiting for if a world does not open. */
	private static Thread watch() {
		Thread watcher = new Thread(() -> {
			try {
				for (int seconds = 20; seconds <= 40; seconds += 20) {
					Thread.sleep(20_000);
					System.out.println("The world is still not open after " + seconds + " seconds.");
					Thread.getAllStackTraces().forEach((thread, trace) -> {
						if (trace.length > 0 && thread.getName().matches("(Server|Render|Worker|IO-Worker).*")) {
							System.out.println(thread.getName() + ": " + thread.getState());

							for (int line = 0; line < Math.min(40, trace.length); line++) {
								System.out.println("    " + trace[line]);
							}
						}
					});
				}
			} catch (InterruptedException exception) {
				// The world is open.
			}
		}, "Watcher");
		watcher.setDaemon(true);
		watcher.start();
		return watcher;
	}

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

		Thread watcher = watch();

		try (TestSingleplayerContext world = save.open()) {
			watcher.interrupt();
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

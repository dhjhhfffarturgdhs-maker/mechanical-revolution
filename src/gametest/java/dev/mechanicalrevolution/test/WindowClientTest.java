package dev.mechanicalrevolution.test;

import java.util.Set;
import java.util.TreeSet;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.block.electric.Electronics;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Clicks every block of the mod with an empty hand, as a player would, and takes a picture of every window that opens. */
@SuppressWarnings("UnstableApiUsage")
public class WindowClientTest implements FabricClientGameTest {
	private static final BlockPos PLACE = new BlockPos(0, -59, 3);
	private static final int LEAST_WINDOWS = 30;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			world.getServer().runCommand("gamemode creative @a");
			Set<String> opened = new TreeSet<>();

			for (Block block : ModBlocks.all()) {
				String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
				world.getServer().runCommand("tp @a 0.5 -60 0.5 0 10");
				world.getServer().runOnServer(server -> {
					ServerLevel level = server.overworld();
					level.setBlock(PLACE.below(), ModBlocks.ACCUMULATOR.defaultBlockState(), Block.UPDATE_ALL);

					if (level.getBlockEntity(PLACE.below()) instanceof AccumulatorBlockEntity battery) {
						battery.charge(battery.capacity());
					}

					level.setBlock(PLACE, block.defaultBlockState(), Block.UPDATE_ALL);
				});
				// Whatever has a screen needs some time to notice its electricity.
				context.waitTicks(block.defaultBlockState().hasProperty(Electronics.RUNNING) ? 50 : 3);
				click(context, PLACE);
				context.waitTicks(4);

				if (context.computeOnClient(minecraft -> minecraft.screen != null)) {
					opened.add(name);
					context.takeScreenshot("window-" + name);
					close(context);
				}
			}

			System.out.println("Windows: " + opened);

			if (opened.size() < LEAST_WINDOWS) {
				throw new AssertionError("Only these blocks have opened a window: " + opened);
			}
		}
	}

	/** Clicks a block with whatever the player holds. */
	static void click(ClientGameTestContext context, BlockPos pos) {
		context.runOnClient(minecraft -> minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false)));
	}

	/** Closes the open window like the escape key. */
	static void close(ClientGameTestContext context) {
		context.runOnClient(WindowClientTest::closeWindow);
		context.waitTicks(2);
	}

	private static void closeWindow(Minecraft minecraft) {
		if (minecraft.screen != null) {
			minecraft.screen.onClose();
		}
	}
}

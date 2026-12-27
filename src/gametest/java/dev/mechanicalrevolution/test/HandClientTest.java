package dev.mechanicalrevolution.test;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.phys.BlockHitResult;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.registry.ModItems;

/** Takes everything the mod adds into the hand: uses every item, sets up every block and breaks it again. */
@SuppressWarnings("UnstableApiUsage")
public class HandClientTest implements FabricClientGameTest {
	private static final BlockPos GROUND = new BlockPos(0, -61, 3);

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			Stage.prepare(context, world.getServer(), "creative");
			// Close enough to reach the ground in front of him, but not in the way of a block.
			world.getServer().runCommand("tp @a 0.5 -60 0.5 0 -60");
			context.waitTicks(10);
			useItems(context, world.getServer());
			setUpBlocks(context, world.getServer());
		}
	}

	private static void hold(ClientGameTestContext context, TestServerContext server, Item item) {
		server.runOnServer(running -> running.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
		context.waitTicks(2);
	}

	/** Uses every item in the air and on the ground and presses all buttons of the windows that open. */
	private static void useItems(ClientGameTestContext context, TestServerContext server) {
		List<String> opened = new ArrayList<>();
		for (Item item : ModItems.all()) {
			String name = BuiltInRegistries.ITEM.getKey(item).getPath();
			hold(context, server, item);
			context.runOnClient(minecraft -> minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND));
			context.waitTicks(3);
			visit(context, name, opened);
			hold(context, server, item);
			Stage.click(context, GROUND);
			context.waitTicks(3);
			visit(context, name + "-ground", opened);
		}

		System.out.println("Items with a window: " + opened);
	}

	private static void visit(ClientGameTestContext context, String name, List<String> opened) {
		if (context.computeOnClient(minecraft -> minecraft.screen != null)) {
			opened.add(name);
			context.takeScreenshot("item-" + name);
			Stage.pressEverything(context);
			Stage.close(context);
		}
	}

	private static void setUpBlocks(ClientGameTestContext context, TestServerContext server) {
		List<String> refused = new ArrayList<>();
		BlockPos place = GROUND.above();

		for (Block block : Stage.allBlocks()) {
			String name = BuiltInRegistries.BLOCK.getKey(block).getPath();

			if (block.asItem() == Items.AIR) {
				continue;
			}

			if (block instanceof LadderBlock) {
				server.runOnServer(running -> running.overworld().setBlock(place.south(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
			}

			hold(context, server, block.asItem());
			context.runOnClient(minecraft -> minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
					new BlockHitResult(place.getBottomCenter(), Direction.UP, GROUND, false)));
			context.waitTicks(2);

			if (!context.computeOnClient(minecraft -> minecraft.level.getBlockState(place).is(block))
					|| !server.computeOnServer(running -> running.overworld().getBlockState(place).is(block))) {
				refused.add(name);
			}

			context.runOnClient(minecraft -> minecraft.gameMode.startDestroyBlock(place, Direction.UP));
			context.waitTicks(6);
			Stage.check(server.computeOnServer(running -> running.overworld().getBlockState(place).isAir()), name + " cannot be broken");
		}

		Stage.check(refused.isEmpty(), "these blocks could not be set up: " + refused);
	}
}

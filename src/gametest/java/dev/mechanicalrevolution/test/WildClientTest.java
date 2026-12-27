package dev.mechanicalrevolution.test;

import java.util.Map;
import java.util.TreeMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;

/** Begins an ordinary world with mountains and caves, as players do. All other tests use an empty meadow. */
@SuppressWarnings("UnstableApiUsage")
public class WildClientTest implements FabricClientGameTest {
	/** Blocks around the player that are searched for ores in every direction. */
	private static final int REACH = 40;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
			world.getClientWorld().waitForChunksRender();
			context.waitTicks(40);
			context.takeScreenshot("wild");
			Map<String, Integer> ores = world.getServer().computeOnServer(server -> ores(server.overworld(), server.getPlayerList().getPlayers().getFirst()));
			System.out.println("Ores around the first player: " + ores);
			Stage.check(ores.getOrDefault("zinc", 0) > 10, "there is hardly any zinc: " + ores);
			Stage.check(ores.getOrDefault("bauxite", 0) > 0, "there is no bauxite: " + ores);
			Stage.check(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory()
					.contains(new ItemStack(ModItems.GUIDE_BOOK))), "the first player has got no handbook");
		}
	}

	private static Map<String, Integer> ores(ServerLevel level, ServerPlayer player) {
		Map<String, Integer> found = new TreeMap<>();
		BlockPos centre = player.blockPosition();

		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(centre.getX() - REACH, -60, centre.getZ() - REACH),
				new BlockPos(centre.getX() + REACH, 110, centre.getZ() + REACH))) {
			Block block = level.getBlockState(pos).getBlock();

			if (block == ModBlocks.ZINC_ORE || block == ModBlocks.DEEPSLATE_ZINC_ORE) {
				found.merge("zinc", 1, Integer::sum);
			} else if (block == ModBlocks.BAUXITE_ORE) {
				found.merge("bauxite", 1, Integer::sum);
			}
		}

		return found;
	}
}

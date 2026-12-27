package dev.mechanicalrevolution.test;

import java.util.Set;
import java.util.TreeSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.block.electric.Electronics;
import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Clicks every block of the mod with an empty hand, as a player would, and takes a picture of every window that opens. */
@SuppressWarnings("UnstableApiUsage")
public class WindowClientTest implements FabricClientGameTest {
	private static final BlockPos PLACE = new BlockPos(0, -59, 3);
	private static final int LEAST_WINDOWS = 40;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			Stage.prepare(context, world.getServer(), "creative");
			openEverything(context, world.getServer(), true);
			lookAtWind(context, world.getServer());
		}
	}

	/** Only a fan that turns has something to tell. */
	private static void lookAtWind(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(running -> {
			ServerLevel level = running.overworld();
			level.setBlock(PLACE, ModBlocks.FAN.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
			level.setBlock(PLACE.west(), ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
			level.setBlock(PLACE.east(2), Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);

			if (level.getBlockEntity(PLACE.west()) instanceof CreativeMotorBlockEntity motor) {
				motor.setValue(128);
			}
		});
		context.waitTicks(40);
		Stage.click(context, PLACE);
		context.waitTicks(10);
		context.takeScreenshot("window-fan-turning");
		Stage.close(context);
	}

	/** Opens the window of every block that has one and presses all its buttons. */
	static void openEverything(ClientGameTestContext context, TestServerContext server, boolean withPictures) {
		Set<String> opened = new TreeSet<>();

		for (Block block : ModBlocks.all()) {
			String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
			server.runCommand("tp @a 0.5 -60 0.5 0 10");
			server.runOnServer(running -> {
				ServerLevel level = running.overworld();
				level.setBlock(PLACE.below(), ModBlocks.ACCUMULATOR.defaultBlockState(), Block.UPDATE_ALL);

				if (level.getBlockEntity(PLACE.below()) instanceof AccumulatorBlockEntity battery) {
					battery.charge(battery.capacity());
				}

				level.setBlock(PLACE, block.defaultBlockState(), Block.UPDATE_ALL);
			});
			// Whatever has a screen needs some time to notice its electricity.
			context.waitTicks(block.defaultBlockState().hasProperty(Electronics.RUNNING) ? 50 : 3);
			Stage.click(context, PLACE);
			context.waitTicks(4);

			if (context.computeOnClient(minecraft -> minecraft.screen != null)) {
				opened.add(name);

				if (withPictures) {
					context.takeScreenshot("window-" + name);
				}

				Stage.pressEverything(context);
				Stage.close(context);
			}
		}

		System.out.println("Windows: " + opened);
		Stage.check(context.computeOnClient(minecraft -> minecraft.level != null), "the player has been thrown out of the world");
		Stage.check(opened.size() >= LEAST_WINDOWS, "only these blocks have opened a window: " + opened);
	}
}

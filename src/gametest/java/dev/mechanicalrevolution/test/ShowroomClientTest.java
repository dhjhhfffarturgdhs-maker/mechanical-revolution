package dev.mechanicalrevolution.test;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.registry.DecorBlocks;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Puts all blocks of the mod and some machines of the encyclopedia into a world and takes pictures of them. */
@SuppressWarnings("UnstableApiUsage")
public class ShowroomClientTest implements FabricClientGameTest {
	private static final int COLUMNS = 20;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			prepare(context, world, "spectator");
			world.getServer().runOnServer(server -> {
				List<Block> blocks = new ArrayList<>(ModBlocks.all());
				blocks.addAll(DecorBlocks.all());

				for (int index = 0; index < blocks.size(); index++) {
					server.overworld().setBlock(new BlockPos(index % COLUMNS * 2, -58, index / COLUMNS * 2), blocks.get(index).defaultBlockState(), Block.UPDATE_ALL);
				}
			});
			picture(context, world, "showroom", "tp @a 19 -42 -4 0 55");
			build(world, "trainer", new BlockPos(100, -59, 0));
			picture(context, world, "airplane", "tp @a 99 -54 -5 -40 25");
			build(world, "helicopter", new BlockPos(140, -59, 0));
			picture(context, world, "helicopter", "tp @a 136 -55 -4 -40 20");
			build(world, "factory_2", new BlockPos(180, -59, 0));
			picture(context, world, "factory", "tp @a 184.5 -56 6 180 28");
			build(world, "conveyor_line", new BlockPos(220, -59, 0));
			picture(context, world, "conveyor", "tp @a 222.5 -56 8 170 30");
			build(world, "train", new BlockPos(260, -60, 0));
			picture(context, world, "train", "tp @a 254 -56 5 -60 20");
			build(world, "car", new BlockPos(300, -59, 0));
			picture(context, world, "car", "tp @a 297 -57 -3 -40 22");
			build(world, "boat", new BlockPos(340, -59, 0));
			picture(context, world, "boat", "tp @a 337 -56 -3 -40 22");
			build(world, "bricks_scene", new BlockPos(380, -59, 0));
			picture(context, world, "boiler_house", "tp @a 384 -57 6 150 15");
			build(world, "builder_scene", new BlockPos(420, -60, 0));
			picture(context, world, "builder", "tp @a 423 -58 7 170 12");
			build(world, "filler_line", new BlockPos(460, -60, 0));
			picture(context, world, "filler", "tp @a 463 -58 7 172 15");
			build(world, "warehouse_scene", new BlockPos(500, -60, 0));
			picture(context, world, "warehouse", "tp @a 503.5 -57 8 175 22");
			build(world, "assembly_scene", new BlockPos(540, -60, 0));
			picture(context, world, "assembly_line", "tp @a 545.5 -57 8 176 15");
			build(world, "tracker_scene", new BlockPos(580, -60, 0));
			picture(context, world, "solar_trackers", "tp @a 582.5 -57 6 170 20");
			build(world, "wire_line", new BlockPos(620, -60, 0));
			picture(context, world, "wires", "tp @a 624.5 -58 8 175 5");
			build(world, "furnace_scene", new BlockPos(660, -60, 0));
			picture(context, world, "electric_furnace", "tp @a 661.5 -58 7 185 12");
		}
	}

	/** A larger window, empty hands, the sun high in the sky and no messages in the picture. */
	static void prepare(ClientGameTestContext context, TestSingleplayerContext world, String mode) {
		context.getInput().resizeWindow(1280, 720);
		world.getClientWorld().waitForChunksRender();
		world.getServer().runCommand("gamemode " + mode + " @a");
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("clear @a");
		context.waitTicks(5);
		context.runOnClient(minecraft -> minecraft.gui.getChat().clearMessages(true));
	}

	/** Builds a picture of the encyclopedia and fills all accumulators and tanks. */
	static void build(TestSingleplayerContext world, String scene, BlockPos corner) {
		world.getServer().runOnServer(server -> {
			ServerLevel level = server.overworld();

			for (GuideGameTest.Placed placed : GuideGameTest.scene(scene, corner)) {
				if (placed.state().is(Blocks.WATER)) {
					continue; // It would flow over the whole meadow.
				}

				if (placed.state().is(BlockTags.RAILS) && level.getBlockState(placed.pos().below()).isAir()) {
					level.setBlock(placed.pos().below(), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_ALL);
				}

				level.setBlock(placed.pos(), placed.state(), Block.UPDATE_ALL);
			}

			InsulatorBlockEntity last = null;

			for (GuideGameTest.Placed placed : GuideGameTest.scene(scene, corner)) {
				if (level.getBlockEntity(placed.pos()) instanceof AccumulatorBlockEntity battery) {
					battery.charge(battery.capacity());
				} else if (level.getBlockEntity(placed.pos()) instanceof TankBlockEntity tank) {
					tank.demonstrate();
				} else if (level.getBlockEntity(placed.pos()) instanceof InsulatorBlockEntity insulator) {
					if (last != null) {
						InsulatorBlockEntity.connect(last, insulator, Integer.MAX_VALUE);
					}

					last = insulator;
				}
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

package dev.mechanicalrevolution.test;

import net.minecraft.core.BlockPos;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Puts all blocks of the mod and some machines of the encyclopedia into a world and takes pictures of them. */
@SuppressWarnings("UnstableApiUsage")
public class ShowroomClientTest implements FabricClientGameTest {
	private int column;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			Stage.prepare(context, world.getServer(), "spectator");
			Stage.exhibit(world.getServer());
			picture(context, world, "showroom", "19 -42 -4 0 55");
			scene(context, world, "trainer", "airplane", -59, "-1 5 -5 -40 25");
			scene(context, world, "helicopter", "helicopter", -59, "-4 4 -4 -40 20");
			scene(context, world, "factory_2", "factory", -59, "4.5 3 6 180 28");
			scene(context, world, "conveyor_line", "conveyor", -59, "2.5 3 8 170 30");
			scene(context, world, "train", "train", -60, "-6 4 5 -60 20");
			scene(context, world, "car", "car", -59, "-3 2 -3 -40 22");
			scene(context, world, "boat", "boat", -59, "-3 3 -3 -40 22");
			scene(context, world, "bricks_scene", "boiler_house", -59, "4 2 6 150 15");
			scene(context, world, "builder_scene", "builder", -60, "3 2 7 170 12");
			scene(context, world, "filler_line", "filler", -60, "3 2 8 172 15");
			scene(context, world, "warehouse_scene", "warehouse", -60, "3.5 3 8 175 22");
			scene(context, world, "assembly_scene", "assembly_line", -60, "5.5 3 8 176 15");
			scene(context, world, "tracker_scene", "solar_trackers", -60, "2.5 3 6 170 20");
			scene(context, world, "wire_line", "wires", -60, "4.5 2 8 175 5");
			scene(context, world, "furnace_scene", "electric_furnace", -60, "1.5 2 7 185 12");
		}
	}

	/**
	 * Builds a picture of the encyclopedia at a place of its own.
	 *
	 * @param view position of the eyes, seen from the corner of the picture, and their direction
	 */
	private void scene(ClientGameTestContext context, TestSingleplayerContext world, String scene, String name, int height, String view) {
		BlockPos corner = new BlockPos(100 + 40 * column++, height, 0);
		String[] parts = view.split(" ");
		Stage.build(world.getServer(), scene, corner);
		picture(context, world, name, corner.getX() + Double.parseDouble(parts[0]) + " " + (corner.getY() + Double.parseDouble(parts[1])) + " "
				+ (corner.getZ() + Double.parseDouble(parts[2])) + " " + parts[3] + " " + parts[4]);
	}

	private static void picture(ClientGameTestContext context, TestSingleplayerContext world, String name, String view) {
		world.getServer().runCommand("tp @a " + view);
		context.waitTicks(20);
		world.getClientWorld().waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot(name);
	}
}

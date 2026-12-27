package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.block.electric.CameraBlock;
import dev.mechanicalrevolution.block.electric.Electronics;
import dev.mechanicalrevolution.block.electric.MonitorBlock;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.MonitorBlockEntity;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.MonitorWall;
import dev.mechanicalrevolution.camera.Watch;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Cameras that watch and monitors that find them. Whether the picture is pretty has to be judged by people. */
public class CameraGameTest {
	private static final BlockPos BATTERY = new BlockPos(3, 2, 1);

	private static CameraBlockEntity camera(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, ModBlocks.CAMERA.defaultBlockState().setValue(CameraBlock.FACING, Direction.UP));
		return helper.getBlockEntity(pos, CameraBlockEntity.class);
	}

	private static MonitorBlockEntity monitor(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, ModBlocks.MONITOR.defaultBlockState().setValue(MonitorBlock.FACING, Direction.SOUTH));
		return helper.getBlockEntity(pos, MonitorBlockEntity.class);
	}

	@GameTest(maxTicks = 200)
	public void monitorsListTheCamerasOfTheirNetwork(GameTestHelper helper) {
		Batteries.full(helper, BATTERY);
		MonitorBlockEntity monitor = monitor(helper, BATTERY.west());
		CameraBlockEntity near = camera(helper, BATTERY.above());
		near.setGivenName("  Двір\n");
		helper.setBlock(BATTERY.east(), ModBlocks.POWER_CABLE);
		CameraBlockEntity far = camera(helper, BATTERY.east(2));
		camera(helper, BATTERY.south(4));
		helper.runAfterDelay(2 * Batteries.NOTICED, () -> {
			helper.assertTrue(monitor.isRunning() && near.isRunning() && far.isRunning(), "something has no electricity");
			helper.assertTrue(monitor.feeds().stream().map(MonitorBlockEntity.Feed::pos).toList().equals(List.of(near.getBlockPos(), far.getBlockPos())),
					"the list is " + monitor.feeds());
			helper.assertTrue(monitor.feeds().getFirst().name().equals("Двір"), "the name is wrong");
			helper.assertTrue(near.getBlockPos().equals(monitor.chosen()), "the nearest camera comes first");
			monitor.showNext();
			helper.assertTrue(far.getBlockPos().equals(monitor.chosen()), "the next camera was not shown");
			helper.setBlock(BATTERY.east(), Blocks.AIR);
		});
		helper.runAfterDelay(4 * Batteries.NOTICED, () -> {
			helper.assertTrue(monitor.feeds().size() == 1 && near.getBlockPos().equals(monitor.chosen()), "it still shows a camera without a cable");
			helper.assertFalse(far.isRunning(), "a camera without a cable cannot work");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void aSignalShowsTheNextCamera(GameTestHelper helper) {
		Batteries.full(helper, BATTERY);
		MonitorBlockEntity monitor = monitor(helper, BATTERY.west());
		camera(helper, BATTERY.above());
		BlockPos second = camera(helper, BATTERY.east()).getBlockPos();
		helper.runAfterDelay(2 * Batteries.NOTICED, () -> {
			helper.assertFalse(second.equals(monitor.chosen()), "too early");
			helper.setBlock(BATTERY.west().above(), Blocks.REDSTONE_BLOCK);
		});
		helper.runAfterDelay(2 * Batteries.NOTICED + 5, () -> {
			helper.assertTrue(second.equals(monitor.chosen()), "the signal did nothing");
			helper.succeed();
		});
	}

	/** A camera with a view to the south and something at a distance of four blocks. */
	private static CameraBlockEntity guard(GameTestHelper helper, Watch watch) {
		Batteries.full(helper, BATTERY);
		CameraBlockEntity camera = camera(helper, BATTERY.above());
		camera.setUp("", new CameraPose(0, 15, 0), false, watch);
		return camera;
	}

	/** Somebody who stands still in front of the camera. */
	private static void visitor(GameTestHelper helper, EntityType<? extends Mob> kind) {
		helper.setBlock(BATTERY.south(5).below(), Blocks.STONE);
		helper.spawnWithNoFreeWill(kind, BATTERY.south(5));
	}

	private static boolean isAlarmed(GameTestHelper helper) {
		return helper.getBlockState(BATTERY.above()).getValue(CameraBlock.POWERED);
	}

	@GameTest(maxTicks = 200)
	public void camerasRaiseTheAlarm(GameTestHelper helper) {
		guard(helper, Watch.MONSTERS);
		helper.runAfterDelay(Batteries.NOTICED, () -> {
			helper.assertTrue(helper.getBlockState(BATTERY.above()).getValue(Electronics.RUNNING), "the camera has no electricity");
			helper.assertFalse(isAlarmed(helper), "nobody is there");
			visitor(helper, EntityType.ZOMBIE);
		});
		helper.runAfterDelay(Batteries.NOTICED + 15, () -> {
			helper.assertTrue(isAlarmed(helper), "the camera does not see the monster");

			for (int x = -2; x <= 2; x++) {
				for (int y = 0; y <= 3; y++) {
					helper.setBlock(BATTERY.south(3).offset(x, y, 0), Blocks.STONE);
				}
			}
		});
		helper.runAfterDelay(Batteries.NOTICED + 30, () -> {
			helper.assertFalse(isAlarmed(helper), "the camera sees through a wall");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void camerasKnowWhomToWatch(GameTestHelper helper) {
		guard(helper, Watch.PLAYERS);
		visitor(helper, EntityType.PIG);
		helper.runAfterDelay(Batteries.NOTICED, () -> {
			helper.assertFalse(isAlarmed(helper), "a pig is no player");
			helper.getBlockEntity(BATTERY.above(), CameraBlockEntity.class).setUp("", new CameraPose(180, 15, 0), false, Watch.ANIMALS);
		});
		helper.runAfterDelay(Batteries.NOTICED + 15, () -> {
			helper.assertFalse(isAlarmed(helper), "it has turned round and cannot see the pig");
			helper.getBlockEntity(BATTERY.above(), CameraBlockEntity.class).setUp("", new CameraPose(0, 15, 0), false, Watch.ANIMALS);
		});
		helper.runAfterDelay(Batteries.NOTICED + 30, () -> {
			helper.assertTrue(isAlarmed(helper), "the camera has not noticed the pig");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void monitorsFormOneScreen(GameTestHelper helper) {
		BlockPos corner = BATTERY.east();

		for (int x = 0; x < 3; x++) {
			for (int y = 0; y < 2; y++) {
				monitor(helper, corner.offset(x, y, 0));
			}
		}

		Batteries.full(helper, BATTERY);
		BlockPos last = corner.offset(2, 1, 0);
		CameraBlockEntity camera = camera(helper, last.above());
		helper.runAfterDelay(2 * Batteries.NOTICED, () -> {
			// Somebody who looks at screens that face south has the east on his right.
			MonitorWall wall = MonitorBlock.wall(helper.getLevel(), helper.absolutePos(last), helper.getBlockState(last));
			helper.assertTrue(wall.equals(new MonitorWall(2, 1, 3, 2)), "the wall is " + wall);
			MonitorBlockEntity first = MonitorBlockEntity.first(helper.getLevel(), helper.absolutePos(last));
			helper.assertTrue(first == helper.getBlockEntity(corner, MonitorBlockEntity.class), "the lower left monitor decides");
			helper.assertTrue(camera.isRunning(), "electricity has to pass through the monitors");
			helper.assertTrue(first.feeds().size() == 1, "the wall does not find the camera");
			helper.succeed();
		});
	}
}

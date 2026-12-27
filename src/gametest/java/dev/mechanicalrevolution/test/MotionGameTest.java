package dev.mechanicalrevolution.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.motion.BearingBlockEntity;
import dev.mechanicalrevolution.blockentity.motion.LinearMoverBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.entity.WeldEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Moves small structures in the real game and checks that every block arrives. */
public class MotionGameTest {
	private static final BlockPos MOVER = new BlockPos(3, 2, 1);

	private static CreativeMotorBlockEntity drive(GameTestHelper helper, BlockPos pos, Direction from, int rpm) {
		BlockPos motor = pos.relative(from);
		helper.setBlock(motor, ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, from.getOpposite()));
		CreativeMotorBlockEntity entity = helper.getBlockEntity(motor, CreativeMotorBlockEntity.class);
		entity.setValue(rpm);
		return entity;
	}

	private static void place(GameTestHelper helper, Block block, BlockPos pos, Direction front) {
		helper.setBlock(pos, block.defaultBlockState().setValue(FacingKineticBlock.FACING, front));
	}

	private static void weld(GameTestHelper helper, BlockPos from, BlockPos to) {
		helper.getLevel().addFreshEntity(new WeldEntity(helper.getLevel(), helper.absolutePos(from), helper.absolutePos(to)));
	}

	@GameTest(maxTicks = 400)
	public void actuatorPushesAndPullsAFrameWithAChest(GameTestHelper helper) {
		place(helper, ModBlocks.LINEAR_ACTUATOR, MOVER, Direction.SOUTH);
		helper.getBlockEntity(MOVER, LinearMoverBlockEntity.class).setValue(3);
		BlockPos frame = MOVER.south();
		helper.setBlock(frame, ModBlocks.STEEL_TRUSS);
		helper.setBlock(frame.above(), Blocks.CHEST);
		helper.getBlockEntity(frame.above(), ChestBlockEntity.class).setItem(4, new ItemStack(Items.DIAMOND, 7));
		weld(helper, frame, frame.above());
		CreativeMotorBlockEntity motor = drive(helper, MOVER, Direction.EAST, 256);
		helper.runAfterDelay(120, () -> {
			helper.assertBlockPresent(ModBlocks.STEEL_TRUSS, frame.south(3));
			helper.assertBlockPresent(Blocks.AIR, frame);
			ItemStack kept = helper.getBlockEntity(frame.above().south(3), ChestBlockEntity.class).getItem(4);
			helper.assertTrue(kept.is(Items.DIAMOND) && kept.getCount() == 7, "the chest has lost its content");
			motor.setValue(-256);
		});
		helper.runAfterDelay(300, () -> {
			helper.assertBlockPresent(ModBlocks.STEEL_TRUSS, frame);
			helper.assertBlockPresent(Blocks.CHEST, frame.above());
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 300)
	public void actuatorStopsInFrontOfAWall(GameTestHelper helper) {
		place(helper, ModBlocks.LINEAR_ACTUATOR, MOVER, Direction.SOUTH);
		BlockPos frame = MOVER.south();
		helper.setBlock(frame, ModBlocks.STEEL_TRUSS);
		helper.setBlock(frame.south(3), Blocks.STONE);
		drive(helper, MOVER, Direction.EAST, 256);
		helper.runAfterDelay(200, () -> {
			helper.assertBlockPresent(ModBlocks.STEEL_TRUSS, frame.south(2));
			helper.assertBlockPresent(Blocks.STONE, frame.south(3));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void hingeOpensAndClosesAGate(GameTestHelper helper) {
		BlockPos hinge = new BlockPos(3, 1, 3);
		place(helper, ModBlocks.ROTARY_BEARING, hinge, Direction.UP);
		helper.getBlockEntity(hinge, BearingBlockEntity.class).switchMode();
		BlockPos post = hinge.above();
		helper.setBlock(post, ModBlocks.STEEL_TRUSS);
		helper.setBlock(post.south(), ModBlocks.STEEL_TRUSS);
		helper.setBlock(post.south(2), ModBlocks.STEEL_TRUSS);
		drive(helper, hinge, Direction.DOWN, 256);
		BlockPos signal = hinge.west();
		helper.runAfterDelay(20, () -> helper.setBlock(signal, Blocks.REDSTONE_BLOCK));
		helper.runAfterDelay(160, () -> {
			// A positive quarter turn around the vertical axis leads from south to east.
			helper.assertBlockPresent(ModBlocks.STEEL_TRUSS, post.east(2));
			helper.assertBlockPresent(Blocks.AIR, post.south(2));
			helper.setBlock(signal, Blocks.AIR);
		});
		helper.runAfterDelay(320, () -> {
			helper.assertBlockPresent(ModBlocks.STEEL_TRUSS, post.south(2));
			helper.assertBlockPresent(Blocks.AIR, post.east(2));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void winchCarriesACreatureToTheCalledFloor(GameTestHelper helper) {
		BlockPos winch = new BlockPos(3, 7, 3);
		place(helper, ModBlocks.WINCH, winch, Direction.SOUTH);
		BlockPos platform = new BlockPos(3, 1, 3);

		for (BlockPos pos : BlockPos.betweenClosed(platform.offset(-1, 0, -1), platform.offset(1, 0, 1))) {
			helper.setBlock(pos.immutable(), ModBlocks.STEEL_TRUSS);
		}

		Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, platform.above().east());
		drive(helper, winch, Direction.EAST, 256);
		helper.getBlockEntity(winch, LinearMoverBlockEntity.class).switchMode();
		// The platform of a floor lies one block below its caller.
		helper.getBlockEntity(winch, LinearMoverBlockEntity.class).call(helper.absolutePos(new BlockPos(0, 5, 0)).getY());
		helper.runAfterDelay(200, () -> {
			helper.assertBlockPresent(ModBlocks.STEEL_TRUSS, platform.above(3));
			double feet = pig.getY() - helper.absolutePos(platform.above(4)).getY();
			helper.assertTrue(Math.abs(feet) < 0.3, "the pig stands " + feet + " blocks away from the platform");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void drillsWorkOnTheMove(GameTestHelper helper) {
		place(helper, ModBlocks.LINEAR_ACTUATOR, MOVER, Direction.SOUTH);
		helper.getBlockEntity(MOVER, LinearMoverBlockEntity.class).setValue(3);
		BlockPos chest = MOVER.south();
		helper.setBlock(chest, Blocks.CHEST);
		place(helper, ModBlocks.DRILL, chest.south(), Direction.SOUTH);
		weld(helper, chest, chest.south());

		for (int distance = 2; distance <= 4; distance++) {
			helper.setBlock(chest.south(distance), Blocks.COBBLESTONE);
		}

		drive(helper, MOVER, Direction.EAST, 128);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.CHEST, chest.south(3));
			ItemStack mined = helper.getBlockEntity(chest.south(3), ChestBlockEntity.class).getItem(0);
			helper.assertTrue(mined.is(Items.COBBLESTONE) && mined.getCount() == 3, "the chest holds " + mined);
		});
	}
}

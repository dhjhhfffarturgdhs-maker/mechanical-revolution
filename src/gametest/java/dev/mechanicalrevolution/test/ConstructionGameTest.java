package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.machine.BuilderBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.construction.BuildingBlocks;
import dev.mechanicalrevolution.construction.Construction;
import dev.mechanicalrevolution.construction.Plan;
import dev.mechanicalrevolution.construction.Site;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModItems;

/** Copies small buildings and lets the machine build them again. */
public class ConstructionGameTest {
	private static final BlockPos ORIGINAL = new BlockPos(0, 1, 0);
	private static final BlockPos COPY = new BlockPos(4, 1, 1);
	private static final BlockPos MACHINE = new BlockPos(2, 1, 5);

	/** Bricks, a stair, half a slab and a door. */
	private static Plan original(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}

		helper.setBlock(ORIGINAL, Blocks.STONE_BRICKS);
		helper.setBlock(ORIGINAL.east(), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
		helper.setBlock(ORIGINAL.above(), Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
		BlockState door = Blocks.OAK_DOOR.defaultBlockState();
		helper.setBlock(ORIGINAL.south(), door);
		helper.setBlock(ORIGINAL.south().above(), door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		Plan.Outcome outcome = Plan.capture(helper.getLevel(), helper.absolutePos(ORIGINAL), helper.absolutePos(ORIGINAL.offset(1, 1, 1)), Direction.NORTH);
		helper.assertTrue(outcome.plan() != null, "nothing was copied: " + outcome.problem());
		return outcome.plan();
	}

	@GameTest
	public void plansKeepBlocksAndTurnThem(GameTestHelper helper) {
		Plan plan = original(helper);
		helper.assertValueEqual(plan.count(), 4, "number of blocks, a door is one");
		helper.assertTrue(plan.entries(0).getFirst().state().is(Blocks.STONE_BRICKS), "the bricks come first");

		for (Plan.Entry entry : plan.entries(1)) {
			if (entry.state().is(Blocks.OAK_STAIRS)) {
				// Seen from above, a quarter turn against the clock leads from the east to the north.
				helper.assertTrue(entry.state().getValue(StairBlock.FACING) == Direction.NORTH, "the stair was not turned");
				helper.assertTrue(entry.pos().equals(BlockPos.ZERO), "the stair stands at " + entry.pos());
			}
		}

		helper.succeed();
	}

	@GameTest
	public void nothingIsCopiedForFree(GameTestHelper helper) {
		BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
		helper.assertTrue(BuildingBlocks.clean(wheat).getValue(CropBlock.AGE) == 0, "ripe wheat for one seed");
		helper.assertTrue(BuildingBlocks.clean(Blocks.LAVA_CAULDRON.defaultBlockState()).is(Blocks.CAULDRON), "lava for free");
		helper.assertTrue(BuildingBlocks.clean(Blocks.WATER.defaultBlockState()) == null, "water is not a block one can carry");
		helper.assertTrue(BuildingBlocks.clean(Blocks.AIR.defaultBlockState()) == null, "air");
		BlockState slab = Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE);
		helper.assertValueEqual(BuildingBlocks.cost(slab).getCount(), 2, "price of a double slab");
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void theMachineBuildsWithExactlyTheRightMaterial(GameTestHelper helper) {
		Plan plan = original(helper);
		helper.setBlock(MACHINE, ModBlocks.BUILDER.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.NORTH));
		helper.setBlock(MACHINE.west(), ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.EAST));
		helper.getBlockEntity(MACHINE.west(), CreativeMotorBlockEntity.class).setValue(128);
		helper.setBlock(MACHINE.south(), Blocks.CHEST);
		ChestBlockEntity chest = helper.getBlockEntity(MACHINE.south(), ChestBlockEntity.class);
		chest.setItem(0, new ItemStack(Items.STONE_BRICKS, 5));
		chest.setItem(1, new ItemStack(Items.OAK_STAIRS));
		chest.setItem(2, new ItemStack(Items.OAK_SLAB));
		ItemStack sheet = new ItemStack(ModItems.BLUEPRINT);
		sheet.set(ModComponents.PLAN, plan);
		sheet.set(ModComponents.SITE, new Site(helper.absolutePos(COPY), 0));
		BuilderBlockEntity machine = helper.getBlockEntity(MACHINE, BuilderBlockEntity.class);
		machine.setItem(0, sheet);
		// It has to say that the door is missing before it gets one.
		helper.runAfterDelay(120, () -> {
			helper.assertTrue(machine.status() == BuilderBlockEntity.Status.NO_MATERIAL, "the machine is " + machine.status());
			helper.assertTrue(machine.lacking().size() == 1 && machine.lacking().getFirst().item() == Items.OAK_DOOR, "it misses " + machine.lacking());
			chest.setItem(3, new ItemStack(Items.OAK_DOOR, 2));
		});
		helper.runAfterDelay(121, () -> helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.STONE_BRICKS, COPY);
			helper.assertBlockProperty(COPY.east(), StairBlock.FACING, Direction.EAST);
			helper.assertBlockProperty(COPY.above(), BlockStateProperties.SLAB_TYPE, SlabType.TOP);
			helper.assertBlockProperty(COPY.south().above(), BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
			helper.assertTrue(machine.status() == BuilderBlockEntity.Status.FINISHED, "the machine is " + machine.status());
			helper.assertValueEqual(chest.getItem(0).getCount(), 4, "bricks left");
			helper.assertValueEqual(chest.getItem(3).getCount(), 1, "doors left");
		}));
	}

	@GameTest
	public void creativeModeBuildsAtOnce(GameTestHelper helper) {
		Construction construction = new Construction(original(helper), new Site(helper.absolutePos(COPY), 0));
		// Something solid stands in the way of the bricks and must survive.
		helper.setBlock(COPY, Blocks.GOLD_BLOCK);
		int left = construction.finish(helper.getLevel(), helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE));
		helper.assertValueEqual(left, 1, "blocks without a place");
		helper.assertBlockPresent(Blocks.GOLD_BLOCK, COPY);
		helper.assertBlockPresent(Blocks.OAK_STAIRS, COPY.east());
		helper.assertTrue(construction.missing(helper.getLevel()).size() == 1, "only the bricks are missing");
		List<Plan.Entry> missing = construction.missing(helper.getLevel());
		helper.assertTrue(missing.getFirst().state().is(Blocks.STONE_BRICKS), "the bricks are missing");
		helper.succeed();
	}
}

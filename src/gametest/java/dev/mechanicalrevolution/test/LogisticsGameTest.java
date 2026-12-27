package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;

import dev.mechanicalrevolution.block.fluid.PipeBlock;
import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.block.logistics.BeltBlock;
import dev.mechanicalrevolution.block.logistics.ConveyorBlock;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ArmBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ConveyorBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.CrateBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.JunctionBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.logistics.ArmPoint;
import dev.mechanicalrevolution.logistics.ConveyorShape;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModComponents;

/** Lets items and liquids run through small systems in the real game. Belts lead south unless stated otherwise. */
public class LogisticsGameTest {
	private static final BlockPos START = new BlockPos(3, 2, 1);

	private static void belt(GameTestHelper helper, BlockPos pos, Direction travel) {
		belt(helper, pos, travel, ConveyorShape.STRAIGHT);
	}

	private static void belt(GameTestHelper helper, BlockPos pos, Direction travel, ConveyorShape shape) {
		helper.setBlock(pos, ModBlocks.CONVEYOR.defaultBlockState().setValue(BeltBlock.FACING, travel)
				.setValue(ConveyorBlock.SHAPE, shape));
	}

	/** Drives a belt that leads south from its east side. */
	private static void drive(GameTestHelper helper, BlockPos pos) {
		BlockPos motor = pos.east();
		helper.setBlock(motor, ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.WEST));
		helper.getBlockEntity(motor, CreativeMotorBlockEntity.class).setValue(128);
	}

	private static void put(GameTestHelper helper, BlockPos pos, Item item, int count) {
		boolean room = helper.getBlockEntity(pos, ConveyorBlockEntity.class).receive(new ItemStack(item, count), Direction.SOUTH, 0, 0, true);
		helper.assertTrue(room, "there is no room on the belt");
	}

	private static int count(GameTestHelper helper, BlockPos pos, Item item) {
		Container chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
		int count = 0;

		for (int slot = 0; slot < chest.getContainerSize(); slot++) {
			count += chest.getItem(slot).is(item) ? chest.getItem(slot).getCount() : 0;
		}

		return count;
	}

	@GameTest(maxTicks = 300)
	public void itemsRunUpAroundACornerIntoAChest(GameTestHelper helper) {
		belt(helper, START, Direction.SOUTH);
		belt(helper, START.south(), Direction.SOUTH, ConveyorShape.RISING);
		BlockPos corner = START.south(2).above();
		belt(helper, corner, Direction.WEST);
		belt(helper, corner.west(), Direction.WEST);
		helper.setBlock(corner.west(2), Blocks.CHEST);
		drive(helper, START);
		put(helper, START, Items.IRON_INGOT, 5);
		helper.succeedWhen(() -> {
			helper.assertTrue(count(helper, corner.west(2), Items.IRON_INGOT) == 5, "the items have not arrived");
			// Without a belt behind it the corner has become a curve by itself.
			helper.assertTrue(helper.getBlockState(corner).getValue(ConveyorBlock.SHAPE).isCurve(), "no curve");
		});
	}

	@GameTest(maxTicks = 300)
	public void liftsCarryItemsUp(GameTestHelper helper) {
		belt(helper, START, Direction.SOUTH);

		for (int height = 0; height < 3; height++) {
			belt(helper, START.south().above(height), Direction.SOUTH, ConveyorShape.LIFT);
		}

		BlockPos chest = START.south(2).above(2);
		helper.setBlock(chest, Blocks.CHEST);
		drive(helper, START);
		put(helper, START, Items.IRON_INGOT, 1);
		helper.succeedWhen(() -> helper.assertTrue(count(helper, chest, Items.IRON_INGOT) == 1, "the item has not arrived"));
	}

	@GameTest(maxTicks = 300)
	public void sorterSeparatesItems(GameTestHelper helper) {
		belt(helper, START, Direction.SOUTH);
		BlockPos sorter = START.south();
		helper.setBlock(sorter, ModBlocks.SORTER.defaultBlockState().setValue(BeltBlock.FACING, Direction.SOUTH));
		helper.getBlockEntity(sorter, JunctionBlockEntity.class).filter().setItem(0, new ItemStack(Items.IRON_INGOT));
		helper.setBlock(sorter.south(), Blocks.CHEST);
		helper.setBlock(sorter.west(), Blocks.CHEST);
		drive(helper, START);
		put(helper, START, Items.COPPER_INGOT, 2);
		helper.runAfterDelay(30, () -> put(helper, START, Items.IRON_INGOT, 3));
		helper.succeedWhen(() -> {
			helper.assertTrue(count(helper, sorter.south(), Items.IRON_INGOT) == 3, "wanted items went elsewhere");
			helper.assertTrue(count(helper, sorter.west(), Items.COPPER_INGOT) == 2, "other items went elsewhere");
		});
	}

	@GameTest(maxTicks = 300)
	public void loaderAndCrateSupplyABelt(GameTestHelper helper) {
		helper.setBlock(START.north(), ModBlocks.CRATE);
		CrateBlockEntity crate = helper.getBlockEntity(START.north(), CrateBlockEntity.class);
		crate.content().variant = ItemVariant.of(Items.COAL);
		crate.content().amount = 200;
		helper.setBlock(START, ModBlocks.LOADER.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.SOUTH));
		belt(helper, START.south(), Direction.SOUTH);
		helper.setBlock(START.south(2), Blocks.CHEST);
		drive(helper, START);
		// The belt gets its rotation from a second motor, because a loader does not pass it on to the front.
		drive(helper, START.south());
		helper.succeedWhen(() -> {
			int arrived = count(helper, START.south(2), Items.COAL);
			helper.assertTrue(arrived >= 32, "only " + arrived + " pieces have arrived");
			long onTheWay = helper.getBlockEntity(START.south(), ConveyorBlockEntity.class).line().cargo().stream()
					.mapToInt(cargo -> cargo.load().getCount()).sum();
			helper.assertTrue(crate.content().amount + onTheWay + arrived == 200, "items were lost or doubled");
		});
	}

	@GameTest(maxTicks = 400)
	public void armCarriesItemsBetweenChests(GameTestHelper helper) {
		BlockPos arm = new BlockPos(3, 2, 3);
		BlockPos from = arm.west(2);
		BlockPos to = arm.south(2);
		helper.setBlock(from, Blocks.CHEST);
		helper.setBlock(to, Blocks.CHEST);
		helper.getBlockEntity(from, ChestBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 20));
		helper.setBlock(arm, ModBlocks.MECHANICAL_ARM.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.SOUTH));
		ItemStack taught = new ItemStack(ModBlocks.MECHANICAL_ARM);
		taught.set(ModComponents.ARM_POINTS, List.of(new ArmPoint(helper.absolutePos(from), Direction.UP, false),
				new ArmPoint(helper.absolutePos(to), Direction.UP, true)));
		helper.getBlockEntity(arm, ArmBlockEntity.class).applyComponentsFromItemStack(taught);
		drive(helper, arm);
		helper.succeedWhen(() -> helper.assertTrue(count(helper, to, Items.IRON_INGOT) == 20, "the arm has not moved everything"));
	}

	private static void tank(GameTestHelper helper, BlockPos pos, Block block, int buckets) {
		helper.setBlock(pos, block);
		TankBlockEntity tank = helper.getBlockEntity(pos, TankBlockEntity.class);
		tank.tank().variant = buckets == 0 ? FluidVariant.blank() : FluidVariant.of(Fluids.WATER);
		tank.tank().amount = buckets * FluidConstants.BUCKET;
	}

	private static BlockState pump(Direction flow) {
		return ModBlocks.MECHANICAL_PUMP.defaultBlockState().setValue(FacingKineticBlock.FACING, flow);
	}

	@GameTest(maxTicks = 400)
	public void pumpFillsATankThroughPipesAndAValve(GameTestHelper helper) {
		tank(helper, START, ModBlocks.FLUID_TANK, 10);
		BlockPos pump = START.south();
		helper.setBlock(pump, pump(Direction.SOUTH));
		drive(helper, pump);
		BlockPos valve = pump.south(2);
		helper.setBlock(pump.south(), ModBlocks.FLUID_PIPE);
		helper.setBlock(valve, ModBlocks.VALVE.defaultBlockState().setValue(PipeBlock.OPEN, false));
		BlockPos goal = valve.south().above();
		helper.setBlock(valve.south(), ModBlocks.FLUID_PIPE);
		tank(helper, goal, ModBlocks.FLUID_TANK, 0);
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(helper.getBlockEntity(goal, TankBlockEntity.class).tank().amount == 0, "the closed valve leaks");
			helper.setBlock(valve, helper.getBlockState(valve).setValue(PipeBlock.OPEN, true));
		});
		helper.runAfterDelay(90, () -> helper.succeedWhen(() -> {
			long source = helper.getBlockEntity(START, TankBlockEntity.class).tank().amount;
			long arrived = helper.getBlockEntity(goal, TankBlockEntity.class).tank().amount;
			helper.assertTrue(arrived > 2 * FluidConstants.BUCKET, "hardly any water has arrived");
			helper.assertTrue(source + arrived == 10 * FluidConstants.BUCKET, "water was lost or created");
		}));
	}

	@GameTest
	public void drumKeepsItsContent(GameTestHelper helper) {
		tank(helper, START, ModBlocks.DRUM, 5);
		DataComponentMap components = helper.getBlockEntity(START, TankBlockEntity.class).collectComponents();
		helper.assertTrue(components.get(ModComponents.STORED_FLUID).amount() == 5 * FluidConstants.BUCKET, "content is lost");
		List<ItemStack> drops = Block.getDrops(helper.getBlockState(START), helper.getLevel(), helper.absolutePos(START),
				helper.getBlockEntity(START, TankBlockEntity.class), null, ItemStack.EMPTY);
		helper.assertTrue(drops.size() == 1 && drops.getFirst().get(ModComponents.STORED_FLUID) != null, "the dropped drum is empty");
		helper.succeed();
	}
}

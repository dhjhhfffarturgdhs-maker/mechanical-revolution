package dev.mechanicalrevolution.test;

import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.machine.MachineBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.ProcessingBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.item.UnfinishedItem;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModItems;

/** Runs every machine once in the real game. All of them turn at 256 RPM, four times the normal speed. */
public class MachineGameTest {
	private static final BlockPos MACHINE = new BlockPos(3, 2, 3);

	/** Places a machine that looks south together with a motor that drives it from the side or from behind. */
	private static MachineBlockEntity machine(GameTestHelper helper, Block block, boolean fromBehind) {
		helper.setBlock(MACHINE, block.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.SOUTH));
		Direction side = fromBehind ? Direction.NORTH : Direction.EAST;
		BlockPos motor = MACHINE.relative(side);
		helper.setBlock(motor, ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, side.getOpposite()));
		helper.getBlockEntity(motor, CreativeMotorBlockEntity.class).setValue(256);
		return helper.getBlockEntity(MACHINE, MachineBlockEntity.class);
	}

	private static int count(MachineBlockEntity machine, Predicate<ItemStack> wanted) {
		return machine.items().subList(machine.kind().firstOutput(), machine.kind().firstOutput() + machine.kind().outputs()).stream()
				.filter(wanted).mapToInt(ItemStack::getCount).sum();
	}

	private static void expect(GameTestHelper helper, MachineBlockEntity machine, Item item, int atLeast) {
		helper.succeedWhen(() -> {
			int found = count(machine, stack -> stack.is(item));
			helper.assertTrue(found >= atLeast, machine.kind() + " has made " + found + " of " + atLeast + " " + item);
		});
	}

	private static void processes(GameTestHelper helper, Block block, Item input, int count, Item output, int atLeast) {
		MachineBlockEntity machine = machine(helper, block, false);
		machine.setItem(0, new ItemStack(input, count));
		expect(helper, machine, output, atLeast);
	}

	@GameTest(maxTicks = 200)
	public void pressMakesPlates(GameTestHelper helper) {
		processes(helper, ModBlocks.PRESS, Items.IRON_INGOT, 3, ModItems.IRON_PLATE, 3);
	}

	@GameTest(maxTicks = 200)
	public void sawCutsLogs(GameTestHelper helper) {
		processes(helper, ModBlocks.SAW, Items.OAK_LOG, 2, Items.OAK_PLANKS, 12);
	}

	@GameTest(maxTicks = 300)
	public void crusherDoublesOre(GameTestHelper helper) {
		processes(helper, ModBlocks.CRUSHER, Items.IRON_ORE, 2, ModItems.CRUSHED_IRON, 4);
	}

	@GameTest(maxTicks = 200)
	public void formerDrawsWire(GameTestHelper helper) {
		processes(helper, ModBlocks.METAL_FORMER, Items.COPPER_INGOT, 2, ModItems.COPPER_WIRE, 8);
	}

	@GameTest(maxTicks = 200)
	public void grinderPolishesStone(GameTestHelper helper) {
		processes(helper, ModBlocks.INDUSTRIAL_GRINDER, Items.STONE, 2, Items.SMOOTH_STONE, 2);
	}

	@GameTest(maxTicks = 200)
	public void washerCleansCrushedOre(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.WASHING_MACHINE, false);
		machine.tanks().getFirst().add(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET);
		machine.setItem(0, new ItemStack(ModItems.CRUSHED_ZINC, 1));
		expect(helper, machine, ModItems.ZINC_NUGGET, 11);
	}

	@GameTest(maxTicks = 200)
	public void mixerBrewsBiofuel(GameTestHelper helper) {
		ProcessingBlockEntity machine = (ProcessingBlockEntity) machine(helper, ModBlocks.MIXER, false);
		machine.tanks().getFirst().add(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET);
		machine.setItem(0, new ItemStack(Items.POTATO, 6));
		helper.succeedWhen(() -> helper.assertTrue(machine.tanks().get(1).variant.isOf(ModFluids.BIOFUEL.source())
				&& machine.tanks().get(1).amount == FluidConstants.BUCKET / 4, "no biofuel in the output tank"));
	}

	@GameTest(maxTicks = 200)
	public void centrifugeSquashesSeeds(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.CENTRIFUGE, false);
		machine.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 6));
		helper.succeedWhen(() -> {
			helper.assertTrue(count(machine, stack -> stack.is(ModItems.PULP)) == 1, "no pulp");
			helper.assertTrue(machine.tanks().get(1).variant.isOf(ModFluids.LUBRICANT.source()), "no lubricant");
		});
	}

	@GameTest(maxTicks = 300)
	public void furnaceNeedsFuelAndMeltsAlloys(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.INDUSTRIAL_FURNACE, false);
		machine.setItem(0, new ItemStack(Items.COPPER_INGOT, 3));
		machine.setItem(1, new ItemStack(ModItems.ZINC_INGOT, 1));
		helper.runAfterDelay(100, () -> {
			helper.assertTrue(count(machine, stack -> true) == 0, "the furnace works without fuel");
			machine.setItem(machine.kind().fuelSlot(), new ItemStack(Items.COAL, 2));
		});
		helper.runAfterDelay(110, () -> expect(helper, machine, ModItems.BRASS_INGOT, 5));
	}

	@GameTest(maxTicks = 300)
	public void crafterFollowsItsPattern(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.MECHANICAL_CRAFTER, false);
		int template = MachineKind.CRAFTER.templateSlot();

		// Two planks above each other make sticks.
		for (int cell : new int[] {1, 4}) {
			machine.setItem(template + cell, new ItemStack(Items.OAK_PLANKS));
			helper.assertTrue(machine.canPlaceItem(cell, new ItemStack(Items.OAK_PLANKS)), "planks are refused");
			machine.setItem(cell, new ItemStack(Items.OAK_PLANKS, 2));
		}

		helper.assertFalse(machine.canPlaceItem(0, new ItemStack(Items.OAK_PLANKS)), "a cell without a picture takes items");
		expect(helper, machine, Items.STICK, 8);
	}

	@GameTest(maxTicks = 300)
	public void drillMinesStone(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.DRILL, true);
		BlockPos rock = MACHINE.south();
		helper.setBlock(rock, Blocks.STONE);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.AIR, rock);
			helper.assertTrue(count(machine, stack -> stack.is(Items.COBBLESTONE)) == 1, "no cobblestone collected");
		});
	}

	@GameTest(maxTicks = 300)
	public void sawFellsWholeTrees(GameTestHelper helper) {
		machine(helper, ModBlocks.SAW, false);
		BlockPos trunk = MACHINE.south();

		for (int height = 0; height < 4; height++) {
			helper.setBlock(trunk.above(height), Blocks.OAK_LOG);
		}

		helper.setBlock(trunk.above(4), Blocks.OAK_LEAVES);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.AIR, trunk);
			helper.assertBlockPresent(Blocks.AIR, trunk.above(3));
		});
	}

	@GameTest(maxTicks = 400)
	public void harvesterCutsAndReplants(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.HARVESTER, false);
		BlockPos crop = MACHINE.south(2);
		CropBlock wheat = (CropBlock) Blocks.WHEAT;
		helper.setBlock(crop.below(), Blocks.FARMLAND);
		helper.setBlock(crop, wheat.getStateForAge(wheat.getMaxAge()));
		helper.succeedWhen(() -> {
			helper.assertTrue(count(machine, stack -> stack.is(Items.WHEAT)) >= 1, "no wheat collected");
			helper.assertTrue(helper.getBlockState(crop).is(Blocks.WHEAT), "nothing was replanted");
		});
	}

	@GameTest(maxTicks = 200)
	public void deployerPlacesBlocks(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.DEPLOYER, true);
		helper.setBlock(MACHINE.south().below(), Blocks.STONE);
		helper.setBlock(MACHINE.south(2), Blocks.STONE);
		machine.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
		helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.COBBLESTONE, MACHINE.south()));
	}

	@GameTest(maxTicks = 300)
	public void fillerPoursInAndOut(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.FILLER, false);
		machine.tanks().getFirst().add(FluidVariant.of(Fluids.WATER), 2 * FluidConstants.BUCKET);
		machine.setItem(0, new ItemStack(Items.BUCKET, 2));
		helper.assertFalse(machine.canPlaceItem(0, new ItemStack(Items.STICK)), "sticks hold no water");
		helper.runAfterDelay(100, () -> {
			helper.assertValueEqual(count(machine, stack -> stack.is(Items.WATER_BUCKET)), 2, "filled buckets");
			helper.assertTrue(machine.tanks().getFirst().amount == 0, "water was left");
			machine.setItem(1, ItemStack.EMPTY);
			machine.setItem(2, ItemStack.EMPTY);
			machine.setItem(0, new ItemStack(Items.LAVA_BUCKET));
		});
		helper.runAfterDelay(200, () -> {
			helper.assertValueEqual(count(machine, stack -> stack.is(Items.BUCKET)), 1, "empty buckets");
			helper.assertTrue(machine.tanks().get(1).variant.isOf(Fluids.LAVA) && machine.tanks().get(1).amount == FluidConstants.BUCKET, "the lava is gone");
			helper.succeed();
		});
	}

	/** Something with a number of steps of an assembly line behind it. */
	private static ItemStack unfinished(int step) {
		ItemStack result = new ItemStack(ModItems.UNFINISHED_MECHANISM);
		result.set(ModComponents.ASSEMBLY_STEP, step);
		return result;
	}

	private static boolean isUnfinished(ItemStack stack, int step) {
		return stack.is(ModItems.UNFINISHED_MECHANISM) && UnfinishedItem.step(stack) == step;
	}

	@GameTest(maxTicks = 200)
	public void assemblerAddsTheNextPart(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.ASSEMBLER, false);
		ItemStack gear = new ItemStack(ModItems.BRASS_GEAR);
		helper.assertTrue(machine.canPlaceItem(1, gear) && !machine.canPlaceItem(0, gear), "a gear is a part, not the thing to be built");
		machine.setItem(0, new ItemStack(ModItems.BRASS_PLATE, 2));
		helper.assertFalse(machine.canPlaceItem(1, new ItemStack(ModItems.STEEL_ROD)), "rods come one step later");
		machine.setItem(1, new ItemStack(ModItems.BRASS_GEAR, 5));
		helper.succeedWhen(() -> {
			helper.assertValueEqual(count(machine, stack -> isUnfinished(stack, 1)), 2, "things with one part");
			helper.assertValueEqual(machine.getItem(1).getCount(), 3, "parts left");
		});
	}

	@GameTest(maxTicks = 200)
	public void machinesKeepToTheOrderOfSteps(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.PRESS, false);
		helper.assertFalse(machine.canPlaceItem(0, unfinished(3)), "the oil is still missing");
		helper.assertTrue(machine.canPlaceItem(0, unfinished(4)), "the last step was refused");
		machine.setItem(0, unfinished(4));
		expect(helper, machine, ModItems.PRECISION_MECHANISM, 1);
	}

	/** Three machines in a row hand the thing over until it is finished. */
	@GameTest(maxTicks = 400)
	public void assemblyLineFinishesAMechanism(GameTestHelper helper) {
		MachineBlockEntity first = machine(helper, ModBlocks.ASSEMBLER, false);
		BlockPos filler = MACHINE.south();
		BlockPos press = filler.south();
		BlockPos chest = press.south();

		for (BlockPos pos : new BlockPos[] {filler, press}) {
			Block block = pos.equals(filler) ? ModBlocks.FILLER : ModBlocks.PRESS;
			helper.setBlock(pos, block.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.SOUTH));
			helper.setBlock(pos.east(), ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.WEST));
			helper.getBlockEntity(pos.east(), CreativeMotorBlockEntity.class).setValue(128);
		}

		helper.setBlock(chest, Blocks.CHEST);
		helper.getBlockEntity(filler, MachineBlockEntity.class).tanks().getFirst().add(FluidVariant.of(ModFluids.LUBRICANT.source()), FluidConstants.BUCKET);
		first.setItem(0, unfinished(2));
		first.setItem(1, new ItemStack(ModItems.COPPER_WIRE, 1));
		helper.succeedWhen(() -> helper.assertTrue(helper.getBlockEntity(chest, ChestBlockEntity.class).getItem(0).is(ModItems.PRECISION_MECHANISM),
				"the mechanism has not arrived"));
	}

	@GameTest(maxTicks = 200)
	public void fillerWetsPowder(GameTestHelper helper) {
		MachineBlockEntity machine = machine(helper, ModBlocks.FILLER, false);
		machine.tanks().getFirst().add(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET);
		machine.setItem(0, new ItemStack(Items.WHITE_CONCRETE_POWDER, 4));
		helper.succeedWhen(() -> {
			helper.assertValueEqual(count(machine, stack -> stack.is(Items.WHITE_CONCRETE)), 4, "concrete");
			helper.assertTrue(machine.tanks().getFirst().amount == FluidConstants.BUCKET * 6 / 10, "the wrong amount of water was used");
		});
	}
}

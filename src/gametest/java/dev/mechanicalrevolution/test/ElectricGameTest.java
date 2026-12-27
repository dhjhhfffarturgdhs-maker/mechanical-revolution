package dev.mechanicalrevolution.test;

import java.util.stream.IntStream;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.block.electric.AccumulatorBlock;
import dev.mechanicalrevolution.block.electric.ElectricLampBlock;
import dev.mechanicalrevolution.block.electric.Electronics;
import dev.mechanicalrevolution.block.electric.InsulatorBlock;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.SolarBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.ElectricFurnaceBlockEntity;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;

/** Solar panels, hanging wires and everything that takes electricity from an accumulator. */
public class ElectricGameTest {
	private static final BlockPos BATTERY = new BlockPos(1, 2, 2);
	private static final BlockPos LAMP = BATTERY.east(2);

	private static void lamp(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, ModBlocks.ELECTRIC_LAMP);
	}

	private static boolean isLit(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockState(pos).getValue(ElectricLampBlock.LIT);
	}

	private static InsulatorBlockEntity insulator(GameTestHelper helper, BlockPos pos, Direction facing) {
		helper.setBlock(pos, ModBlocks.INSULATOR.defaultBlockState().setValue(InsulatorBlock.FACING, facing));
		return helper.getBlockEntity(pos, InsulatorBlockEntity.class);
	}

	@GameTest(maxTicks = 200)
	public void panelsChargeTheAccumulator(GameTestHelper helper) {
		AccumulatorBlockEntity battery = Batteries.empty(helper, BATTERY);
		helper.setBlock(BATTERY.east(), ModBlocks.POWER_CABLE);
		// The second panel is only connected through the first one.
		helper.setBlock(BATTERY.east(2), ModBlocks.SOLAR_PANEL);
		helper.setBlock(BATTERY.east(3), ModBlocks.SOLAR_PANEL);
		SolarBlockEntity panel = helper.getBlockEntity(BATTERY.east(3), SolarBlockEntity.class);
		helper.runAfterDelay(140, () -> {
			// Both have worked for at least four seconds. At night this is nothing, which is right as well.
			double least = 0.8 * panel.fillLevel() * 2 * 400 * 4;
			helper.assertTrue(battery.energy() >= least, "only " + battery.energy() + " J instead of " + least);
			helper.assertTrue(battery.energy() <= 2 * 400 * 8, "too much: " + battery.energy() + " J");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void nothingShinesWithoutAnAccumulator(GameTestHelper helper) {
		helper.setBlock(BATTERY.east(), ModBlocks.POWER_CABLE);
		lamp(helper, LAMP);
		helper.runAfterDelay(Batteries.NOTICED, () -> {
			helper.assertFalse(isLit(helper, LAMP), "a cable alone gives no electricity");
			Batteries.full(helper, BATTERY);
		});
		helper.runAfterDelay(2 * Batteries.NOTICED, () -> {
			helper.assertTrue(isLit(helper, LAMP), "the lamp stays dark");
			helper.setBlock(LAMP.south(), Blocks.REDSTONE_BLOCK);
		});
		helper.runAfterDelay(2 * Batteries.NOTICED + 5, () -> {
			helper.assertFalse(isLit(helper, LAMP), "a signal has to switch it off at once");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void aLampUsesSixtyWatts(GameTestHelper helper) {
		AccumulatorBlockEntity battery = Batteries.full(helper, BATTERY);
		lamp(helper, BATTERY.east());
		helper.runAfterDelay(90, () -> {
			double used = AccumulatorBlockEntity.CAPACITY - battery.energy();
			helper.assertTrue(used > 230 && used < 370, "used " + used + " J in 90 ticks");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 300)
	public void wiresCarryElectricity(GameTestHelper helper) {
		BlockPos far = BATTERY.offset(5, 0, 3);
		Batteries.full(helper, BATTERY);
		InsulatorBlockEntity first = insulator(helper, BATTERY.above(), Direction.UP);
		helper.setBlock(far, ModBlocks.POWER_CABLE);
		InsulatorBlockEntity second = insulator(helper, far.above(), Direction.UP);
		lamp(helper, far.south());
		helper.assertTrue(InsulatorBlockEntity.connect(first, second, 1) == InsulatorBlockEntity.Result.NOT_ENOUGH, "one piece is too short");
		helper.assertTrue(InsulatorBlockEntity.connect(first, second, 64) == InsulatorBlockEntity.Result.DONE, "the wire was refused");
		helper.assertTrue(InsulatorBlockEntity.connect(second, first, 64) == InsulatorBlockEntity.Result.TWICE, "one wire is enough");
		helper.runAfterDelay(Batteries.NOTICED, () -> {
			helper.assertTrue(isLit(helper, far.south()), "no electricity comes through the wire");
			helper.destroyBlock(BATTERY.above());
			helper.assertTrue(second.wires().isEmpty(), "the other end still holds the wire");
			helper.assertItemEntityPresent(ModItems.COPPER_WIRE, BATTERY.above(), 2);
		});
		helper.runAfterDelay(2 * Batteries.NOTICED, () -> {
			helper.assertFalse(isLit(helper, far.south()), "the lamp shines without a wire");
			helper.succeed();
		});
	}

	@GameTest
	public void theFootOfAnInsulatorIsItsSocket(GameTestHelper helper) {
		BlockPos cable = BATTERY.east();
		// A cable that is put into the world without a player learns about its neighbours when they appear.
		helper.setBlock(cable, ModBlocks.POWER_CABLE);
		insulator(helper, cable.above(), Direction.UP);
		insulator(helper, cable.east(), Direction.UP);
		BlockState state = helper.getBlockState(cable);
		helper.assertTrue(state.getValue(BlockStateProperties.UP), "the insulator stands on the cable");
		helper.assertFalse(state.getValue(BlockStateProperties.EAST), "the insulator beside it does not touch the cable");
		helper.succeed();
	}

	@GameTest
	public void playersHangUpWires(GameTestHelper helper) {
		BlockPos far = BATTERY.east(5);
		insulator(helper, BATTERY, Direction.UP);
		insulator(helper, far, Direction.UP);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.COPPER_WIRE, 10));
		helper.useBlock(BATTERY, player);
		helper.useBlock(far, player);
		ItemStack left = player.getItemInHand(InteractionHand.MAIN_HAND);
		helper.assertTrue(helper.getBlockEntity(far, InsulatorBlockEntity.class).wires().size() == 1, "there is no wire");
		helper.assertTrue(left.getCount() == 8, "five blocks need two pieces, but " + left.getCount() + " of ten are left");
		helper.assertTrue(ItemStack.isSameItemSameComponents(left, new ItemStack(ModItems.COPPER_WIRE)), "the wire still remembers its first end");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH));
		helper.useBlock(far, player);
		helper.assertTrue(helper.getBlockEntity(BATTERY, InsulatorBlockEntity.class).wires().isEmpty(), "the wrench has to take the wire off");
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void electricFurnaceSmeltsWithoutFuel(GameTestHelper helper) {
		BlockPos place = BATTERY.east();
		helper.setBlock(place, ModBlocks.ELECTRIC_FURNACE);
		ElectricFurnaceBlockEntity furnace = helper.getBlockEntity(place, ElectricFurnaceBlockEntity.class);
		furnace.setItem(0, new ItemStack(Items.RAW_IRON, 8));
		helper.runAfterDelay(Batteries.NOTICED, () -> {
			helper.assertTrue(furnace.getItem(0).getCount() == 8, "it works without electricity");
			Batteries.full(helper, BATTERY);
		});
		helper.succeedWhen(() -> {
			int made = IntStream.range(3, 6).mapToObj(furnace::getItem).filter(stack -> stack.is(Items.IRON_INGOT)).mapToInt(ItemStack::getCount).sum();
			helper.assertTrue(made == 8, made + " ingots");
			double used = AccumulatorBlockEntity.CAPACITY - helper.getBlockEntity(BATTERY, AccumulatorBlockEntity.class).energy();
			helper.assertTrue(used > 11_500 && used < 12_500, "used " + used + " J");
		});
	}

	@GameTest(maxTicks = 200)
	public void accumulatorsShareTheirCharge(GameTestHelper helper) {
		AccumulatorBlockEntity full = Batteries.full(helper, BATTERY);
		AccumulatorBlockEntity half = Batteries.empty(helper, BATTERY.north());
		half.charge(0.5 * AccumulatorBlockEntity.CAPACITY);
		helper.setBlock(BATTERY.east(), ModBlocks.ELECTRIC_FURNACE);
		helper.getBlockEntity(BATTERY.east(), ElectricFurnaceBlockEntity.class).setItem(0, new ItemStack(Items.RAW_IRON, 64));
		helper.runAfterDelay(150, () -> {
			helper.assertTrue(full.energy() < full.capacity() && half.energy() < 0.5 * half.capacity(), "both have to give something");
			helper.assertBlockProperty(BATTERY, AccumulatorBlock.CHARGE, AccumulatorBlock.LIGHTS);
			helper.assertBlockProperty(BATTERY.north(), AccumulatorBlock.CHARGE, AccumulatorBlock.LIGHTS / 2);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void boardsNeedElectricity(GameTestHelper helper) {
		for (Block block : new Block[] {ModBlocks.DISPLAY_BOARD, ModBlocks.STOCK_TERMINAL, ModBlocks.PACKER}) {
			helper.assertFalse(block.defaultBlockState().getValue(Electronics.RUNNING), "it cannot run before it has found an accumulator");
		}

		helper.setBlock(BATTERY.east(), ModBlocks.DISPLAY_BOARD);
		Batteries.full(helper, BATTERY);
		helper.succeedWhen(() -> helper.assertBlockProperty(BATTERY.east(), Electronics.RUNNING, true));
	}
}

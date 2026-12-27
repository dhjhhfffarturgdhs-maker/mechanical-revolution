package dev.mechanicalrevolution.test;

import java.util.List;
import java.util.stream.IntStream;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.block.warehouse.PackerBlock;
import dev.mechanicalrevolution.blockentity.logistics.ItemFilter;
import dev.mechanicalrevolution.blockentity.warehouse.PackerBlockEntity;
import dev.mechanicalrevolution.blockentity.warehouse.StockTerminalBlockEntity;
import dev.mechanicalrevolution.item.ParcelItem;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;
import dev.mechanicalrevolution.warehouse.Order;
import dev.mechanicalrevolution.warehouse.Parcel;

/**
 * Orders goods and lets packers deliver them. All tests share one world, so each of them has a warehouse number of its own.
 */
public class WarehouseGameTest {
	private static final BlockPos STORE = new BlockPos(1, 2, 3);
	private static final BlockPos SENDER = STORE.east();
	private static final BlockPos RECEIVER = SENDER.east();
	private static final BlockPos TARGET = RECEIVER.east();
	private static final BlockPos TERMINAL = new BlockPos(3, 2, 6);

	private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockEntity(pos, ChestBlockEntity.class);
	}

	private static int count(GameTestHelper helper, BlockPos pos, Item item) {
		Container content = chest(helper, pos);
		return IntStream.range(0, content.getContainerSize()).mapToObj(content::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	private static PackerBlockEntity packer(GameTestHelper helper, BlockPos pos, Direction front, boolean unpacks, int number) {
		helper.setBlock(pos, ModBlocks.PACKER.defaultBlockState().setValue(PackerBlock.FACING, front).setValue(PackerBlock.UNPACKING, unpacks));
		PackerBlockEntity packer = helper.getBlockEntity(pos, PackerBlockEntity.class);
		packer.setValue(number);
		Batteries.full(helper, pos.above());
		return packer;
	}

	/** A chest whose packer hands its parcels to a second one that fills another chest. */
	private static StockTerminalBlockEntity warehouse(GameTestHelper helper, int number) {
		helper.setBlock(STORE, Blocks.CHEST);
		helper.setBlock(TARGET, Blocks.CHEST);
		packer(helper, SENDER, Direction.EAST, false, number);
		packer(helper, RECEIVER, Direction.WEST, true, number);
		helper.setBlock(TERMINAL, ModBlocks.STOCK_TERMINAL);
		StockTerminalBlockEntity terminal = helper.getBlockEntity(TERMINAL, StockTerminalBlockEntity.class);
		terminal.setValue(number);
		Batteries.full(helper, TERMINAL.above());
		return terminal;
	}

	private static Order order(String address, Item item, int amount) {
		return new Order(address, List.of(new Order.Line(ItemVariant.of(item), amount)));
	}

	@GameTest(maxTicks = 400)
	public void orderedGoodsArrive(GameTestHelper helper) {
		StockTerminalBlockEntity terminal = warehouse(helper, 901);
		chest(helper, STORE).setItem(3, new ItemStack(Items.IRON_INGOT, 64));
		chest(helper, STORE).setItem(9, new ItemStack(Items.IRON_INGOT, 64));
		chest(helper, STORE).setItem(20, new ItemStack(Items.COAL, 30));
		helper.runAfterDelay(Batteries.NOTICED, () -> {
			helper.assertTrue(terminal.stock(helper.getLevel()).amount(ItemVariant.of(Items.IRON_INGOT)) == 128, "the stock is wrong");
			helper.assertTrue(terminal.order(helper.getLevel(), order("", Items.IRON_INGOT, 100)), "the order was refused");
			helper.assertTrue(terminal.stock(helper.getLevel()).amount(ItemVariant.of(Items.IRON_INGOT)) == 28, "ordered goods are not reserved");
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(count(helper, TARGET, Items.IRON_INGOT) == 100, "the goods have not arrived");
			helper.assertTrue(count(helper, STORE, Items.IRON_INGOT) == 28 && count(helper, STORE, Items.COAL) == 30, "wrong things were taken");
			helper.assertTrue(terminal.openOrders() == 0, "the order is still open");
		});
	}

	@GameTest(maxTicks = 100)
	public void nobodyOrdersMoreThanThereIs(GameTestHelper helper) {
		StockTerminalBlockEntity terminal = warehouse(helper, 902);
		// A second packer at the same chest must not double the stock.
		packer(helper, STORE.south(), Direction.SOUTH, false, 902);
		chest(helper, STORE).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
		chest(helper, STORE).setItem(1, ParcelItem.pack("", List.of(new ItemStack(Items.COAL))));
		helper.runAfterDelay(Batteries.NOTICED, () -> {
			helper.assertTrue(terminal.stock(helper.getLevel()).amount(ItemVariant.of(Items.IRON_INGOT)) == 10, "the chest counts twice");
			helper.assertTrue(terminal.stock(helper.getLevel()).amounts().size() == 1, "a parcel cannot be ordered");
			helper.assertFalse(terminal.order(helper.getLevel(), order("", Items.GOLD_INGOT, 5)), "there is no gold");
			helper.assertTrue(terminal.order(helper.getLevel(), order("", Items.IRON_INGOT, 5000)), "ten pieces are better than nothing");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void parcelsForOthersStayOutside(GameTestHelper helper) {
		warehouse(helper, 903);
		PackerBlockEntity receiver = helper.getBlockEntity(RECEIVER, PackerBlockEntity.class);
		receiver.setGivenName("Завод*");
		ItemStack foreign = ParcelItem.pack("Порт", List.of(new ItemStack(Items.IRON_INGOT)));
		ItemStack own = ParcelItem.pack("Завод 2", List.of(new ItemStack(Items.COAL, 7)));

		try (Transaction transaction = Transaction.openOuter()) {
			helper.assertTrue(receiver.box().insert(ItemVariant.of(Items.IRON_INGOT), 1, transaction) == 0, "only parcels may enter");
			helper.assertTrue(receiver.box().insert(ItemVariant.of(foreign), 1, transaction) == 0, "the address was ignored");
			helper.assertTrue(receiver.box().insert(ItemVariant.of(own), 1, transaction) == 1, "the own parcel was refused");
			transaction.commit();
		}

		helper.succeedWhen(() -> helper.assertTrue(count(helper, TARGET, Items.COAL) == 7, "the parcel was not unpacked"));
	}

	@GameTest(maxTicks = 500)
	public void aSignalRepeatsTheLastOrder(GameTestHelper helper) {
		StockTerminalBlockEntity terminal = warehouse(helper, 904);
		chest(helper, STORE).setItem(0, new ItemStack(Items.IRON_INGOT, 64));
		helper.runAfterDelay(Batteries.NOTICED, () -> terminal.order(helper.getLevel(), order("", Items.IRON_INGOT, 8)));
		helper.runAfterDelay(200, () -> {
			helper.assertTrue(count(helper, TARGET, Items.IRON_INGOT) == 8, "the first delivery is missing");
			helper.setBlock(TERMINAL.east(), Blocks.REDSTONE_BLOCK);
		});
		helper.runAfterDelay(400, () -> {
			helper.assertTrue(count(helper, TARGET, Items.IRON_INGOT) == 16, "the signal did not order once more, or more than once");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void aSignalPacksEverything(GameTestHelper helper) {
		helper.setBlock(STORE, Blocks.CHEST);
		helper.setBlock(RECEIVER, Blocks.CHEST);
		packer(helper, SENDER, Direction.EAST, false, 905).setGivenName("Порт");

		for (int slot = 0; slot < 12; slot++) {
			chest(helper, STORE).setItem(slot, new ItemStack(Items.IRON_INGOT, slot + 1));
		}

		helper.setBlock(SENDER.north(), Blocks.REDSTONE_BLOCK);
		helper.succeedWhen(() -> {
			helper.assertTrue(count(helper, RECEIVER, ModItems.PARCEL) == 2, "twelve stacks need two parcels");
			Parcel first = ParcelItem.read(chest(helper, RECEIVER).getItem(0));
			helper.assertTrue(first != null && first.address().equals("Порт") && first.content().size() == Parcel.SLOTS, "the first parcel is wrong");
			helper.assertTrue(chest(helper, STORE).isEmpty(), "something was left");
		});
	}

	@GameTest(maxTicks = 100)
	public void withoutElectricityNothingHappens(GameTestHelper helper) {
		StockTerminalBlockEntity terminal = warehouse(helper, 906);
		chest(helper, STORE).setItem(0, new ItemStack(Items.IRON_INGOT, 10));

		for (BlockPos device : List.of(SENDER, RECEIVER, TERMINAL)) {
			helper.setBlock(device.above(), Blocks.AIR);
		}

		helper.setBlock(SENDER.north(), Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(Batteries.NOTICED + 30, () -> {
			helper.assertFalse(terminal.isRunning(), "the terminal has no accumulator");
			helper.assertTrue(terminal.stock(helper.getLevel()).amounts().isEmpty(), "a packer without electricity does not belong to the warehouse");
			helper.assertTrue(count(helper, STORE, Items.IRON_INGOT) == 10, "a packer without electricity must not pack");
			helper.succeed();
		});
	}

	@GameTest
	public void filtersCompareAddresses(GameTestHelper helper) {
		ItemFilter filter = new ItemFilter(() -> {
		});
		ItemStack one = ParcelItem.pack("Порт", List.of(new ItemStack(Items.IRON_INGOT, 3)));
		filter.setItem(0, ParcelItem.picture(one));
		helper.assertTrue(filter.test(ParcelItem.pack("Порт", List.of(new ItemStack(Items.COAL)))), "the content should not matter");
		helper.assertFalse(filter.test(ParcelItem.pack("Завод", List.of(new ItemStack(Items.IRON_INGOT, 3)))), "the address should matter");
		helper.assertTrue(ParcelItem.mayLeaveAt("Порт", ItemVariant.of(one)), "the parcel is at its goal");
		helper.assertFalse(ParcelItem.mayLeaveAt("Завод", ItemVariant.of(one)), "the parcel has to travel on");
		helper.assertTrue(ParcelItem.mayLeaveAt("Завод", ItemVariant.of(Items.COAL)), "ordinary goods leave everywhere");
		helper.succeed();
	}
}

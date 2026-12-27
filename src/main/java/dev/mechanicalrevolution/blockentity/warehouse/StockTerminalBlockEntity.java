package dev.mechanicalrevolution.blockentity.warehouse;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.warehouse.StockTerminalBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Named;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.blockentity.electric.ElectronicBlockEntity;
import dev.mechanicalrevolution.item.ParcelItem;
import dev.mechanicalrevolution.network.WarehousePayloads;
import dev.mechanicalrevolution.power.Appliance;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.warehouse.Order;
import dev.mechanicalrevolution.warehouse.Stock;
import dev.mechanicalrevolution.warehouse.Warehouse;

/** Shows what lies in a warehouse and keeps the orders until the packers have sent everything. */
public class StockTerminalBlockEntity extends ElectronicBlockEntity
		implements Usable, Adjustable, Named, SimpleEntityBlock.FillLevel {
	public static final int MOST_ORDERS = 8;
	/** After this many ticks without a parcel nobody believes in an order any more. */
	private static final int PATIENCE = 1200;

	private int number = 1;
	private String address = "";
	private final List<Order> orders = new ArrayList<>();
	/** What the last player wanted, for a signal to repeat it. */
	private @Nullable Order last;
	private boolean powered;
	/** Ticks since something has happened to an open order. */
	private int waited;

	public StockTerminalBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STOCK_TERMINAL, pos, state, Appliance.TERMINAL);
	}

	@Override
	public void serverTick(ServerLevel server) {
		super.serverTick(server);

		if (!isRunning()) {
			return;
		}

		Warehouse.report(server, this);
		boolean signal = server.hasNeighborSignal(worldPosition);

		if (signal != powered) {
			powered = signal;
			setChanged();

			if (signal && last != null && orders.stream().noneMatch(last::isSameAs)) {
				order(server, last);
			}
		}

		waited = orders.isEmpty() ? 0 : waited + 1;

		if (waited > PATIENCE) {
			forget();
		}

		if (getBlockState().getValue(StockTerminalBlock.LIT) == orders.isEmpty()) {
			server.setBlock(worldPosition, getBlockState().setValue(StockTerminalBlock.LIT, !orders.isEmpty()), Block.UPDATE_ALL);
			server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	/** Everything that can still be ordered. */
	public Stock stock(ServerLevel server) {
		Stock result = new Stock();

		for (PackerBlockEntity packer : Warehouse.packers(server, number, worldPosition)) {
			Storage<ItemVariant> goods = packer.goods(server);

			if (goods != null) {
				result.add(goods);
			}
		}

		orders.forEach(result::reserve);
		return result;
	}

	/**
	 * Takes an order. Nobody can order more than there is.
	 *
	 * @return whether at least a part of it is available
	 */
	public boolean order(ServerLevel server, Order wanted) {
		last = wanted.copy();
		address = wanted.address();
		Order possible = orders.size() < MOST_ORDERS ? wanted.limitedTo(stock(server)) : new Order(address, List.of());

		if (!possible.isDone()) {
			orders.add(possible);
			waited = 0;
		}

		sync();
		return !possible.isDone();
	}

	/** Cancels everything that has not been packed yet. */
	public void forget() {
		orders.clear();
		sync();
	}

	public int openOrders() {
		return orders.size();
	}

	/** Called by packers: takes goods for an open order out of a storage and packs them. */
	public ItemStack fill(Storage<ItemVariant> goods) {
		for (Iterator<Order> iterator = orders.iterator(); iterator.hasNext();) {
			Order order = iterator.next();
			List<ItemStack> content = order.takeFrom(goods);

			if (!content.isEmpty()) {
				if (order.isDone()) {
					iterator.remove();
				}

				waited = 0;
				setChanged();
				return ParcelItem.pack(order.address(), content);
			}
		}

		return ItemStack.EMPTY;
	}

	/** The server sends the list, which opens the window. */
	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (!isRunning()) {
			if (level != null && !level.isClientSide()) {
				complain(player);
			}
		} else if (player instanceof ServerPlayer visitor && level instanceof ServerLevel server) {
			WarehousePayloads.show(visitor, server, this, true);
		}

		return InteractionResult.SUCCESS;
	}

	/** Comparators tell how many orders are open. */
	@Override
	public double fillLevel() {
		return (double) orders.size() / MOST_ORDERS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);
		lines.accept("warehouse_number", Integer.toString(number));
		lines.accept("open_orders", Integer.toString(orders.size()));
	}

	@Override
	public String givenName() {
		return address;
	}

	@Override
	public void setGivenName(String name) {
		address = Timetable.cleanName(name);
		sync();
	}

	@Override
	public boolean mayBeNameless() {
		return true;
	}

	@Override
	public String nameLabel() {
		return "address";
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return Warehouse.HIGHEST_NUMBER;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return number;
	}

	@Override
	public void setValue(int value) {
		number = value;
		sync();
	}

	@Override
	public String valueName() {
		return "warehouse";
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Number", number);
		output.putString("Address", address);
		output.putBoolean("Powered", powered);
		output.store("Orders", Order.CODEC.listOf(), orders);

		if (last != null) {
			output.store("Last", Order.CODEC, last);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		number = input.getIntOr("Number", 1);
		address = input.getStringOr("Address", "");
		powered = input.getBooleanOr("Powered", false);
		orders.clear();
		input.read("Orders", Order.CODEC.listOf()).ifPresent(orders::addAll);
		last = input.read("Last", Order.CODEC).orElse(null);
	}
}

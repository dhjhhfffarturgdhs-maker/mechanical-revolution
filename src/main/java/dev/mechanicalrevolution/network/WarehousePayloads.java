package dev.mechanicalrevolution.network;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.warehouse.StockTerminalBlockEntity;
import dev.mechanicalrevolution.item.ParcelItem;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.Deed;
import dev.mechanicalrevolution.warehouse.Order;
import dev.mechanicalrevolution.warehouse.Warehouse;

/** Messages between a stock terminal and the players in front of it. */
public final class WarehousePayloads {
	/** Most different items a terminal shows. */
	private static final int MOST_ENTRIES = 1000;
	private static final int LONGEST_ADDRESS = 4 * Timetable.LONGEST_NAME;

	private WarehousePayloads() {
	}

	/** An item and how many of it there are. */
	public record Entry(ItemVariant item, long amount) {
	}

	/**
	 * What a terminal shows.
	 *
	 * @param open     whether the player has just clicked on it, so that the window has to open
	 * @param packers  how many packers belong to the warehouse
	 * @param orders   how many orders are not finished
	 * @param complete whether the list contains everything
	 */
	public record Shelf(BlockPos pos, boolean open, int packers, int orders, boolean complete, List<Entry> entries) implements CustomPacketPayload {
		public static final Type<Shelf> TYPE = new Type<>(MechanicalRevolution.id("warehouse_shelf"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Shelf> CODEC = StreamCodec.of((buffer, shelf) -> {
			buffer.writeBlockPos(shelf.pos);
			buffer.writeBoolean(shelf.open);
			buffer.writeVarInt(shelf.packers);
			buffer.writeVarInt(shelf.orders);
			buffer.writeBoolean(shelf.complete);
			buffer.writeVarInt(shelf.entries.size());

			for (Entry entry : shelf.entries) {
				ItemVariant.PACKET_CODEC.encode(buffer, entry.item);
				buffer.writeVarLong(entry.amount);
			}
		}, buffer -> {
			BlockPos pos = buffer.readBlockPos();
			boolean open = buffer.readBoolean();
			int packers = buffer.readVarInt();
			int orders = buffer.readVarInt();
			boolean complete = buffer.readBoolean();
			List<Entry> entries = new ArrayList<>();

			for (int left = Math.min(buffer.readVarInt(), MOST_ENTRIES); left > 0; left--) {
				entries.add(new Entry(ItemVariant.PACKET_CODEC.decode(buffer), buffer.readVarLong()));
			}

			return new Shelf(pos, open, packers, orders, complete, entries);
		});

		@Override
		public Type<Shelf> type() {
			return TYPE;
		}
	}

	/** Sends the present stock to a player. */
	public static void show(ServerPlayer player, ServerLevel level, StockTerminalBlockEntity terminal, boolean open) {
		Map<ItemVariant, Long> stock = terminal.stock(level).amounts();
		// Should there really be too much for one window, the items of which there are most are the most useful ones.
		List<Entry> entries = stock.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue()))
				.sorted(Comparator.comparingLong(Entry::amount).reversed()).limit(MOST_ENTRIES).toList();
		int packers = Warehouse.packers(level, terminal.value(), terminal.getBlockPos()).size();
		ServerPlayNetworking.send(player, new Shelf(terminal.getBlockPos(), open, packers, terminal.openOrders(), entries.size() == stock.size(), entries));
	}

	/** The terminal a player wants to use, or null if he is too far away. */
	private static @Nullable StockTerminalBlockEntity terminal(ServerPlayer player, BlockPos pos) {
		return !player.isSpectator() && player.isWithinBlockInteractionRange(pos, 4.0) && player.level().isLoaded(pos)
				&& player.level().getBlockEntity(pos) instanceof StockTerminalBlockEntity terminal ? terminal : null;
	}

	/** A player keeps looking at a terminal and wants to see what is new. With {@code cancel} he also gives up all open orders. */
	public record Look(BlockPos pos, boolean cancel) implements CustomPacketPayload {
		public static final Type<Look> TYPE = new Type<>(MechanicalRevolution.id("warehouse_look"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.of((buffer, look) -> {
			buffer.writeBlockPos(look.pos);
			buffer.writeBoolean(look.cancel);
		}, buffer -> new Look(buffer.readBlockPos(), buffer.readBoolean()));

		@Override
		public Type<Look> type() {
			return TYPE;
		}

		void handle(ServerPlayer player) {
			StockTerminalBlockEntity terminal = terminal(player, pos);

			if (terminal != null && terminal.getLevel() instanceof ServerLevel level) {
				if (cancel) {
					terminal.forget();
				}

				show(player, level, terminal, false);
			}
		}
	}

	/** A player orders something. */
	public record Purchase(BlockPos pos, String address, List<Entry> wanted) implements CustomPacketPayload {
		public static final Type<Purchase> TYPE = new Type<>(MechanicalRevolution.id("warehouse_purchase"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Purchase> CODEC = StreamCodec.of((buffer, purchase) -> {
			buffer.writeBlockPos(purchase.pos);
			buffer.writeUtf(purchase.address, LONGEST_ADDRESS);
			buffer.writeVarInt(purchase.wanted.size());

			for (Entry entry : purchase.wanted) {
				ItemVariant.PACKET_CODEC.encode(buffer, entry.item);
				buffer.writeVarLong(entry.amount);
			}
		}, buffer -> {
			BlockPos pos = buffer.readBlockPos();
			String address = buffer.readUtf(LONGEST_ADDRESS);
			List<Entry> wanted = new ArrayList<>();

			for (int left = Math.min(buffer.readVarInt(), Order.MOST_LINES); left > 0; left--) {
				wanted.add(new Entry(ItemVariant.PACKET_CODEC.decode(buffer), buffer.readVarLong()));
			}

			return new Purchase(pos, address, wanted);
		});

		@Override
		public Type<Purchase> type() {
			return TYPE;
		}

		/** Never trusts the client: every item may appear only once, and the amount has to make sense. */
		private List<Order.Line> lines() {
			Set<ItemVariant> seen = new HashSet<>();
			return wanted.stream().filter(entry -> !entry.item.isBlank() && entry.amount > 0 && ParcelItem.mayPack(entry.item) && seen.add(entry.item))
					.map(entry -> new Order.Line(entry.item, (int) Math.min(entry.amount, Order.MOST_ITEMS))).toList();
		}

		void handle(ServerPlayer player) {
			StockTerminalBlockEntity terminal = terminal(player, pos);
			List<Order.Line> lines = lines();

			if (terminal != null && terminal.getLevel() instanceof ServerLevel level && !lines.isEmpty()) {
				if (terminal.order(level, new Order(Timetable.cleanName(address), lines))) {
					Deed.ORDER.award(player);
				}

				show(player, level, terminal, false);
			}
		}
	}
}

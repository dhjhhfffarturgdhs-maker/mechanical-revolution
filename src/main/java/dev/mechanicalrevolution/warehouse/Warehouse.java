package dev.mechanicalrevolution.warehouse;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import dev.mechanicalrevolution.blockentity.warehouse.PackerBlockEntity;
import dev.mechanicalrevolution.blockentity.warehouse.StockTerminalBlockEntity;
import dev.mechanicalrevolution.redstone.RadioChannels;

/**
 * Brings the packers and terminals of one world together. They belong to the same warehouse when they have the same number and
 * are not too far apart. Both report in every tick, so nothing has to be cleaned up when one of them is broken or unloaded.
 */
public final class Warehouse {
	public static final int HIGHEST_NUMBER = 999;
	private static final double RANGE = 256;
	private static final Map<ServerLevel, Warehouse> ALL = new WeakHashMap<>();

	private final RadioChannels<BlockPos> packers = new RadioChannels<>(BlockPos::distSqr, RANGE);
	private final RadioChannels<BlockPos> terminals = new RadioChannels<>(BlockPos::distSqr, RANGE);

	private Warehouse() {
	}

	private static Warehouse of(ServerLevel level) {
		return ALL.computeIfAbsent(level, key -> new Warehouse());
	}

	public static void report(ServerLevel level, PackerBlockEntity packer) {
		of(level).packers.send(packer.value(), packer.getBlockPos(), 1, level.getGameTime());
	}

	public static void report(ServerLevel level, StockTerminalBlockEntity terminal) {
		of(level).terminals.send(terminal.value(), terminal.getBlockPos(), 1, level.getGameTime());
	}

	/** All packers that can send something to a place, the nearest one first. */
	public static List<PackerBlockEntity> packers(ServerLevel level, int number, BlockPos at) {
		return present(level, of(level).packers.senders(number, at, level.getGameTime()), PackerBlockEntity.class);
	}

	/** All terminals whose orders a packer has to look at, the nearest one first. */
	public static List<StockTerminalBlockEntity> terminals(ServerLevel level, int number, BlockPos at) {
		return present(level, of(level).terminals.senders(number, at, level.getGameTime()), StockTerminalBlockEntity.class);
	}

	/** Leaves out blocks that have disappeared a moment ago. Never loads a part of the world. */
	private static <T extends BlockEntity> List<T> present(ServerLevel level, List<BlockPos> places, Class<T> type) {
		return places.stream().filter(level::isLoaded).map(level::getBlockEntity).filter(type::isInstance).map(type::cast).toList();
	}
}

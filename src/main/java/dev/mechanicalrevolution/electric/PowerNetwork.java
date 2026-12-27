package dev.mechanicalrevolution.electric;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;

import dev.mechanicalrevolution.block.electric.InsulatorBlock;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.power.EnergyPool;
import dev.mechanicalrevolution.power.EnergyStore;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModTags;

/**
 * All cables, insulators, solar panels, monitors and accumulators that touch each other or are joined by wires. A network is searched
 * once, shared by everything that is connected to it, and forgotten after a second, so nobody has to tell it about changes.
 */
public final class PowerNetwork {
	/** Ticks after which a network is searched again. */
	static final int LIFETIME = 20;
	private static final int MOST_NODES = 4096;
	/** So many remembered places are a reason to look which of them are out of date. */
	private static final int MANY_NODES = 20_000;
	private static final Map<ServerLevel, Map<BlockPos, PowerNetwork>> ALL = new HashMap<>();

	private final long born;
	private final Set<BlockPos> nodes = new HashSet<>();
	private final List<BlockPos> devices = new ArrayList<>();
	private EnergyPool pool = new EnergyPool(List.of());
	private double received;
	private double spent;
	private double income;
	private double consumption;

	private PowerNetwork(long born) {
		this.born = born;
	}

	public static void initialize() {
		ServerWorldEvents.UNLOAD.register((server, level) -> ALL.remove(level));
	}

	/** All accumulators of the network together. */
	public EnergyPool pool() {
		return pool;
	}

	/** Places of all devices that are connected, in no particular order. */
	public List<BlockPos> devices() {
		return devices;
	}

	/** Power in watts that has recently flowed into the accumulators. */
	public double income() {
		return income;
	}

	/** Power in watts that devices have recently used. */
	public double consumption() {
		return consumption;
	}

	double charge(double joules) {
		double added = pool.charge(joules);
		received += added;
		return added;
	}

	double drain(double joules) {
		double taken = pool.drain(joules);
		spent += taken;
		return taken;
	}

	boolean isAlive(long now) {
		return now >= born && now - born < LIFETIME;
	}

	/** Whether a block has a socket on one of its sides. */
	public static boolean hasSocket(BlockState state, Direction side) {
		return state.is(ModTags.ELECTRIC) && (!state.is(ModBlocks.INSULATOR) || state.getValue(InsulatorBlock.FACING) == side.getOpposite());
	}

	/** Whether a cable reaches out to its neighbour at a side. */
	public static boolean joins(BlockGetter level, BlockPos neighbour, Direction side) {
		return hasSocket(level.getBlockState(neighbour), side.getOpposite());
	}

	/** Whether electricity can pass through a block from one neighbour to the next one. */
	private static boolean conducts(BlockState state) {
		return state.is(ModBlocks.POWER_CABLE) || state.is(ModBlocks.ACCUMULATOR) || state.is(ModBlocks.SOLAR_PANEL) || state.is(ModBlocks.INSULATOR)
				|| state.is(ModBlocks.MONITOR);
	}

	/** Everything electric that touches a block, or hangs on the other end of its wires. */
	private static List<BlockPos> contacts(ServerLevel level, BlockPos pos) {
		List<BlockPos> result = new ArrayList<>();
		BlockState state = level.getBlockState(pos);

		for (Direction side : Direction.values()) {
			BlockPos next = pos.relative(side);

			if (hasSocket(state, side) && level.isLoaded(next) && joins(level, next, side)) {
				result.add(next);
			}
		}

		if (state.is(ModBlocks.INSULATOR) && level.getBlockEntity(pos) instanceof InsulatorBlockEntity insulator) {
			insulator.wires().stream().filter(level::isLoaded).forEach(result::add);
		}

		return result;
	}

	private static PowerNetwork search(ServerLevel level, BlockPos start) {
		PowerNetwork found = new PowerNetwork(level.getGameTime());
		List<EnergyStore> stores = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>(Set.of(start));
		Deque<BlockPos> open = new ArrayDeque<>(List.of(start));
		found.nodes.add(start);

		while (!open.isEmpty()) {
			BlockPos pos = open.removeFirst();

			if (level.getBlockState(pos).is(ModBlocks.ACCUMULATOR) && level.getBlockEntity(pos) instanceof EnergyStore store) {
				stores.add(store);
			}

			for (BlockPos next : contacts(level, pos)) {
				if (!seen.add(next)) {
					continue;
				}

				if (!conducts(level.getBlockState(next))) {
					found.devices.add(next);
				} else if (found.nodes.size() < MOST_NODES) {
					found.nodes.add(next);
					open.addLast(next);
				}
			}
		}

		found.pool = new EnergyPool(stores);
		return found;
	}

	/** Takes over what the network before it has measured. */
	private void learnFrom(PowerNetwork before) {
		double seconds = Math.max(1, born - before.born) * RotationUnits.TICK_SECONDS;
		income = before.received / seconds;
		consumption = before.spent / seconds;
	}

	/** The network to which a conducting block belongs. */
	private static PowerNetwork at(ServerLevel level, BlockPos node) {
		Map<BlockPos, PowerNetwork> known = ALL.computeIfAbsent(level, key -> new HashMap<>());
		long now = level.getGameTime();
		PowerNetwork present = known.get(node);

		if (present != null && present.isAlive(now)) {
			return present;
		}

		if (known.size() > MANY_NODES) {
			known.values().removeIf(network -> !network.isAlive(now));
		}

		PowerNetwork found = search(level, node);

		if (present != null) {
			found.learnFrom(present);
		}

		found.nodes.forEach(pos -> known.put(pos, found));
		return found;
	}

	/** All networks that touch a block. Usually there is one or none. */
	public static List<PowerNetwork> around(ServerLevel level, BlockPos device) {
		if (conducts(level.getBlockState(device))) {
			return List.of(at(level, device));
		}

		List<PowerNetwork> result = new ArrayList<>(1);

		for (BlockPos next : contacts(level, device)) {
			if (conducts(level.getBlockState(next))) {
				PowerNetwork network = at(level, next);

				if (!result.contains(network)) {
					result.add(network);
				}
			}
		}

		return result;
	}
}

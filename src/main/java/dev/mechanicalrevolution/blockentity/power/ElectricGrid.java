package dev.mechanicalrevolution.blockentity.power;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import dev.mechanicalrevolution.registry.ModBlocks;

/** The accumulators a motor or generator can reach directly or through power cables. Searched again once per second. */
final class ElectricGrid {
	private static final int MAX_CABLES = 256;
	private static final int INTERVAL = 20;

	private List<EnergyStore> stores = List.of();
	private int cooldown;

	void update(ServerLevel level, BlockPos start) {
		if (--cooldown > 0) {
			return;
		}

		cooldown = INTERVAL;
		List<EnergyStore> found = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> open = new ArrayDeque<>();
		seen.add(start);
		open.add(start);
		int cables = 0;

		while (!open.isEmpty() && cables < MAX_CABLES) {
			BlockPos pos = open.removeFirst();

			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);

				if (!seen.add(next) || !level.isLoaded(next)) {
					continue;
				}

				if (level.getBlockEntity(next) instanceof EnergyStore store) {
					found.add(store);
				} else if (level.getBlockState(next).is(ModBlocks.POWER_CABLE)) {
					open.addLast(next);
					cables++;
				}
			}
		}

		stores = found;
	}

	double available() {
		return stores.stream().mapToDouble(EnergyStore::energy).sum();
	}

	double free() {
		return stores.stream().mapToDouble(store -> store.capacity() - store.energy()).sum();
	}

	void drain(double joules) {
		double left = joules;

		for (EnergyStore store : stores) {
			left -= store.drain(left);
		}
	}

	void charge(double joules) {
		double left = joules;

		for (EnergyStore store : stores) {
			left -= store.charge(left);
		}
	}
}

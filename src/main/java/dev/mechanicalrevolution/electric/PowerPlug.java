package dev.mechanicalrevolution.electric;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.mechanics.RotationUnits;

/** Connects one device with the accumulators of its network. */
public final class PowerPlug {
	private List<PowerNetwork> networks = List.of();
	private long due;

	/** Looks for the network when the present one is out of date. Has to be called before anything else. */
	public void update(ServerLevel level, BlockPos device) {
		long now = level.getGameTime();

		if (now >= due || due - now > PowerNetwork.LIFETIME || !networks.stream().allMatch(network -> network.isAlive(now))) {
			due = now + PowerNetwork.LIFETIME;
			networks = PowerNetwork.around(level, device);
		}
	}

	public List<PowerNetwork> networks() {
		return networks;
	}

	/** Whether there is an accumulator at all, full or empty. */
	public boolean isConnected() {
		return networks.stream().anyMatch(network -> network.pool().capacity() > 0);
	}

	/** Energy in joules that could be taken. */
	public double available() {
		return networks.stream().mapToDouble(network -> network.pool().energy()).sum();
	}

	/** How full the accumulators are, from 0 to 1. */
	public double level() {
		double capacity = networks.stream().mapToDouble(network -> network.pool().capacity()).sum();
		return capacity > 0 ? available() / capacity : 0;
	}

	/** Energy in joules that would still fit. */
	public double free() {
		return networks.stream().mapToDouble(network -> network.pool().free()).sum();
	}

	public void charge(double joules) {
		double left = joules;

		for (PowerNetwork network : networks) {
			left -= network.charge(left);
		}
	}

	public void drain(double joules) {
		double left = joules;

		for (PowerNetwork network : networks) {
			left -= network.drain(left);
		}
	}

	/** Takes what a device needs for some ticks. If there is not enough, nothing is taken. */
	public boolean use(double watts, int ticks) {
		double joules = watts * ticks * RotationUnits.TICK_SECONDS;

		if (available() < joules) {
			return false;
		}

		drain(joules);
		return true;
	}

	/** Supplies something electronic for some ticks. It works without power when the rules of the server say so. */
	public boolean supply(ServerLevel level, BlockPos device, double watts, int ticks) {
		if (!ServerConfig.get().electronicsNeedPower()) {
			return true;
		}

		update(level, device);
		return use(watts, ticks);
	}
}

package dev.mechanicalrevolution.rail;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Makes sure that only one train at a time may throw a switch. A train has to claim it again and again while it needs it. */
public final class SwitchYard {
	/** Ticks after which a claim is forgotten, for example because the train is no longer loaded. */
	private static final int MEMORY = 10;
	private static final Map<ServerLevel, SwitchYard> YARDS = new WeakHashMap<>();

	private record Claim(UUID train, long time) {
	}

	private final Map<BlockPos, Claim> claims = new HashMap<>();
	private long lastCleaning;

	private SwitchYard() {
	}

	public static SwitchYard of(ServerLevel level) {
		return YARDS.computeIfAbsent(level, key -> new SwitchYard());
	}

	/** Returns whether the switch belongs to the train now. */
	public boolean claim(BlockPos pos, UUID train, long time) {
		if (time - lastCleaning > 200 || time < lastCleaning) {
			lastCleaning = time;
			claims.values().removeIf(claim -> isOld(claim, time));
		}

		Claim known = claims.get(pos);

		if (known != null && !known.train.equals(train) && !isOld(known, time)) {
			return false;
		}

		claims.put(pos.immutable(), new Claim(train, time));
		return true;
	}

	private static boolean isOld(Claim claim, long time) {
		return time - claim.time > MEMORY || time < claim.time;
	}
}

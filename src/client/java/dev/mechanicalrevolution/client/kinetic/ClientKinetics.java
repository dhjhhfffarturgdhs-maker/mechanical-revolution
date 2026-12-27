package dev.mechanicalrevolution.client.kinetic;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Util;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.mechanics.NetworkStatus;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.network.KineticPayloads;

/**
 * What the player's computer knows about rotation. The server sends speeds, the angles are added up here, so shafts turn
 * smoothly at every frame rate and all parts of a network stay in step.
 */
public final class ClientKinetics {
	/**
	 * Network of the pictures in the encyclopedia. It turns all the time, follows the clock of the computer instead of the
	 * game, and therefore keeps moving while the game is paused.
	 */
	public static final int DEMONSTRATION = -1;

	private static final double DEMONSTRATION_OMEGA = RotationUnits.rpmToRadPerSecond(24);
	private static final Int2ObjectOpenHashMap<Network> NETWORKS = new Int2ObjectOpenHashMap<>();

	private static final class Network {
		private double omega;
		private double target;
		private float stress;
		private NetworkStatus status = NetworkStatus.IDLE;
		private double angle;
		private double previousAngle;

		private void set(KineticPayloads.Speed speed) {
			target = speed.omega();
			stress = speed.stress();
			status = speed.status();
		}

		private void tick() {
			// Eases into the new speed, because news arrive only every second tick.
			omega += (target - omega) * 0.5;

			if (Math.abs(target - omega) < 1.0e-3) {
				omega = target;
			}

			previousAngle = angle;
			angle += omega * RotationUnits.TICK_SECONDS;
		}
	}

	private ClientKinetics() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(KineticPayloads.Speeds.TYPE, (payload, context) -> speeds(payload));
		ClientPlayNetworking.registerGlobalReceiver(KineticPayloads.Structure.TYPE,
				(payload, context) -> structure(payload, context.client().level));
		ClientPlayNetworking.registerGlobalReceiver(KineticPayloads.Gone.TYPE,
				(payload, context) -> payload.networks().forEach(id -> NETWORKS.remove((int) id)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NETWORKS.clear());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!client.isPaused()) {
				NETWORKS.values().forEach(Network::tick);
			}
		});
	}

	private static void speeds(KineticPayloads.Speeds payload) {
		if (payload.complete()) {
			NETWORKS.clear();
		}

		for (KineticPayloads.Speed speed : payload.speeds()) {
			NETWORKS.computeIfAbsent(speed.network(), id -> new Network()).set(speed);
		}
	}

	private static void structure(KineticPayloads.Structure payload, @Nullable ClientLevel level) {
		Network network = NETWORKS.computeIfAbsent(payload.speed().network(), id -> new Network());
		network.set(payload.speed());
		boolean aligned = false;

		if (level == null) {
			return;
		}

		for (KineticPayloads.Member member : payload.members()) {
			if (!(level.getBlockEntity(member.pos()) instanceof KineticBlockEntity block)) {
				continue;
			}

			Network before = NETWORKS.get(block.network());

			if (!aligned && before != null && before != network && member.factor() != 0.0F) {
				// Keeps the picture steady when a new part joins a line that is already turning.
				double ratio = block.factor() / member.factor();
				network.angle = before.angle * ratio;
				network.previousAngle = before.previousAngle * ratio;
				network.omega = before.omega * ratio;
				aligned = true;
			}

			block.setNetwork(payload.speed().network(), member.factor());
		}
	}

	private static @Nullable Network network(KineticBlockEntity block) {
		return NETWORKS.get(block.network());
	}

	/** Angle of a block in radians at this moment of the frame. */
	public static double angle(KineticBlockEntity block, float partialTick) {
		if (block.network() == DEMONSTRATION) {
			return demonstrationSeconds() * DEMONSTRATION_OMEGA * block.factor();
		}

		Network network = network(block);
		return network == null ? 0.0
				: (network.previousAngle + (network.angle - network.previousAngle) * partialTick) * block.factor();
	}

	/** Clock of the pictures in the encyclopedia. */
	public static double demonstrationSeconds() {
		return Util.getMillis() / 1000.0;
	}

	/** Signed speed in rad/s. */
	public static double omega(KineticBlockEntity block) {
		if (block.network() == DEMONSTRATION) {
			return DEMONSTRATION_OMEGA * block.factor();
		}

		Network network = network(block);
		return network == null ? 0.0 : network.omega * block.factor();
	}

	public static double rpm(KineticBlockEntity block) {
		return RotationUnits.radPerSecondToRpm(omega(block));
	}

	/** Load compared with what the sources can deliver, where 1 is the limit. */
	public static float stress(KineticBlockEntity block) {
		Network network = network(block);
		return network == null ? 0.0F : network.stress;
	}

	public static NetworkStatus status(KineticBlockEntity block) {
		Network network = network(block);
		return network == null ? NetworkStatus.IDLE : network.status;
	}

	/** Seconds since the game started, for movements that do not depend on a shaft. */
	public static double seconds(float partialTick) {
		ClientLevel level = Minecraft.getInstance().level;
		return level == null ? 0.0 : (level.getGameTime() % 24_000 + partialTick) * RotationUnits.TICK_SECONDS;
	}
}

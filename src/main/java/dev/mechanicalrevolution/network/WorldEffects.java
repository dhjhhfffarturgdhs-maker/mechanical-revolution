package dev.mechanicalrevolution.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import dev.mechanicalrevolution.config.ServerConfig;

/** Lets all players nearby hear and see what a machine does. The server settings say what "nearby" means. */
public final class WorldEffects {
	private WorldEffects() {
	}

	private static void send(ServerLevel level, Vec3 at, CustomPacketPayload payload) {
		double range = ServerConfig.get().get(ServerConfig.Option.EFFECT_RANGE);

		if (range > 0) {
			for (ServerPlayer player : PlayerLookup.around(level, at, range)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	/** A sound from the middle of a block. */
	public static void sound(ServerLevel level, BlockPos pos, SoundEvent sound, double volume, double pitch) {
		Vec3 at = Vec3.atCenterOf(pos);
		send(level, at, new EffectPayloads.Noise(at, sound, (float) volume, (float) pitch));
	}

	/** Particles around a point in the middle of a block, the given height above its lower edge. */
	public static void burst(ServerLevel level, BlockPos pos, double height, ParticleOptions particle, int count, double sideways, double upwards,
			double speed) {
		Vec3 at = new Vec3(pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5);
		send(level, at, new EffectPayloads.Burst(particle, at, count, new Vec3(sideways, upwards, sideways), (float) speed));
	}
}

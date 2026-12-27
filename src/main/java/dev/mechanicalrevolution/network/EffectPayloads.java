package dev.mechanicalrevolution.network;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.MechanicalRevolution;

/** Sounds and particles of machines on their way to the players. Every player decides how much of them to hear and see. */
public final class EffectPayloads {
	private EffectPayloads() {
	}

	private static void write(RegistryFriendlyByteBuf buffer, Vec3 vector) {
		buffer.writeDouble(vector.x);
		buffer.writeDouble(vector.y);
		buffer.writeDouble(vector.z);
	}

	private static Vec3 read(RegistryFriendlyByteBuf buffer) {
		return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
	}

	/** One sound of a machine. */
	public record Noise(Vec3 at, SoundEvent sound, float volume, float pitch) implements CustomPacketPayload {
		public static final Type<Noise> TYPE = new Type<>(MechanicalRevolution.id("noise"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Noise> CODEC = StreamCodec.of((buffer, noise) -> {
			write(buffer, noise.at);
			ByteBufCodecs.registry(Registries.SOUND_EVENT).encode(buffer, noise.sound);
			buffer.writeFloat(noise.volume);
			buffer.writeFloat(noise.pitch);
		}, buffer -> new Noise(read(buffer), ByteBufCodecs.registry(Registries.SOUND_EVENT).decode(buffer), buffer.readFloat(), buffer.readFloat()));

		@Override
		public Type<Noise> type() {
			return TYPE;
		}
	}

	/**
	 * A cloud of particles.
	 *
	 * @param spread how far they are scattered around the middle
	 * @param speed  how fast they fly apart
	 */
	public record Burst(ParticleOptions particle, Vec3 at, int count, Vec3 spread, float speed) implements CustomPacketPayload {
		public static final Type<Burst> TYPE = new Type<>(MechanicalRevolution.id("burst"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Burst> CODEC = StreamCodec.of((buffer, burst) -> {
			ParticleTypes.STREAM_CODEC.encode(buffer, burst.particle);
			write(buffer, burst.at);
			buffer.writeVarInt(burst.count);
			write(buffer, burst.spread);
			buffer.writeFloat(burst.speed);
		}, buffer -> new Burst(ParticleTypes.STREAM_CODEC.decode(buffer), read(buffer), buffer.readVarInt(), read(buffer), buffer.readFloat()));

		@Override
		public Type<Burst> type() {
			return TYPE;
		}
	}
}

package dev.mechanicalrevolution.network;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.mechanics.NetworkStatus;

/** Messages about rotation networks from the server to the players. */
public final class KineticPayloads {
	private static final NetworkStatus[] STATUSES = NetworkStatus.values();

	private KineticPayloads() {
	}

	/** Speed of a network's reference part in rad/s and its load, where 1 is fully loaded. */
	public record Speed(int network, float omega, float stress, NetworkStatus status) {
		private void write(RegistryFriendlyByteBuf buffer) {
			buffer.writeVarInt(network);
			buffer.writeFloat(omega);
			buffer.writeFloat(stress);
			buffer.writeByte(status.ordinal());
		}

		private static Speed read(RegistryFriendlyByteBuf buffer) {
			return new Speed(buffer.readVarInt(), buffer.readFloat(), buffer.readFloat(),
					STATUSES[Math.floorMod(buffer.readByte(), STATUSES.length)]);
		}
	}

	/** A block and its speed compared with the reference part. */
	public record Member(BlockPos pos, float factor) {
	}

	/** New speeds. {@code complete} means that all other networks can be forgotten. */
	public record Speeds(boolean complete, List<Speed> speeds) implements CustomPacketPayload {
		public static final Type<Speeds> TYPE = new Type<>(MechanicalRevolution.id("network_speeds"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Speeds> CODEC = StreamCodec.of((buffer, payload) -> {
			buffer.writeBoolean(payload.complete);
			buffer.writeVarInt(payload.speeds.size());
			payload.speeds.forEach(speed -> speed.write(buffer));
		}, buffer -> {
			boolean complete = buffer.readBoolean();
			int count = buffer.readVarInt();
			List<Speed> speeds = new ArrayList<>();

			for (int i = 0; i < count; i++) {
				speeds.add(Speed.read(buffer));
			}

			return new Speeds(complete, speeds);
		});

		@Override
		public Type<Speeds> type() {
			return TYPE;
		}
	}

	/** Which blocks form a network. */
	public record Structure(Speed speed, List<Member> members) implements CustomPacketPayload {
		public static final Type<Structure> TYPE = new Type<>(MechanicalRevolution.id("network_structure"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Structure> CODEC = StreamCodec.of((buffer, payload) -> {
			payload.speed.write(buffer);
			buffer.writeVarInt(payload.members.size());

			for (Member member : payload.members) {
				buffer.writeBlockPos(member.pos());
				buffer.writeFloat(member.factor());
			}
		}, buffer -> {
			Speed speed = Speed.read(buffer);
			int count = buffer.readVarInt();
			List<Member> members = new ArrayList<>();

			for (int i = 0; i < count; i++) {
				members.add(new Member(buffer.readBlockPos(), buffer.readFloat()));
			}

			return new Structure(speed, members);
		});

		@Override
		public Type<Structure> type() {
			return TYPE;
		}
	}

	/** Networks that no longer exist. */
	public record Gone(List<Integer> networks) implements CustomPacketPayload {
		public static final Type<Gone> TYPE = new Type<>(MechanicalRevolution.id("network_gone"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Gone> CODEC = StreamCodec.of((buffer, payload) -> {
			buffer.writeVarInt(payload.networks.size());
			payload.networks.forEach(buffer::writeVarInt);
		}, buffer -> {
			int count = buffer.readVarInt();
			List<Integer> networks = new ArrayList<>();

			for (int i = 0; i < count; i++) {
				networks.add(buffer.readVarInt());
			}

			return new Gone(networks);
		});

		@Override
		public Type<Gone> type() {
			return TYPE;
		}
	}
}

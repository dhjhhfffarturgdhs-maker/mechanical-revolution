package dev.mechanicalrevolution.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.Named;

/** A player has given a block another name. */
public record NamePayload(BlockPos pos, String name) implements CustomPacketPayload {
	private static final int LONGEST = 256;
	public static final Type<NamePayload> TYPE = new Type<>(MechanicalRevolution.id("name"));
	public static final StreamCodec<RegistryFriendlyByteBuf, NamePayload> CODEC = StreamCodec.of((buffer, payload) -> {
		buffer.writeBlockPos(payload.pos);
		buffer.writeUtf(payload.name, LONGEST);
	}, buffer -> new NamePayload(buffer.readBlockPos(), buffer.readUtf(LONGEST)));

	@Override
	public Type<NamePayload> type() {
		return TYPE;
	}

	void handle(ServerPlayer player) {
		if (player.isWithinBlockInteractionRange(pos, 4.0) && player.mayBuild() && player.level().isLoaded(pos)
				&& player.level().getBlockEntity(pos) instanceof Named named) {
			named.setGivenName(name);
		}
	}
}

package dev.mechanicalrevolution.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.Adjustable;

/** A player has moved the slider of an adjustable block. */
public record AdjustPayload(BlockPos pos, int value) implements CustomPacketPayload {
	public static final Type<AdjustPayload> TYPE = new Type<>(MechanicalRevolution.id("adjust"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AdjustPayload> CODEC = StreamCodec.of((buffer, payload) -> {
		buffer.writeBlockPos(payload.pos);
		buffer.writeInt(payload.value);
	}, buffer -> new AdjustPayload(buffer.readBlockPos(), buffer.readInt()));

	@Override
	public Type<AdjustPayload> type() {
		return TYPE;
	}

	/** Never trusts the client: checks distance, permission and limits. */
	void handle(ServerPlayer player) {
		if (!player.isWithinBlockInteractionRange(pos, 4.0) || !player.mayBuild() || !player.level().isLoaded(pos)) {
			return;
		}

		if (player.level().getBlockEntity(pos) instanceof Adjustable adjustable) {
			adjustable.setValue(snap(value, adjustable));
		}
	}

	/** Nearest position the slider can really have. */
	public static int snap(int value, Adjustable adjustable) {
		int inside = Math.clamp(value, adjustable.minValue(), adjustable.maxValue());
		int steps = Math.round((float) (inside - adjustable.minValue()) / adjustable.valueStep());
		return Math.min(adjustable.maxValue(), adjustable.minValue() + steps * adjustable.valueStep());
	}
}

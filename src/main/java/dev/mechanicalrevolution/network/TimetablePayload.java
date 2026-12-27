package dev.mechanicalrevolution.network;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.item.TimetableItem;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.ModItems;

/** A player has changed the order of the stations on the timetable in his hand. */
public record TimetablePayload(boolean offhand, List<String> stops) implements CustomPacketPayload {
	public static final Type<TimetablePayload> TYPE = new Type<>(MechanicalRevolution.id("timetable"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TimetablePayload> CODEC = StreamCodec.of((buffer, payload) -> {
		buffer.writeBoolean(payload.offhand);
		buffer.writeVarInt(payload.stops.size());
		payload.stops.forEach(stop -> buffer.writeUtf(stop, 4 * Timetable.LONGEST_NAME));
	}, buffer -> {
		boolean offhand = buffer.readBoolean();
		int count = Math.clamp(buffer.readVarInt(), 0, Timetable.MOST_STOPS);
		List<String> stops = new ArrayList<>();

		for (int index = 0; index < count; index++) {
			stops.add(buffer.readUtf(4 * Timetable.LONGEST_NAME));
		}

		return new TimetablePayload(offhand, stops);
	});

	@Override
	public Type<TimetablePayload> type() {
		return TYPE;
	}

	void handle(ServerPlayer player) {
		ItemStack held = player.getItemInHand(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);

		if (held.is(ModItems.TIMETABLE)) {
			TimetableItem.setStops(held, stops);
		}
	}
}

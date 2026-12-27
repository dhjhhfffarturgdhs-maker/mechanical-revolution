package dev.mechanicalrevolution.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Registers all messages between server and players. */
public final class ModNetworking {
	private ModNetworking() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(KineticPayloads.Speeds.TYPE, KineticPayloads.Speeds.CODEC);
		PayloadTypeRegistry.playS2C().register(KineticPayloads.Structure.TYPE, KineticPayloads.Structure.CODEC);
		PayloadTypeRegistry.playS2C().register(KineticPayloads.Gone.TYPE, KineticPayloads.Gone.CODEC);
		PayloadTypeRegistry.playC2S().register(AdjustPayload.TYPE, AdjustPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AdjustPayload.TYPE, (payload, context) -> payload.handle(context.player()));
	}
}

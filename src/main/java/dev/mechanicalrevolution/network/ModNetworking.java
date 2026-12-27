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
		PayloadTypeRegistry.playS2C().register(EffectPayloads.Noise.TYPE, EffectPayloads.Noise.CODEC);
		PayloadTypeRegistry.playS2C().register(EffectPayloads.Burst.TYPE, EffectPayloads.Burst.CODEC);
		PayloadTypeRegistry.playC2S().register(AdjustPayload.TYPE, AdjustPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ProgramPayload.TYPE, ProgramPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(NamePayload.TYPE, NamePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(TimetablePayload.TYPE, TimetablePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WarehousePayloads.Shelf.TYPE, WarehousePayloads.Shelf.CODEC);
		PayloadTypeRegistry.playC2S().register(WarehousePayloads.Look.TYPE, WarehousePayloads.Look.CODEC);
		PayloadTypeRegistry.playC2S().register(WarehousePayloads.Purchase.TYPE, WarehousePayloads.Purchase.CODEC);
		PayloadTypeRegistry.playC2S().register(CameraPayloads.Choose.TYPE, CameraPayloads.Choose.CODEC);
		PayloadTypeRegistry.playC2S().register(CameraPayloads.SetUp.TYPE, CameraPayloads.SetUp.CODEC);
		PayloadTypeRegistry.playS2C().register(AircraftPayloads.State.TYPE, AircraftPayloads.State.CODEC);
		PayloadTypeRegistry.playS2C().register(AircraftPayloads.Report.TYPE, AircraftPayloads.Report.CODEC);
		PayloadTypeRegistry.playC2S().register(AircraftPayloads.Keys.TYPE, AircraftPayloads.Keys.CODEC);
		PayloadTypeRegistry.playC2S().register(AircraftPayloads.Command.TYPE, AircraftPayloads.Command.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AdjustPayload.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ProgramPayload.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(NamePayload.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(TimetablePayload.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(WarehousePayloads.Look.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(WarehousePayloads.Purchase.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(CameraPayloads.Choose.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(CameraPayloads.SetUp.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(AircraftPayloads.Keys.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(AircraftPayloads.Command.TYPE, (payload, context) -> payload.handle(context.player()));
	}
}

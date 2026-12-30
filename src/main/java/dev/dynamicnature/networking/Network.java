package dev.dynamicnature.networking;

import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.temperature.ClimateReading;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The network of the mod.
 *
 * <p>Both packets go from the server to the client. There is no packet in the other direction, so a client has no way
 * to change the weather. That is what "server-authoritative" means.</p>
 */
public final class Network {
    /** Increase this number whenever the content of a packet changes. Different numbers do not understand each other. */
    private static final int VERSION = 1;

    private Network() {}

    /** Tells the game which packets exist. This must be the same on both sides. */
    public static void register() {
        PayloadTypeRegistry.playS2C().register(NaturePacket.TYPE, NaturePacket.CODEC);
        PayloadTypeRegistry.playS2C().register(ClimatePacket.TYPE, ClimatePacket.CODEC);
    }

    static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(DynamicNature.id(name + "_v" + VERSION));
    }

    /** Sends the state of a dimension to everybody who is in it. */
    public static void sendNature(ServerLevel level, NatureSnapshot snapshot) {
        NaturePacket packet = new NaturePacket(snapshot);
        for (ServerPlayer player : level.players()) send(player, packet);
    }

    public static void sendNature(ServerPlayer player, NatureSnapshot snapshot) {
        send(player, new NaturePacket(snapshot));
    }

    public static void sendClimate(ServerPlayer player, ClimateReading reading) {
        send(player, new ClimatePacket(reading));
    }

    /** Somebody without the mod, or with another version of the packets, could not read them and gets none. */
    private static void send(ServerPlayer player, CustomPacketPayload packet) {
        if (ServerPlayNetworking.canSend(player, packet.type())) ServerPlayNetworking.send(player, packet);
    }
}

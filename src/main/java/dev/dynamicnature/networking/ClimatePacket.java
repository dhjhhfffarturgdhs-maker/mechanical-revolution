package dev.dynamicnature.networking;

import dev.dynamicnature.temperature.ClimateReading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to one client: how cold or hot this player is. 17 bytes, at most once per second and only after a change. */
public record ClimatePacket(ClimateReading reading) implements CustomPacketPayload {
    public static final Type<ClimatePacket> TYPE = Network.type("climate");
    static final StreamCodec<RegistryFriendlyByteBuf, ClimatePacket> CODEC =
            StreamCodec.ofMember(ClimatePacket::write, ClimatePacket::read);

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(reading.active());
        buffer.writeFloat((float) reading.celsius());
        buffer.writeFloat((float) reading.feelsLike());
        buffer.writeFloat((float) reading.body());
        buffer.writeFloat((float) reading.wetness());
    }

    private static ClimatePacket read(RegistryFriendlyByteBuf buffer) {
        return new ClimatePacket(new ClimateReading(buffer.readBoolean(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat(), buffer.readFloat()));
    }

    @Override
    public Type<ClimatePacket> type() {
        return TYPE;
    }
}

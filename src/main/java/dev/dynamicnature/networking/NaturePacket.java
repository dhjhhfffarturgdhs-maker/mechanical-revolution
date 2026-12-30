package dev.dynamicnature.networking;

import dev.dynamicnature.seasons.SeasonCalendar;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.storms.StormCell;
import dev.dynamicnature.storms.StormTier;
import dev.dynamicnature.weather.AirState;
import dev.dynamicnature.weather.WeatherState;
import dev.dynamicnature.weather.WeatherTuning;
import dev.dynamicnature.weather.WeatherType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the complete state of season, weather, air and storms.
 *
 * <p>It is about 70 bytes long and sent when something changes, plus once every few seconds as a safety net. Between
 * two packets the client lets the state run on by itself.</p>
 */
public record NaturePacket(NatureSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<NaturePacket> TYPE = Network.type("nature");
    /** No server needs more; a larger number can only come from a broken or hostile packet. */
    private static final int MOST_STORMS = 64;

    static final StreamCodec<RegistryFriendlyByteBuf, NaturePacket> CODEC =
            StreamCodec.ofMember(NaturePacket::write, NaturePacket::read);

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarLong(snapshot.seasonTicks());
        SeasonCalendar calendar = snapshot.calendar();
        buffer.writeVarInt(calendar.springDays());
        buffer.writeVarInt(calendar.summerDays());
        buffer.writeVarInt(calendar.autumnDays());
        buffer.writeVarInt(calendar.winterDays());
        buffer.writeFloat((float) calendar.transition());

        WeatherState weather = snapshot.weather();
        buffer.writeByte(weather.type().ordinal());
        buffer.writeFloat((float) weather.intensity());
        buffer.writeByte(weather.previous().ordinal());
        buffer.writeFloat((float) weather.previousIntensity());
        buffer.writeVarLong(weather.elapsed());
        buffer.writeVarLong(weather.duration());
        buffer.writeVarLong(weather.transition());

        AirState air = snapshot.air();
        buffer.writeFloat((float) air.humidity());
        buffer.writeFloat((float) air.pressure());
        buffer.writeFloat((float) air.windSpeed());
        buffer.writeFloat((float) air.windAngle());
        buffer.writeFloat((float) air.soil());

        buffer.writeFloat((float) snapshot.tuning().stormIntensity());
        buffer.writeFloat((float) snapshot.tuning().wind());
        buffer.writeBoolean(snapshot.tuning().windMovesPlayers());
        buffer.writeBoolean(snapshot.tuning().tornadoLiftPlayers());

        List<StormCell> storms = snapshot.storms();
        int count = Math.min(storms.size(), MOST_STORMS);
        buffer.writeVarInt(count);
        for (int i = 0; i < count; i++) writeStorm(buffer, storms.get(i));
    }

    private static NaturePacket read(RegistryFriendlyByteBuf buffer) {
        long seasonTicks = buffer.readVarLong();
        SeasonCalendar calendar = new SeasonCalendar(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readFloat());

        WeatherType type = WeatherType.byOrdinal(buffer.readByte());
        float intensity = buffer.readFloat();
        WeatherType previous = WeatherType.byOrdinal(buffer.readByte());
        float previousIntensity = buffer.readFloat();
        WeatherState weather = new WeatherState(type, intensity, previous, previousIntensity,
                buffer.readVarLong(), buffer.readVarLong(), buffer.readVarLong());

        AirState air = new AirState(buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
        WeatherTuning tuning = new WeatherTuning(buffer.readFloat(), buffer.readFloat(), buffer.readBoolean(), buffer.readBoolean());

        int count = Math.min(buffer.readVarInt(), MOST_STORMS);
        List<StormCell> storms = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++) storms.add(readStorm(buffer));
        return new NaturePacket(new NatureSnapshot(seasonTicks, calendar, weather, air, 0.0, storms, tuning));
    }

    private static void writeStorm(RegistryFriendlyByteBuf buffer, StormCell storm) {
        buffer.writeVarInt(storm.id());
        buffer.writeByte(storm.tier().ordinal());
        // Positions need the full precision: far from the world centre a float would jump by several blocks.
        buffer.writeDouble(storm.x());
        buffer.writeDouble(storm.z());
        buffer.writeFloat((float) storm.velocityX());
        buffer.writeFloat((float) storm.velocityZ());
        buffer.writeFloat((float) storm.radius());
        buffer.writeFloat((float) storm.age());
        buffer.writeFloat((float) storm.lifetime());
    }

    private static StormCell readStorm(RegistryFriendlyByteBuf buffer) {
        return new StormCell(buffer.readVarInt(), StormTier.byOrdinal(buffer.readByte()), buffer.readDouble(),
                buffer.readDouble(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat());
    }

    @Override
    public Type<NaturePacket> type() {
        return TYPE;
    }
}

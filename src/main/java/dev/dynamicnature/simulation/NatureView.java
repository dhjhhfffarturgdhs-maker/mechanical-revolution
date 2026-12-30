package dev.dynamicnature.simulation;

import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.WeatherSample;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Read access to the nature of a dimension that works the same on the server and on the client.
 *
 * <p>On the server the answer comes from {@link ServerNature}. The client registers its own source with
 * {@link #setClientSource}. This class must not name any client class, because a dedicated server does not have them.</p>
 */
public interface NatureView {
    NatureSnapshot snapshot();

    /** The weather at a position, computed from the common weather, the storm cells and the biome. */
    default WeatherSample weatherAt(Level level, BlockPos pos) {
        NatureSnapshot nature = snapshot();
        ClimateZone zone = LocalClimate.zone(level, pos);
        double celsius = LocalClimate.openAir(level, pos, zone, nature.date().blend());
        return nature.sample(zone, celsius, pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    /** The nature of a dimension, or {@code null} if the mod is not active there. */
    static @Nullable NatureView of(Level level) {
        return level instanceof ServerLevel server ? ServerNature.get(server) : ClientSource.source.apply(level);
    }

    static void setClientSource(Function<Level, @Nullable NatureView> source) {
        ClientSource.source = source;
    }

    /** Holds the function that the client registers. */
    final class ClientSource {
        private static volatile Function<Level, @Nullable NatureView> source = level -> null;

        private ClientSource() {}
    }
}

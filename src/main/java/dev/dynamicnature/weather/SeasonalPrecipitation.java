package dev.dynamicnature.weather;

import dev.dynamicnature.simulation.NatureView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** Corrects Minecraft's answer to "is it raining or snowing here?", which knows biomes but no seasons. */
public final class SeasonalPrecipitation {
    private SeasonalPrecipitation() {}

    /** @param vanilla what Minecraft says; {@code NONE} (a roof, a desert, clear sky) always stays */
    public static Biome.Precipitation correct(Level level, BlockPos pos, Biome.Precipitation vanilla) {
        if (vanilla == Biome.Precipitation.NONE) return vanilla;
        NatureView nature = NatureView.of(level);
        if (nature == null) return vanilla;
        return switch (nature.weatherAt(level, pos).kind()) {
            case RAIN -> Biome.Precipitation.RAIN;
            case SNOW -> Biome.Precipitation.SNOW;
            case NONE -> Biome.Precipitation.NONE;
        };
    }
}

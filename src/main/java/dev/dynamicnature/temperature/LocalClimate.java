package dev.dynamicnature.temperature;

import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/** Reads from the world what {@link TemperatureModel} needs: biome, height, light and time. */
public final class LocalClimate {
    /** Biomes never change while a world is open, so each one is translated only once. */
    private static final Map<Biome, ClimateZone> ZONES = new ConcurrentHashMap<>();

    private LocalClimate() {}

    public static ClimateZone zone(Biome biome) {
        ClimateZone known = ZONES.get(biome);
        if (known != null) return known;
        ClimateZone zone = ClimateZone.of(biome.getBaseTemperature(), biome.climateSettings.downfall(), biome.hasPrecipitation());
        ZONES.put(biome, zone);
        return zone;
    }

    public static ClimateZone zone(Level level, BlockPos pos) {
        return zone(level.getBiome(pos).value());
    }

    /** Must be called when a world closes, because the next world has its own biomes. */
    public static void forgetZones() {
        ZONES.clear();
    }

    /** Temperature of the open air at this height, without the weather. */
    public static double openAir(Level level, BlockPos pos, ClimateZone zone, SeasonBlend seasons) {
        return TemperatureModel.air(zone, seasons, level.getDayTime(), pos.getY() - level.getSeaLevel());
    }

    /** How deep a position is inside the ground: 0 at the surface, 1 in a cave. */
    public static double cover(Level level, BlockPos pos) {
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
        double depth = Maths.smooth(6.0, 22.0, surface - pos.getY());
        // A deep but open ravine still has daylight, a cave has none.
        double darkness = 1.0 - level.getBrightness(LightLayer.SKY, pos) / 15.0;
        return depth * darkness;
    }

    /** Whether a roof keeps rain, snow and wind away. */
    public static boolean isSheltered(Level level, BlockPos pos) {
        return !level.canSeeSky(pos);
    }
}

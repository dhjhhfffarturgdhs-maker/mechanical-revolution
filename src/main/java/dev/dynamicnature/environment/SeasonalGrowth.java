package dev.dynamicnature.environment;

import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.registry.ModTags;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Makes crops care about the weather. They stop growing in frost, grow slowly in a drought unless the field is watered,
 * and do not notice any of it in a greenhouse: one glass block above the field is enough.
 */
public final class SeasonalGrowth {
    private SeasonalGrowth() {}

    /**
     * Asked whenever Minecraft gives a plant the chance to grow.
     *
     * @return {@code true} if the plant has to wait for the next chance
     */
    public static boolean hasToWait(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(ModTags.SEASONAL_GROWTH) || !NatureSettings.get().seasons().crops()) return false;
        ServerNature nature = ServerNature.get(level);
        if (nature == null || isRoofed(level, pos)) return false;
        return level.getRandom().nextDouble() > growth(level, pos, nature.snapshot());
    }

    /** From 0 (nothing grows) to 1 (normal). */
    private static double growth(ServerLevel level, BlockPos pos, NatureSnapshot nature) {
        ClimateZone zone = LocalClimate.zone(level, pos);
        double open = LocalClimate.openAir(level, pos, zone, nature.date().blend());
        double celsius = open + nature.sample(zone, open, pos.getX(), pos.getZ()).temperature();
        double warmth = Maths.smooth(1.0, 11.0, celsius) * Maths.smooth(47.0, 38.0, celsius);
        double water = isWatered(level.getBlockState(pos.below())) ? 1.0 : 1.0 - 0.7 * nature.air().drought();
        return warmth * water;
    }

    private static boolean isRoofed(ServerLevel level, BlockPos pos) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1;
    }

    private static boolean isWatered(BlockState farmland) {
        return farmland.hasProperty(BlockStateProperties.MOISTURE) && farmland.getValue(BlockStateProperties.MOISTURE) > 0;
    }
}

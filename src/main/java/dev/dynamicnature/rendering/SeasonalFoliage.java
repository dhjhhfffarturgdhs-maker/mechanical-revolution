package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.seasons.SeasonPalette;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.temperature.TemperatureModel;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorResolverRegistry;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;

/**
 * Paints leaves and grass in the colours of the season.
 *
 * <p>Minecraft asks a "colour resolver" for the colour of every column of the world, then blurs the answers over biome
 * borders and remembers them. This class registers own resolvers. They run on the threads that build the chunks, so
 * they only read one unchangeable object, {@link Paint}.</p>
 */
public final class SeasonalFoliage {
    private static final int BIRCH = 0xFF80A755;
    private static final int SPRUCE = 0xFF619961;
    /** Trees of about this size in blocks get one colour. */
    private static final double TREE_SIZE = 7.0;
    private static final long TREES = 0x7EE5L;

    private static final ColorResolver LEAVES = (biome, x, z) -> leaves(biome, x, z, biome.getFoliageColor(), false);
    private static final ColorResolver BIRCH_LEAVES = (biome, x, z) -> leaves(biome, x, z, BIRCH, true);
    private static final ColorResolver SPRUCE_LEAVES = (biome, x, z) -> evergreen(biome, SPRUCE);
    private static final ColorResolver EVERGREEN_LEAVES = (biome, x, z) -> evergreen(biome, biome.getFoliageColor());
    private static final ColorResolver GRASS = (biome, x, z) -> grass(biome, biome.getGrassColor(x, z));

    private static volatile Paint paint = Paint.NONE;

    private SeasonalFoliage() {}

    /**
     * The state of the seasons that is painted at the moment. The numbers are rounded, because every change means that
     * chunks have to be drawn again.
     */
    record Paint(boolean active, SeasonBlend blend, double drought) {
        private static final double STEPS = 20.0;
        static final Paint NONE = new Paint(false, new SeasonBlend(0, 1, 0, 0), 0);

        static Paint of(NatureSnapshot nature) {
            SeasonBlend blend = nature.date().blend();
            return new Paint(true, new SeasonBlend(round(blend.spring()), round(blend.summer()), round(blend.autumn()), round(blend.winter())),
                    Math.round(nature.air().drought() * 5.0) / 5.0);
        }

        private static double round(double share) {
            return Math.round(share * STEPS) / STEPS;
        }

        SeasonPalette.Mood mood(ClimateZone zone) {
            double celsius = TemperatureModel.dailyMean(zone, blend);
            double snow = zone.precipitation() ? Maths.smooth(1.0, -5.0, celsius) * blend.winter() : 0.0;
            return new SeasonPalette.Mood(blend, zone.seasonality(), drought, snow);
        }
    }

    static Paint paint() {
        return paint;
    }

    static void setPaint(Paint newPaint) {
        paint = newPaint;
    }

    /** What should be painted now. */
    static Paint wanted() {
        ClientNature nature = ClientNature.get();
        return nature.isActive() && ClientSettings.get().foliageColors() ? Paint.of(nature.snapshot()) : Paint.NONE;
    }

    static void register() {
        ColorResolverRegistry.register(LEAVES);
        ColorResolverRegistry.register(BIRCH_LEAVES);
        ColorResolverRegistry.register(SPRUCE_LEAVES);
        ColorResolverRegistry.register(EVERGREEN_LEAVES);
        ColorResolverRegistry.register(GRASS);

        ColorProviderRegistry.BLOCK.register(tint(LEAVES, () -> FoliageColor.FOLIAGE_DEFAULT),
                Blocks.OAK_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.ACACIA_LEAVES, Blocks.VINE);
        ColorProviderRegistry.BLOCK.register(tint(EVERGREEN_LEAVES, () -> FoliageColor.FOLIAGE_DEFAULT), Blocks.JUNGLE_LEAVES, Blocks.MANGROVE_LEAVES);
        ColorProviderRegistry.BLOCK.register(tint(BIRCH_LEAVES, () -> BIRCH), Blocks.BIRCH_LEAVES);
        ColorProviderRegistry.BLOCK.register(tint(SPRUCE_LEAVES, () -> SPRUCE), Blocks.SPRUCE_LEAVES);
        ColorProviderRegistry.BLOCK.register(tint(GRASS, GrassColor::getDefaultColor),
                Blocks.GRASS_BLOCK, Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN, Blocks.POTTED_FERN);
    }

    /**
     * Without a world, for example for a block that an enderman carries, there is no season and the default colour is
     * used. It is asked for every time, because Minecraft loads the colours of grass later than this method runs.
     */
    private static BlockColor tint(ColorResolver resolver, IntSupplier defaultColor) {
        return (state, level, pos, index) -> level == null || pos == null ? defaultColor.getAsInt() : level.getBlockTint(pos, resolver);
    }

    private static int leaves(Biome biome, double x, double z, int color, boolean birch) {
        Paint now = paint;
        if (!now.active) return color;
        ClimateZone zone = LocalClimate.zone(biome);
        double tree = Maths.noise(TREES, x / TREE_SIZE, z / TREE_SIZE);
        // Noise prefers middle values. Stretching it brings out the pure yellow and the pure red.
        return SeasonPalette.leaves(color, now.mood(zone), Maths.clamp01((tree - 0.5) * 1.7 + 0.5), birch);
    }

    private static int evergreen(Biome biome, int color) {
        Paint now = paint;
        return now.active ? SeasonPalette.evergreen(color, now.mood(LocalClimate.zone(biome))) : color;
    }

    private static int grass(Biome biome, int color) {
        Paint now = paint;
        return now.active ? SeasonPalette.grass(color, now.mood(LocalClimate.zone(biome))) : color;
    }
}

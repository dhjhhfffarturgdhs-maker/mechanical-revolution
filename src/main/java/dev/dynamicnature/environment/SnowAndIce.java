package dev.dynamicnature.environment;

import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.Precipitation;
import dev.dynamicnature.weather.WeatherSample;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/**
 * Lets snow pile up and melt, and water freeze and thaw.
 *
 * <p>The work is spread out: every tick only a fixed number of block columns is visited, one per chunk, in an order
 * that reaches every chunk around the players again and again. Chunks that are not loaded are skipped and never loaded
 * for this. The cost therefore stays the same, no matter how large the world or how heavy the snowfall is.</p>
 */
public final class SnowAndIce {
    private static final double SNOW_MELTS_ABOVE = 2.0;
    private static final double ICE_MELTS_ABOVE = 3.0;
    private static final double WATER_FREEZES_BELOW = -2.0;
    /** In such frost water also freezes far from the shore. */
    private static final double OPEN_WATER_FREEZES_BELOW = -13.0;
    /** Torches and lamps keep snow and ice away, as in vanilla. */
    private static final int WARM_LIGHT = 10;
    /** A prime number. Stepping by it through the chunks visits all of them in a scattered order. */
    private static final int STRIDE = 7919;

    private int cursor;

    public void tick(ServerLevel level, NatureSnapshot nature, NatureSettings settings) {
        EnvironmentRules rules = settings.environment();
        List<ServerPlayer> players = level.players();
        int radius = settings.performance().processingRadius();
        int side = radius * 2 + 1;
        SeasonBlend seasons = nature.date().blend();
        RandomSource random = level.getRandom();

        for (int i = 0; i < settings.performance().columnsPerTick(); i++) {
            cursor = (cursor + 1) & 0x3FFFFFFF;
            ServerPlayer player = players.get(cursor % players.size());
            int index = Math.floorMod(cursor / players.size() * STRIDE, side * side);
            int chunkX = (player.getBlockX() >> 4) + index % side - radius;
            int chunkZ = (player.getBlockZ() >> 4) + index / side - radius;
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) continue;

            int x = (chunkX << 4) + random.nextInt(16);
            int z = (chunkZ << 4) + random.nextInt(16);
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
            if (y > level.getMinY()) visit(level, new BlockPos(x, y, z), nature, seasons, rules, random);
        }
    }

    /** @param surface the first free block above the ground or water */
    private static void visit(ServerLevel level, BlockPos surface, NatureSnapshot nature, SeasonBlend seasons,
                              EnvironmentRules rules, RandomSource random) {
        Biome biome = level.getBiome(surface).value();
        ClimateZone zone = LocalClimate.zone(biome);
        double open = LocalClimate.openAir(level, surface, zone, seasons);
        WeatherSample weather = nature.sample(zone, open, surface.getX(), surface.getZ());
        double celsius = open + weather.temperature();

        if (celsius < SNOW_MELTS_ABOVE) {
            if (rules.snowAccumulation()) snow(level, surface, zone, weather, celsius, seasons, rules, random);
            if (rules.waterFreezing() && celsius < WATER_FREEZES_BELOW) freeze(level, surface.below(), celsius, random);
        } else if (!biome.coldEnoughToSnow(surface, level.getSeaLevel())) {
            // Where vanilla has eternal snow, it stays: melting it would only make vanilla put it back.
            if (rules.snowMelting()) meltSnow(level, surface, celsius, weather, random);
            if (rules.iceMelting() && celsius > ICE_MELTS_ABOVE) meltIce(level, surface.below(), celsius, random);
        }
    }

    private static void snow(ServerLevel level, BlockPos pos, ClimateZone zone, WeatherSample weather, double celsius,
                             SeasonBlend seasons, EnvironmentRules rules, RandomSource random) {
        boolean snowing = weather.kind() == Precipitation.SNOW && random.nextDouble() < weather.precipitation();
        // In deep winter regions turn white even if nobody was there while it snowed.
        boolean winterCover = zone.precipitation() && celsius < -3.0 && random.nextDouble() < seasons.winter() * 0.5;
        if (!snowing && !winterCover) return;
        if (level.getBrightness(LightLayer.BLOCK, pos) >= WARM_LIGHT) return;

        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            BlockState layer = Blocks.SNOW.defaultBlockState();
            if (layer.canSurvive(level, pos)) level.setBlock(pos, layer, Block.UPDATE_ALL);
        } else if (snowing && state.is(Blocks.SNOW)) {
            int layers = state.getValue(SnowLayerBlock.LAYERS);
            if (layers >= rules.maxSnowLayers()) return;
            BlockState higher = state.setValue(SnowLayerBlock.LAYERS, layers + 1);
            Block.pushEntitiesUp(state, higher, level, pos);
            level.setBlock(pos, higher, Block.UPDATE_CLIENTS);
        }
    }

    private static void meltSnow(ServerLevel level, BlockPos pos, double celsius, WeatherSample weather, RandomSource random) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.SNOW)) return;
        double chance = Maths.clamp((celsius - SNOW_MELTS_ABOVE) / 12.0 + 0.1 + weather.rain() * 0.4, 0.1, 1.0);
        if (random.nextDouble() > chance) return;

        int layers = state.getValue(SnowLayerBlock.LAYERS);
        if (layers > 1) {
            level.setBlock(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1), Block.UPDATE_CLIENTS);
        } else {
            level.removeBlock(pos, false);
        }
    }

    private static void freeze(ServerLevel level, BlockPos water, double celsius, RandomSource random) {
        BlockState state = level.getBlockState(water);
        if (!(state.getBlock() instanceof LiquidBlock) || !level.getFluidState(water).is(Fluids.WATER)) return;
        if (level.getBrightness(LightLayer.BLOCK, water) >= WARM_LIGHT) return;
        if (random.nextDouble() > Maths.clamp(-celsius / 14.0, 0.15, 1.0)) return;
        // Ice grows from the shore into the open water.
        if (celsius < OPEN_WATER_FREEZES_BELOW || touchesShore(level, water)) level.setBlockAndUpdate(water, Blocks.ICE.defaultBlockState());
    }

    private static boolean touchesShore(ServerLevel level, BlockPos water) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbour = water.relative(direction);
            if (level.hasChunkAt(neighbour) && level.getFluidState(neighbour).isEmpty()) return true;
        }
        return false;
    }

    private static void meltIce(ServerLevel level, BlockPos pos, double celsius, RandomSource random) {
        if (!level.getBlockState(pos).is(Blocks.ICE)) return;
        if (random.nextDouble() < Maths.clamp((celsius - ICE_MELTS_ABOVE) / 10.0 + 0.1, 0.1, 1.0)) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }
    }
}

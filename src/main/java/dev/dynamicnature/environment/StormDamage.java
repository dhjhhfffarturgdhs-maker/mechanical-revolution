package dev.dynamicnature.environment;

import dev.dynamicnature.registry.ModTags;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.weather.WindGusts;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

/** Lets the strongest storms tear single leaves, flowers and tufts of grass away near the players. */
public final class StormDamage {
    private static final double FROM_WIND = 24.0;
    private static final int RADIUS = 28;

    private StormDamage() {}

    /** Called once per step of the simulation, normally once per second. */
    public static void step(ServerLevel level, ServerNature nature, List<ServerPlayer> players, EnvironmentRules rules, RandomGenerator random) {
        if (!rules.stormsBreakPlants()) return;
        double gust = WindGusts.factor(level.getGameTime() / 20.0);
        for (ServerPlayer player : players) {
            double wind = nature.snapshot().windAt(player.getX(), player.getZ()).speed() * gust;
            if (wind < FROM_WIND) continue;
            int attempts = 1 + (int) ((wind - FROM_WIND) / 5.0);
            for (int i = 0; i < attempts; i++) tearOne(level, player, random);
        }
    }

    private static void tearOne(ServerLevel level, ServerPlayer player, RandomGenerator random) {
        int x = player.getBlockX() + random.nextInt(-RADIUS, RADIUS + 1);
        int z = player.getBlockZ() + random.nextInt(-RADIUS, RADIUS + 1);
        if (!level.hasChunkAt(new BlockPos(x, player.getBlockY(), z))) return;
        BlockPos above = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        // Flowers stand on top of the ground, leaves are the ground themselves as seen from the sky.
        if (level.getBlockState(above).is(ModTags.TORN_BY_WIND)) {
            level.destroyBlock(above, false);
        } else if (level.getBlockState(above.below()).is(ModTags.TORN_BY_WIND)) {
            level.destroyBlock(above.below(), false);
        }
    }
}

package dev.dynamicnature.storms;

import dev.dynamicnature.simulation.ServerNature;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Creates additional lightning around players during storms.
 *
 * <p>These bolts are only light and sound. Vanilla's own dangerous lightning continues as usual, with its fires and
 * with lightning rods that really protect. More dangerous bolts would burn down villages in every storm.</p>
 */
public final class LightningDirector {
    private LightningDirector() {}

    public static void step(ServerLevel level, ServerNature nature, List<ServerPlayer> players, double multiplier,
                            double seconds, RandomGenerator random) {
        if (!nature.snapshot().weather().type().hasStormCells() && nature.snapshot().storms().isEmpty()) return;
        for (ServerPlayer player : players) {
            double thunder = nature.weatherAt(level, player.blockPosition()).thunder();
            // Several players at one place must not multiply the lightning, so each gets a share.
            int neighbours = countNear(players, player);
            if (LightningModel.strikes(thunder, multiplier / neighbours, seconds, random)) strikeNear(level, player, random);
        }
    }

    private static int countNear(List<ServerPlayer> players, ServerPlayer center) {
        int count = 0;
        for (ServerPlayer player : players) {
            if (player.distanceToSqr(center) < 100.0 * 100.0) count++;
        }
        return Math.max(1, count);
    }

    private static void strikeNear(ServerLevel level, ServerPlayer player, RandomGenerator random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = LightningModel.distance(random);
        int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
        int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
        if (!level.hasChunkAt(new BlockPos(x, player.getBlockY(), z))) return;

        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt == null) return;
        BlockPos ground = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        bolt.snapTo(Vec3.atBottomCenterOf(ground));
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }
}

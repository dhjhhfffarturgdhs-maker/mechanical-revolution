package dev.dynamicnature.tornado;

import dev.dynamicnature.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Lets one tornado tear out blocks.
 *
 * <p>Instead of looking at every block in its reach, the tornado throws a fixed number of darts per tick at random
 * columns under the funnel and checks only what they hit. The number is a setting, so the cost is always known.</p>
 */
final class TornadoDestruction {
    /** Every so many torn-out blocks one breaks with sound and splinters. For all of them it would be deafening. */
    private static final int LOUD_EVERY = 5;

    private final List<Entity> flying = new ArrayList<>();
    private int broken;

    void tick(ServerLevel level, TornadoEntity tornado, TornadoRules rules) {
        if (rules.destruction() == TornadoRules.Destruction.NONE) return;
        if (tornado.tickCount % 20 == 0) flying.removeIf(Entity::isRemoved);
        // The same rule that keeps creepers from breaking blocks.
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;

        TornadoScale scale = tornado.scale();
        RandomSource random = level.getRandom();
        double radius = scale.coreRadius() * 1.3;
        for (int i = 0; i < rules.blocksPerTick(); i++) {
            double distance = radius * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble() * Math.PI * 2.0;
            int x = (int) Math.floor(tornado.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(tornado.getZ() + Math.sin(angle) * distance);
            // At the edge the wind is weaker and most darts have no effect.
            if (random.nextDouble() < tornado.strength() * (1.15 - distance / radius)) hit(level, tornado, x, z, rules);
        }
    }

    private void hit(ServerLevel level, TornadoEntity tornado, int x, int z, TornadoRules rules) {
        if (!level.hasChunkAt(new BlockPos(x, tornado.getBlockY(), z)) || isNearSpawn(level, x, z, rules.safeSpawnRadius())) return;

        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        // Far above or below the foot of the funnel, for example on a mountain next to it, nothing happens.
        if (y - tornado.getY() > tornado.scale().height() * 0.6 || y - tornado.getY() < -12.0) return;

        BlockPos above = new BlockPos(x, y, z);
        if (!tear(level, tornado, above, rules)) tear(level, tornado, above.below(), rules);
    }

    private boolean tear(ServerLevel level, TornadoEntity tornado, BlockPos pos, TornadoRules rules) {
        BlockState state = level.getBlockState(pos);
        if (!canTear(level, tornado, pos, state, rules)) return false;

        broken++;
        boolean solid = state.isCollisionShapeFullBlock(level, pos);
        if (solid && rules.destruction() == TornadoRules.Destruction.EVERYTHING && flying.size() < rules.flyingBlocks()) {
            FallingBlockEntity debris = FallingBlockEntity.fall(level, pos, state);
            debris.setHurtsEntities(1.0F, 6);
            flying.add(debris);
        } else if (broken % LOUD_EVERY == 0) {
            level.destroyBlock(pos, false);
        } else {
            level.removeBlock(pos, false);
        }
        return true;
    }

    private static boolean canTear(ServerLevel level, TornadoEntity tornado, BlockPos pos, BlockState state, TornadoRules rules) {
        if (state.isAir() || !state.getFluidState().isEmpty() || state.is(ModTags.TORNADO_PROOF)) return false;
        if (state.is(ModTags.TORN_BY_WIND)) return true;
        if (rules.destruction() != TornadoRules.Destruction.EVERYTHING) return false;
        // Chests, furnaces and other blocks with content always stay, so that nobody loses items.
        if (state.hasBlockEntity()) return false;
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0.0F || state.requiresCorrectToolForDrops()) return false;
        return hardness <= tornado.scale().breaksHardness() * tornado.strength();
    }

    private static boolean isNearSpawn(ServerLevel level, int x, int z, int radius) {
        if (radius <= 0 || level.dimension() != Level.OVERWORLD) return false;
        BlockPos spawn = level.getRespawnData().pos();
        double dx = spawn.getX() - x;
        double dz = spawn.getZ() - z;
        return dx * dx + dz * dz < (double) radius * radius;
    }
}

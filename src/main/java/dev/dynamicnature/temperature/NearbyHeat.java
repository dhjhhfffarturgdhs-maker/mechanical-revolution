package dev.dynamicnature.temperature;

import dev.dynamicnature.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Finds fires, lava, furnaces and ice around a player. */
public final class NearbyHeat {
    private static final int RADIUS = 5;
    private static final int BELOW = 2;
    private static final int ABOVE = 3;
    private static final double SOURCE_DEGREES = 13.0;
    private static final double ICE_DEGREES = 1.3;
    private static final double MOST_HEAT = 32.0;
    private static final double MOST_COLD = 8.0;

    private NearbyHeat() {}

    /** Degrees that the surroundings add (positive) or take away (negative). Looks at about 700 blocks. */
    public static double at(Level level, BlockPos center) {
        double heat = 0.0;
        double cold = 0.0;
        BlockPos from = center.offset(-RADIUS, -BELOW, -RADIUS);
        BlockPos to = center.offset(RADIUS, ABOVE, RADIUS);
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            double distance = pos.distSqr(center);
            if (state.is(ModTags.HEAT_SOURCES)) {
                if (isLit(state)) heat += SOURCE_DEGREES / (1.0 + distance / 5.0);
            } else if (state.is(ModTags.COLD_SOURCES)) {
                cold += ICE_DEGREES / (1.0 + distance / 3.0);
            }
        }
        return Math.min(heat, MOST_HEAT) - Math.min(cold, MOST_COLD);
    }

    /** Campfires and furnaces only warm while they burn. Lava and fire have no such switch and always count. */
    private static boolean isLit(BlockState state) {
        return !state.hasProperty(BlockStateProperties.LIT) || state.getValue(BlockStateProperties.LIT);
    }
}

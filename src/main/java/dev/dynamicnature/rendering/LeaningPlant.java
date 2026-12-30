package dev.dynamicnature.rendering;

import dev.dynamicnature.environment.PlantBend;
import dev.dynamicnature.util.Maths;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

/**
 * Wraps the model of a plant and lets it lean with the wind.
 *
 * <p>The original model stays untouched. Whenever a piece of the landscape is drawn, Fabric asks this wrapper for the
 * shape of the plant at one position, and the wrapper moves the upper corners sideways. {@link SceneryRefresh} has the
 * landscape drawn again after the wind has changed.</p>
 */
final class LeaningPlant extends WrapperBlockStateModel {
    private static final long PLANTS = 0x9A55L;

    private static volatile PlantBend bend = PlantBend.UPRIGHT;

    /** Height of the lower edge of this block above the root: 1 for the upper half of tall plants. */
    private final double base;

    /** Shift of the top of a plant of one block height. */
    private record Lean(double east, double south) {}

    private LeaningPlant(BlockStateModel upright, double base) {
        super(upright);
        this.base = base;
    }

    static PlantBend bend() {
        return bend;
    }

    static void setBend(PlantBend newBend) {
        bend = newBend;
    }

    /** Wraps the models of all plants every time Minecraft loads them. */
    static void register() {
        ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register(ModelModifier.WRAP_PHASE,
                (model, context) -> canLean(context.state()) ? new LeaningPlant(model, isUpperHalf(context.state()) ? 1.0 : 0.0) : model));
    }

    /** Grass, flowers, saplings, crops and bushes, but nothing that grows in water. */
    private static boolean canLean(BlockState state) {
        return state.getBlock() instanceof VegetationBlock && state.getFluidState().isEmpty();
    }

    private static boolean isUpperHalf(BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    /** Decides how much the plant at this position leans. Plants below a roof stand still. */
    private static @Nullable Lean leanAt(BlockAndTintGetter level, BlockPos pos) {
        PlantBend now = bend;
        if (now.isUpright()) return null;
        double open = Maths.smooth(8.0, 15.0, level.getBrightness(LightLayer.SKY, pos));
        if (open <= 0.0) return null;
        // Both halves of a tall plant get the same number, because the height is not part of it.
        double share = open * (0.75 + 0.5 * Maths.hash01(PLANTS, pos.getX(), pos.getZ()));
        return new Lean(now.east() * share, now.south() * share);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                          Predicate<@Nullable Direction> cullTest) {
        Lean lean = leanAt(level, pos);
        if (lean == null) {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
            return;
        }
        emitter.pushTransform(quad -> {
            for (int corner = 0; corner < 4; corner++) {
                double share = PlantBend.shareAt(base + quad.y(corner));
                double east = lean.east * share;
                double south = lean.south * share;
                // The stem keeps its length, so a leaning plant is a little lower.
                double lower = 0.35 * (east * east + south * south);
                quad.pos(corner, (float) (quad.x(corner) + east), (float) (quad.y(corner) - lower), (float) (quad.z(corner) + south));
            }
            return true;
        });
        super.emitQuads(emitter, level, pos, state, random, cullTest);
        emitter.popTransform();
    }

    /** Tells other mods that they must not reuse the shape of a leaning plant for another position. */
    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return bend.isUpright() ? super.createGeometryKey(level, pos, state, random) : null;
    }
}

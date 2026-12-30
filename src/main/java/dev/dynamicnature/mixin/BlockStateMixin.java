package dev.dynamicnature.mixin;

import dev.dynamicnature.environment.SeasonalGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets plants wait for better weather.
 *
 * <p>Minecraft gives some blocks a chance to grow from time to time. In frost and drought, this chance is taken away.</p>
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void dynamicnature$waitForSpring(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo info) {
        if (SeasonalGrowth.hasToWait(level, pos, (BlockState) (Object) this)) info.cancel();
    }
}

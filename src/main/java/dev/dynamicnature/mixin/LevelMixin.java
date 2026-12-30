package dev.dynamicnature.mixin;

import dev.dynamicnature.weather.SeasonalPrecipitation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the season decide between rain and snow.
 *
 * <p>A mixin adds a few lines to a class of Minecraft while the game starts. It is used here because Fabric has no event
 * for this question. Crops, fire, cauldrons and many monsters ask it, and all of them get the seasonal answer.</p>
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "precipitationAt", at = @At("RETURN"), cancellable = true)
    private void dynamicnature$askTheSeason(BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> result) {
        Biome.Precipitation vanilla = result.getReturnValue();
        Biome.Precipitation corrected = SeasonalPrecipitation.correct((Level) (Object) this, pos, vanilla);
        if (corrected != vanilla) result.setReturnValue(corrected);
    }
}

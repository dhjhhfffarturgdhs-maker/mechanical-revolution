package dev.dynamicnature.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.dynamicnature.rendering.AtmosphereLayers;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.WeatherAttributes;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps rain from darkening the world twice.
 *
 * <p>Minecraft makes sky, fog and light darker in rain and thunder. This mod does the same, only in finer steps. Both
 * together would turn a stormy afternoon into night, so Minecraft's part rests wherever this mod paints the sky.</p>
 */
@Mixin(EnvironmentAttributeSystem.class)
public abstract class EnvironmentAttributeSystemMixin {
    @WrapOperation(method = "addDefaultLayers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/attribute/WeatherAttributes;addBuiltinLayers(Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;Lnet/minecraft/world/attribute/WeatherAttributes$WeatherAccess;)V"))
    private static void dynamicnature$darkenOnlyOnce(EnvironmentAttributeSystem.Builder builder, WeatherAttributes.WeatherAccess weather,
                                                     Operation<Void> original, @Local(argsOnly = true) Level level) {
        original.call(builder, level.isClientSide() ? AtmosphereLayers.resting(weather) : weather);
    }
}

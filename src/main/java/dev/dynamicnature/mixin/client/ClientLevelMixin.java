package dev.dynamicnature.mixin.client;

import dev.dynamicnature.rendering.AtmosphereLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the weather of this mod to sky, fog, clouds and light.
 *
 * <p>Since 1.21.11 Minecraft computes these from a stack of layers: dimension, biome, time of day, weather. This mixin
 * waits until the stack is complete and puts one more layer on top.</p>
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
    private void dynamicnature$addWeatherLayers(EnvironmentAttributeSystem.Builder builder,
                                                CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> result) {
        AtmosphereLayers.addTo(builder);
    }
}

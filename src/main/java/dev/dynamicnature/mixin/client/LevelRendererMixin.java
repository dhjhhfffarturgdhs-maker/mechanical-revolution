package dev.dynamicnature.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import dev.dynamicnature.shaders.scene.SceneShaders;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the shaders of this mod to the picture.
 *
 * <p>Minecraft first writes a plan of everything it will draw in a frame. This mixin adds one more step to it, just before
 * the weather: rain and snow fall in front of the finished picture, not behind its clouds. With "Improved Transparency",
 * Minecraft puts its picture together at the very end, and then the step comes last.</p>
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    @Final
    private LevelTargetBundle targets;
    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Unique
    private boolean dynamicnature$added;

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;addWeatherPass(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private void dynamicnature$beforeWeather(CallbackInfo info, @Local FrameGraphBuilder frame, @Local(argsOnly = true) DeltaTracker delta) {
        if (targets.weather != null) return;
        SceneShaders.addTo(frame, targets, levelRenderState, delta);
        dynamicnature$added = true;
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;execute(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder$Inspector;)V"))
    private void dynamicnature$atTheEnd(CallbackInfo info, @Local FrameGraphBuilder frame, @Local(argsOnly = true) DeltaTracker delta) {
        if (!dynamicnature$added) SceneShaders.addTo(frame, targets, levelRenderState, delta);
        dynamicnature$added = false;
    }
}

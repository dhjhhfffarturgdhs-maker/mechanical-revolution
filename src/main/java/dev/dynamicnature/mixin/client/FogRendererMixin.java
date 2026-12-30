package dev.dynamicnature.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import dev.dynamicnature.rendering.FogController;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Changes the fog after Minecraft has computed it. The last number it writes down is the end of the render distance. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/fog/FogData;renderDistanceEnd:F"))
    private void dynamicnature$weatherFog(CallbackInfoReturnable<Vector4f> result, @Local(argsOnly = true) Camera camera, @Local FogData data) {
        FogController.change(data, camera.getFluidInCamera(), camera.getPartialTickTime());
    }
}

package dev.dynamicnature.mixin.client;

import dev.dynamicnature.rendering.ClientWind;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shakes the view close to a tornado. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void dynamicnature$shake(Level level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo info) {
        ClientWind.Shake shake = ClientWind.shake(partialTick);
        if (shake == null) return;
        setRotation(yRot + shake.yaw(), xRot + shake.pitch());
        rotation.rotateZ((float) Math.toRadians(shake.roll()));
    }
}

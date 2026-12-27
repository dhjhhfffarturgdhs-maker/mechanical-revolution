package dev.mechanicalrevolution.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import net.minecraft.client.Camera;

import dev.mechanicalrevolution.client.flight.FlightCamera;

/** Lets the view bank with an aircraft. If another mod has changed this place, the view simply stays level. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@ModifyArg(method = "setRotation(FF)V", at = @At(value = "INVOKE", target = "Lorg/joml/Quaternionf;rotationYXZ(FFF)Lorg/joml/Quaternionf;"),
			index = 2, require = 0)
	private float mechanicalRevolution$bank(float angle) {
		return angle + FlightCamera.tilt();
	}
}

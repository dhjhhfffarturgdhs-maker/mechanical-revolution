package dev.mechanicalrevolution.blockentity.aviation;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.registry.ModBlockEntities;

/**
 * Position of something that moves on an aircraft, for the picture only. In the world it never moves; on a flying aircraft
 * the entity turns propellers, flaps and wheels.
 */
public class AircraftPartBlockEntity extends BlockEntity {
	private float angle;
	private float previousAngle;
	private float steering;
	private float previousSteering;

	public AircraftPartBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.AIRCRAFT_PART, pos, state);
	}

	/** Turns a propeller or a wheel further. */
	public void turn(float radians) {
		previousAngle = angle;
		angle += radians;

		if (Math.abs(angle) > 1000) {
			float whole = (float) (Math.floor(angle / (2 * Math.PI)) * 2 * Math.PI);
			angle -= whole;
			previousAngle -= whole;
		}
	}

	/** Moves a flap to a position. */
	public void setAngle(float radians) {
		previousAngle = angle;
		angle = radians;
	}

	public float angle(float partialTick) {
		return Mth.lerp(partialTick, previousAngle, angle);
	}

	/** Turns a wheel to the side. */
	public void steer(float radians) {
		previousSteering = steering;
		steering = radians;
	}

	public float steering(float partialTick) {
		return Mth.lerp(partialTick, previousSteering, steering);
	}
}

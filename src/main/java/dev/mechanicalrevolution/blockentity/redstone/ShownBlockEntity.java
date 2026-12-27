package dev.mechanicalrevolution.blockentity.redstone;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Stands behind blocks that only need something drawn on them: the handle of a lever or the text of a display board. */
public class ShownBlockEntity extends BlockEntity {
	private float shown = Float.NaN;

	public ShownBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SHOWN, pos, state);
	}

	/** Lets a handle glide to its position instead of jumping. Called once per frame. */
	public float glide(float target) {
		shown = Float.isNaN(shown) ? target : shown + (target - shown) * 0.2F;
		return shown;
	}
}

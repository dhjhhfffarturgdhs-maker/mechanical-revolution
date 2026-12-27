package dev.mechanicalrevolution.aviation;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.physics.Terrain;

/** Lets the flight simulation feel the blocks of the world. */
public final class LevelTerrain implements Terrain {
	/** How far down the ground is searched. Rotors notice it from about this height. */
	private static final int DEPTH = 12;
	private static final int HIGHEST_STEP = 4;
	private static final int DEEPEST_DIVE = 8;

	private final Level level;
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	public LevelTerrain(Level level) {
		this.level = level;
	}

	private static int floor(double value) {
		return (int) Math.floor(value);
	}

	/** Top of the solid part of a block at a point, or negative infinity if there is nothing solid. */
	private double top(double x, int y, double z) {
		pos.set(floor(x), y, floor(z));
		BlockState state = level.getBlockState(pos);

		if (state.isAir()) {
			return Double.NEGATIVE_INFINITY;
		}

		VoxelShape shape = state.getCollisionShape(level, pos);

		if (shape.isEmpty()) {
			return Double.NEGATIVE_INFINITY;
		}

		double inX = x - pos.getX();
		double inZ = z - pos.getZ();
		double highest = Double.NEGATIVE_INFINITY;

		for (AABB box : shape.toAabbs()) {
			if (inX >= box.minX && inX <= box.maxX && inZ >= box.minZ && inZ <= box.maxZ) {
				highest = Math.max(highest, y + box.maxY);
			}
		}

		return highest;
	}

	@Override
	public double surfaceHeight(double x, double y, double z) {
		if (!level.isLoaded(pos.set(floor(x), floor(y), floor(z)))) {
			return Double.NEGATIVE_INFINITY;
		}

		int start = floor(y);
		double highest = Double.NEGATIVE_INFINITY;

		// A point inside something solid gets the top of that obstacle, at least a few blocks of it.
		for (int block = start; block <= start + HIGHEST_STEP; block++) {
			double top = top(x, block, z);

			if (top <= y) {
				break;
			}

			highest = top;

			if (top < block + 1) {
				break;
			}
		}

		for (int block = start; highest == Double.NEGATIVE_INFINITY && block >= start - DEPTH; block--) {
			highest = top(x, block, z);
		}

		return highest;
	}

	@Override
	public double waterHeight(double x, double y, double z) {
		pos.set(floor(x), floor(y), floor(z));

		if (!level.isLoaded(pos)) {
			return Double.NEGATIVE_INFINITY;
		}

		double surface = Double.NEGATIVE_INFINITY;

		for (int step = 0; step < DEEPEST_DIVE; step++) {
			FluidState fluid = level.getFluidState(pos);

			if (!fluid.is(FluidTags.WATER)) {
				break;
			}

			surface = pos.getY() + fluid.getHeight(level, pos);
			pos.move(0, 1, 0);
		}

		return surface > y ? surface : Double.NEGATIVE_INFINITY;
	}
}

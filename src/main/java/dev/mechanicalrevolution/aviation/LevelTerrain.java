package dev.mechanicalrevolution.aviation;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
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

	/** The solid parts of a block above and below a point. */
	private List<AABB> parts(double x, int y, double z) {
		pos.set(floor(x), y, floor(z));
		BlockState state = level.getBlockState(pos);
		VoxelShape shape = state.isAir() ? Shapes.empty() : state.getCollisionShape(level, pos);

		if (shape.isEmpty()) {
			return List.of();
		}

		double inX = x - pos.getX();
		double inZ = z - pos.getZ();
		List<AABB> boxes = shape.toAabbs();
		return boxes.stream().allMatch(box -> isAbove(box, inX, inZ)) ? boxes : boxes.stream().filter(box -> isAbove(box, inX, inZ)).toList();
	}

	private static boolean isAbove(AABB box, double x, double z) {
		return x >= box.minX && x <= box.maxX && z >= box.minZ && z <= box.maxZ;
	}

	/** Top of the solid part of a block at a point, or negative infinity if there is nothing solid. */
	private double top(double x, int y, double z) {
		double highest = Double.NEGATIVE_INFINITY;

		for (AABB box : parts(x, y, z)) {
			highest = Math.max(highest, y + box.maxY);
		}

		return highest;
	}

	/** Lower side of the solid part of a block that contains a point, or positive infinity if the point is outside. */
	private double bottom(double x, int block, double y, double z) {
		double lowest = Double.POSITIVE_INFINITY;

		for (AABB box : parts(x, block, z)) {
			if (y >= block + box.minY && y <= block + box.maxY) {
				lowest = Math.min(lowest, block + box.minY);
			}
		}

		return lowest;
	}

	@Override
	public double underside(double x, double y, double z) {
		int start = floor(y);

		if (!level.isLoaded(pos.set(floor(x), start, floor(z)))) {
			return Double.POSITIVE_INFINITY;
		}

		double lowest = bottom(x, start, y, z);

		// Fences reach into the block above them.
		for (int block = start - 1; block >= start - HIGHEST_STEP && (lowest == block + 1 || block == start - 1); block--) {
			lowest = Math.min(lowest, bottom(x, block, Math.min(lowest, y), z));
		}

		return lowest <= start - HIGHEST_STEP ? Double.NEGATIVE_INFINITY : lowest;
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

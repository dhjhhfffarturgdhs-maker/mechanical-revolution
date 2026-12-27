package dev.mechanicalrevolution.construction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/**
 * Where a building has to go.
 *
 * @param corner   lowest corner of the space it takes up
 * @param quarters number of quarter turns against the clock, seen from above
 */
public record Site(BlockPos corner, int quarters) {
	public static final Codec<Site> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.fieldOf("corner").forGetter(Site::corner),
			Codec.INT.fieldOf("quarters").forGetter(Site::quarters)).apply(instance, Site::new));

	public Site {
		corner = corner.immutable();
		quarters = Math.floorMod(quarters, 4);
	}

	/**
	 * Puts a building in front of somebody.
	 *
	 * @param plan  the building
	 * @param start where the middle of its nearest side has to stand
	 * @param look  direction in which the player looks. It becomes the direction in which the original was copied
	 */
	public static Site inFrontOf(Plan plan, BlockPos start, Direction look) {
		// Directions are numbered clockwise, turns are counted against the clock.
		int quarters = Math.floorMod(plan.look().get2DDataValue() - look.get2DDataValue(), 4);
		BlockPos size = plan.size(quarters);
		int x = switch (look) {
			case EAST -> 0;
			case WEST -> 1 - size.getX();
			default -> -(size.getX() - 1) / 2;
		};
		int z = switch (look) {
			case SOUTH -> 0;
			case NORTH -> 1 - size.getZ();
			default -> -(size.getZ() - 1) / 2;
		};
		return new Site(start.offset(x, 0, z), quarters);
	}

	/** Space the building takes up. */
	public AABB space(Plan plan) {
		BlockPos size = plan.size(quarters);
		return new AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + size.getX(), corner.getY() + size.getY(), corner.getZ() + size.getZ());
	}
}

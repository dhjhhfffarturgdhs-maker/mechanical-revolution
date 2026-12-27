package dev.mechanicalrevolution.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import dev.mechanicalrevolution.MechanicalRevolution;

/** Block groups that data packs can change. */
public final class ModTags {
	/** Blocks the wrench may turn. Only blocks that cannot break by being turned belong here. */
	public static final TagKey<Block> WRENCH_ROTATABLE = block("wrench_rotatable");
	/** Blocks the wrench picks up when the player sneaks. */
	public static final TagKey<Block> WRENCH_PICKUP = block("wrench_pickup");

	/** Blocks with a socket for power cables. */
	public static final TagKey<Block> ELECTRIC = block("electric");

	/** Blocks that hold on to each other when a structure starts to move. */
	public static final TagKey<Block> FRAMES = block("frames");
	/** Blocks that no mover can take along. */
	public static final TagKey<Block> IMMOVABLE = block("immovable");
	/** Light blocks from which the hull of an aircraft can be built. */
	public static final TagKey<Block> HULL = block("aircraft_hull");

	private ModTags() {
	}

	private static TagKey<Block> block(String name) {
		return TagKey.create(Registries.BLOCK, MechanicalRevolution.id(name));
	}
}

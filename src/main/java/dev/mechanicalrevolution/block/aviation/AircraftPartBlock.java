package dev.mechanicalrevolution.block.aviation;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.aviation.PartKind;

/** A block that does something for an aircraft. On its own it is just a block; everything else follows from where it is. */
public class AircraftPartBlock extends Block {
	private final PartKind kind;

	public AircraftPartBlock(Properties properties, PartKind kind) {
		super(properties);
		this.kind = kind;
	}

	public PartKind kind() {
		return kind;
	}

	/** Where the front of the part points. */
	public Direction front(BlockState state) {
		return Direction.UP;
	}
}

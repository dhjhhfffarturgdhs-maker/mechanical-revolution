package dev.mechanicalrevolution.block.logistics;

import java.util.function.Supplier;

import net.minecraft.world.level.block.entity.BlockEntityType;

import dev.mechanicalrevolution.block.kinetic.MachineBlock;

/** Moves items from what is behind it to what is in front of it. */
public class TransferBlock extends MachineBlock {
	/** Where items come from. */
	public enum Kind {
		/** Out of a container onto a conveyor or into another container. */
		LOADER,
		/** Off a passing conveyor into a container. */
		UNLOADER,
		/** From the ground in front of it into a container behind it. */
		COLLECTOR
	}

	private final Kind kind;

	public TransferBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Kind kind) {
		super(properties, type, Design.of(1.5, 0.6, Axle.CROSS));
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}
}

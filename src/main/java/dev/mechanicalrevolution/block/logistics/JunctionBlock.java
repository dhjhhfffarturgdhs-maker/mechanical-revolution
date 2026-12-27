package dev.mechanicalrevolution.block.logistics;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A covered piece of conveyor that decides where items go. */
public class JunctionBlock extends BeltBlock {
	/** What a junction does. */
	public enum Kind {
		/** Deals items out to the front, left and right in turn. */
		SPLITTER,
		/** Takes items from three sides in turn. */
		MERGER,
		/** Sends wanted items to the front and all others to the sides. */
		SORTER
	}

	private final Kind kind;

	public JunctionBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Kind kind) {
		super(properties, type);
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (kind == Kind.SORTER && level.getBlockEntity(pos) instanceof MenuProvider provider) {
			if (!level.isClientSide()) {
				player.openMenu(provider);
			}

			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}
}

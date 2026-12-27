package dev.mechanicalrevolution.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A block with its own reaction to the wrench instead of simply being turned. */
public interface WrenchTarget {
	/** Called on the server when a player uses the wrench without sneaking. */
	void onWrench(BlockState state, Level level, BlockPos pos, Player player);
}

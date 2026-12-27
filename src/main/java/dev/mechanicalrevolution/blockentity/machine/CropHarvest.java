package dev.mechanicalrevolution.blockentity.machine;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Cuts ripe plants and plants them again. Shared by the standing harvester and those on moving structures. */
public final class CropHarvest {
	private CropHarvest() {
	}

	/** Harvests one place if something ripe grows there and returns whether it did. */
	public static boolean harvest(ServerLevel level, BlockPos pos, Consumer<ItemStack> collector) {
		BlockState state = level.getBlockState(pos);

		if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
			cut(level, pos, state, crop.getStateForAge(0), collector);
		} else if (state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE) {
			cut(level, pos, state, state.setValue(NetherWartBlock.AGE, 0), collector);
		} else if (state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)) {
			cut(level, pos, state, null, collector);
		} else if ((state.is(Blocks.SUGAR_CANE) || state.is(Blocks.CACTUS) || state.is(Blocks.BAMBOO))
				&& level.getBlockState(pos.above()).is(state.getBlock())) {
			// Leaves the lowest piece, from which the plant grows back.
			cut(level, pos.above(), level.getBlockState(pos.above()), null, collector);
		} else {
			return false;
		}

		return true;
	}

	private static void cut(ServerLevel level, BlockPos pos, BlockState state, @Nullable BlockState replanted, Consumer<ItemStack> collector) {
		boolean seedNeeded = replanted != null;

		for (ItemStack drop : Block.getDrops(state, level, pos, null, null, new ItemStack(Items.DIAMOND_HOE))) {
			if (seedNeeded && drop.getItem() instanceof BlockItem seed && seed.getBlock() == state.getBlock()) {
				drop.shrink(1);
				seedNeeded = false;
			}

			if (!drop.isEmpty()) {
				collector.accept(drop);
			}
		}

		level.destroyBlock(pos, false);

		if (replanted != null && !seedNeeded) {
			level.setBlock(pos, replanted, Block.UPDATE_ALL);
		}
	}
}

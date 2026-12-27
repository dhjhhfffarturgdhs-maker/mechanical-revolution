package dev.mechanicalrevolution.blockentity.machine;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Cuts ripe crops on a field in front of it and plants them again. */
public class HarvesterBlockEntity extends MachineBlockEntity {
	private static final int HALF_WIDTH = 2;
	private static final int DEPTH = 7;
	private static final double TICKS_PER_PLANT = 6;

	private int next;
	private int ripe;

	public HarvesterBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.HARVESTER, pos, state, MachineKind.HARVESTER);
	}

	@Override
	protected Direction outputSide(Direction front) {
		return front.getOpposite();
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		if (outputsFull()) {
			return false;
		}

		progress += rate / TICKS_PER_PLANT;

		if (progress >= 1.0) {
			progress = 0;
			// Looks at one place after the other, so a large field costs no more time per tick than a small one.
			ripe = harvest(level, place(next++)) ? (2 * HALF_WIDTH + 1) * DEPTH : Math.max(0, ripe - 1);
			next %= (2 * HALF_WIDTH + 1) * DEPTH;
		}

		return ripe > 0;
	}

	private BlockPos place(int index) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		int row = index / (2 * HALF_WIDTH + 1);
		int column = index % (2 * HALF_WIDTH + 1) - HALF_WIDTH;
		return worldPosition.relative(front, row + 1).relative(front.getClockWise(), column);
	}

	/** Harvests one place if something ripe grows there. */
	private boolean harvest(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		BlockState replanted;

		if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
			replanted = crop.getStateForAge(0);
		} else if (state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE) {
			replanted = state.setValue(NetherWartBlock.AGE, 0);
		} else if (state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)) {
			replanted = null;
		} else if ((state.is(Blocks.SUGAR_CANE) || state.is(Blocks.CACTUS) || state.is(Blocks.BAMBOO))
				&& level.getBlockState(pos.above()).is(state.getBlock())) {
			// Leaves the lowest piece, from which the plant grows back.
			return harvest(level, pos.above(), level.getBlockState(pos.above()), null);
		} else {
			return false;
		}

		return harvest(level, pos, state, replanted);
	}

	private boolean harvest(ServerLevel level, BlockPos pos, BlockState state, BlockState replanted) {
		List<ItemStack> drops = Block.getDrops(state, level, pos, null, null, new ItemStack(Items.DIAMOND_HOE));
		boolean seedNeeded = replanted != null;

		for (ItemStack drop : drops) {
			if (seedNeeded && drop.getItem() instanceof BlockItem seed && seed.getBlock() == state.getBlock()) {
				drop.shrink(1);
				seedNeeded = false;
			}

			if (!drop.isEmpty()) {
				outputOrDrop(level, drop);
			}
		}

		level.destroyBlock(pos, false);

		if (replanted != null && !seedNeeded) {
			level.setBlock(pos, replanted, Block.UPDATE_ALL);
		}

		return true;
	}
}

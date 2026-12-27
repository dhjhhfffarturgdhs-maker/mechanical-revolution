package dev.mechanicalrevolution.blockentity.machine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/** Cuts items according to recipes. Without items it fells the tree in front of its blade. */
public class SawBlockEntity extends ProcessingBlockEntity {
	private static final int MAX_LOGS = 256;
	private static final double TICKS_PER_LOG = 8;
	private static final int SEARCH_INTERVAL = 20;

	private List<BlockPos> tree = List.of();
	private double felled;

	public SawBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SAW, pos, state, MachineKind.SAW);
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		return super.work(level, rate) || fellTree(level, rate);
	}

	private boolean fellTree(ServerLevel level, double rate) {
		BlockPos trunk = worldPosition.relative(getBlockState().getValue(FacingKineticBlock.FACING));

		if (level.getGameTime() % SEARCH_INTERVAL == 0 || !tree.isEmpty() && !level.getBlockState(trunk).is(BlockTags.LOGS)) {
			List<BlockPos> found = findTree(level, trunk);

			if (found.size() != tree.size()) {
				felled = 0;
			}

			tree = found;
		}

		if (tree.isEmpty()) {
			felled = 0;
			level.destroyBlockProgress(worldPosition.hashCode(), trunk, -1);
			return false;
		}

		felled += rate / (TICKS_PER_LOG * tree.size());
		level.destroyBlockProgress(worldPosition.hashCode(), trunk, (int) Math.min(9, felled * 10));

		if (felled >= 1.0) {
			tree.forEach(log -> level.destroyBlock(log, true));
			level.destroyBlockProgress(worldPosition.hashCode(), trunk, -1);
			tree = List.of();
			felled = 0;
		}

		return true;
	}

	/** Collects all logs of a tree, or nothing when the logs have no leaves, because then they are probably a house. */
	private static List<BlockPos> findTree(ServerLevel level, BlockPos trunk) {
		BlockState log = level.getBlockState(trunk);

		if (!log.is(BlockTags.LOGS)) {
			return List.of();
		}

		Block kind = log.getBlock();
		List<BlockPos> logs = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> open = new ArrayDeque<>();
		boolean leaves = false;
		open.add(trunk);
		seen.add(trunk);

		while (!open.isEmpty() && logs.size() < MAX_LOGS) {
			BlockPos pos = open.removeFirst();
			logs.add(pos);

			for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 1, 1))) {
				BlockState state = level.getBlockState(near);
				leaves |= state.is(BlockTags.LEAVES);

				if (state.is(kind) && !seen.contains(near)) {
					BlockPos next = near.immutable();
					seen.add(next);
					open.addLast(next);
				}
			}
		}

		return leaves ? logs : List.of();
	}

	@Override
	protected void showWork(ServerLevel level) {
		if (tree.isEmpty()) {
			super.showWork(level);
		} else {
			level.playSound(null, worldPosition, ModSounds.SAW, SoundSource.BLOCKS, 0.6F, 0.9F);
		}
	}
}

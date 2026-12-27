package dev.mechanicalrevolution.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.logistics.CrateBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.CropHarvest;
import dev.mechanicalrevolution.blockentity.machine.DrillBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.SawBlockEntity;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Drills, saws and harvesters that travel on a moving structure or a vehicle. Whatever they bring in goes into the chests and
 * crates on board.
 */
final class BoardTools {
	private static final double TICKS_PER_HARDNESS = 10;
	private static final double TICKS_PER_LOG = 5;
	private static final int SOUND_INTERVAL = 10;

	/** What a tool is busy with. */
	private static final class Job {
		private final BlockPos target;
		private final double needed;
		private double done;

		private Job(BlockPos target, double needed) {
			this.target = target;
			this.needed = needed;
		}
	}

	private final FrameEntity carrier;
	private final List<MovingStructure.Part> tools = new ArrayList<>();
	private final Map<BlockPos, Job> jobs = new HashMap<>();

	BoardTools(FrameEntity carrier) {
		this.carrier = carrier;
	}

	/** Has to be called whenever the blocks of the carrier have changed. */
	void refresh() {
		tools.clear();
		jobs.clear();

		for (MovingStructure.Part part : carrier.structure().parts()) {
			if (part.state().is(ModBlocks.DRILL) || part.state().is(ModBlocks.SAW) || part.state().is(ModBlocks.HARVESTER)) {
				tools.add(part);
			}
		}
	}

	/**
	 * Lets all tools work for one tick.
	 *
	 * @return whether the carrier has to wait, because something in front of a tool is still in the way
	 */
	boolean work(ServerLevel level) {
		boolean waiting = false;

		for (MovingStructure.Part tool : tools) {
			Direction front = tool.state().getValue(FacingKineticBlock.FACING);
			Vector3 cell = carrier.frame().toWorld(new Vector3(tool.pos().getX() + 0.5 + front.getStepX(), tool.pos().getY() + 0.5 + front.getStepY(),
					tool.pos().getZ() + 0.5 + front.getStepZ()));
			BlockPos target = BlockPos.containing(cell.x(), cell.y(), cell.z());

			if (tool.state().is(ModBlocks.HARVESTER)) {
				CropHarvest.harvest(level, target, stack -> stow(level, stack, target));
				CropHarvest.harvest(level, target.below(), stack -> stow(level, stack, target));
			} else {
				waiting |= cut(level, tool, target);
			}
		}

		return waiting;
	}

	/** Starts working on a block, or returns null when this tool cannot do anything with it. */
	private static Job begin(ServerLevel level, boolean saw, BlockPos target) {
		BlockState state = level.getBlockState(target);

		if (!saw) {
			return DrillBlockEntity.canDrill(level, target, state) ? new Job(target, 1 + TICKS_PER_HARDNESS * state.getDestroySpeed(level, target)) : null;
		}

		if (!state.is(BlockTags.LOGS)) {
			return null;
		}

		int logs = SawBlockEntity.findTree(level, target).size();
		return logs == 0 ? null : new Job(target, TICKS_PER_LOG * logs);
	}

	private boolean cut(ServerLevel level, MovingStructure.Part tool, BlockPos target) {
		boolean saw = tool.state().is(ModBlocks.SAW);
		Job job = jobs.get(tool.pos());

		if (job == null || !job.target.equals(target) || level.getBlockState(target).isAir()) {
			if (job != null) {
				level.destroyBlockProgress(cracks(tool), job.target, -1);
			}

			job = begin(level, saw, target);

			if (job == null) {
				jobs.remove(tool.pos());
				return false;
			}

			jobs.put(tool.pos(), job);
		}

		job.done++;
		level.destroyBlockProgress(cracks(tool), target, (int) Math.min(9, 10 * job.done / job.needed));

		if (carrier.tickCount % SOUND_INTERVAL == 0) {
			WorldEffects.sound(level, target, saw ? ModSounds.SAW : ModSounds.GRIND, 0.5, 1.2);
		}

		if (job.done < job.needed) {
			return true;
		}

		jobs.remove(tool.pos());
		level.destroyBlockProgress(cracks(tool), target, -1);
		List<BlockPos> loot = saw ? SawBlockEntity.findTree(level, target) : List.of(target);
		loot.forEach(pos -> bringIn(level, pos));
		return false;
	}

	/** Number under which the game shows the cracks of a tool. */
	private int cracks(MovingStructure.Part tool) {
		return carrier.getId() * 31 + tool.pos().hashCode();
	}

	private void bringIn(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		for (ItemStack drop : Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, new ItemStack(Items.DIAMOND_PICKAXE))) {
			stow(level, drop, pos);
		}

		level.destroyBlock(pos, false);
	}

	/** Puts an item into a container on board or drops it. */
	private void stow(ServerLevel level, ItemStack stack, BlockPos found) {
		ItemStack rest = stack;

		for (BlockEntity blockEntity : carrier.blockEntities()) {
			if (rest.isEmpty()) {
				return;
			}

			if (blockEntity instanceof CrateBlockEntity crate) {
				if (crate.content().amount > 0) {
					try (Transaction transaction = Transaction.openOuter()) {
						rest.shrink((int) crate.content().insert(ItemVariant.of(rest), rest.getCount(), transaction));
						transaction.commit();
					}
				}
			} else if (blockEntity instanceof Container container) {
				rest = HopperBlockEntity.addItem(null, container, rest, null);
			}
		}

		if (!rest.isEmpty()) {
			Block.popResource(level, found, rest);
		}
	}
}

package dev.mechanicalrevolution.blockentity.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/** Breaks the block in front of it and collects what drops. */
public class DrillBlockEntity extends MachineBlockEntity {
	private static final double TICKS_PER_HARDNESS = 14;
	private static final ItemStack BIT = new ItemStack(Items.DIAMOND_PICKAXE);

	public DrillBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DRILL, pos, state, MachineKind.DRILL);
	}

	@Override
	protected Direction outputSide(Direction front) {
		return front.getOpposite();
	}

	/** Whether a drill can do anything with a block. */
	public static boolean canDrill(ServerLevel level, BlockPos pos, BlockState state) {
		return !state.isAir() && state.getFluidState().isEmpty() && state.getDestroySpeed(level, pos) >= 0
				&& (!state.requiresCorrectToolForDrops() || BIT.isCorrectToolForDrops(state));
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		BlockPos target = worldPosition.relative(getBlockState().getValue(FacingKineticBlock.FACING));
		BlockState state = level.getBlockState(target);

		if (rate > 0 && level.getGameTime() % 10 == 0) {
			hurtEntities(level, target);
		}

		if (!canDrill(level, target, state) || outputsFull()) {
			if (progress > 0) {
				level.destroyBlockProgress(worldPosition.hashCode(), target, -1);
			}

			progress = 0;
			return false;
		}

		progress += rate / (6 + TICKS_PER_HARDNESS * state.getDestroySpeed(level, target));
		level.destroyBlockProgress(worldPosition.hashCode(), target, (int) Math.min(9, progress * 10));

		if (progress >= 1.0) {
			progress = 0;
			level.destroyBlockProgress(worldPosition.hashCode(), target, -1);

			for (ItemStack drop : Block.getDrops(state, level, target, level.getBlockEntity(target), null, BIT)) {
				outputOrDrop(level, drop);
			}

			level.destroyBlock(target, false);
		}

		return true;
	}

	private static void hurtEntities(ServerLevel level, BlockPos target) {
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(target).deflate(0.2))) {
			victim.hurtServer(level, level.damageSources().generic(), 3.0F);
		}
	}

	@Override
	protected void showWork(ServerLevel level) {
		level.playSound(null, worldPosition, ModSounds.GRIND, SoundSource.BLOCKS, 0.4F, 1.3F);
	}
}

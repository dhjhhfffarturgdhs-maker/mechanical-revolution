package dev.mechanicalrevolution.item;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.registry.ModSounds;
import dev.mechanicalrevolution.registry.ModTags;
import dev.mechanicalrevolution.util.BlockTurning;

/** Turns and adjusts blocks. Sneaking picks up blocks of this mod in one go. */
public class WrenchItem extends Item {
	public WrenchItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		Direction face = context.getClickedFace();

		if (player == null || !level.mayInteract(player, pos)
				|| !player.mayUseItemAt(pos, face, context.getItemInHand())) {
			return InteractionResult.PASS;
		}

		if (player.isSecondaryUseActive()) {
			return pickUp(level, pos, state, player, context.getItemInHand());
		}

		return adjust(level, pos, state, face, player);
	}

	private static InteractionResult pickUp(Level level, BlockPos pos, BlockState state, Player player, ItemStack wrench) {
		if (!state.is(ModTags.WRENCH_PICKUP)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			if (!player.hasInfiniteMaterials()) {
				List<ItemStack> drops = Block.getDrops(state, server, pos, level.getBlockEntity(pos), player, wrench);
				drops.forEach(player.getInventory()::placeItemBackInInventory);
			}

			level.destroyBlock(pos, false, player);
			playSound(level, pos);
		}

		return InteractionResult.SUCCESS;
	}

	private static InteractionResult adjust(Level level, BlockPos pos, BlockState state, Direction face, Player player) {
		if (state.getBlock() instanceof WrenchTarget target) {
			if (!level.isClientSide()) {
				target.onWrench(state, level, pos, player);
				playSound(level, pos);
			}

			return InteractionResult.SUCCESS;
		}

		if (!state.is(ModTags.WRENCH_ROTATABLE)) {
			return InteractionResult.PASS;
		}

		BlockState turned = BlockTurning.turn(state, face.getAxis());

		if (turned == state || !turned.canSurvive(level, pos)) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			level.setBlock(pos, turned, Block.UPDATE_ALL);
			playSound(level, pos);
		}

		return InteractionResult.SUCCESS;
	}

	private static void playSound(Level level, BlockPos pos) {
		float pitch = 0.95F + 0.1F * level.getRandom().nextFloat();
		level.playSound(null, pos, ModSounds.WRENCH_USE, SoundSource.BLOCKS, 0.7F, pitch);
	}
}

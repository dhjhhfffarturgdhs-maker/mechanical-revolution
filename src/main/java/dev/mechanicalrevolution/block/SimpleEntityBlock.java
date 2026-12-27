package dev.mechanicalrevolution.block;

import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.Usable;

/** Base of blocks with a block entity that do not take part in rotation: tanks, pipes and crates. */
public class SimpleEntityBlock extends BaseEntityBlock {
	private final Supplier<? extends BlockEntityType<?>> type;

	public SimpleEntityBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties);
		this.type = type;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return MapCodec.unit(this);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return type.get().create(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
			BlockEntityType<T> blockEntityType) {
		return level.isClientSide() ? null : (world, pos, blockState, blockEntity) -> {
			if (blockEntity instanceof ServerTicking ticking && world instanceof ServerLevel server) {
				ticking.serverTick(server);
			}
		};
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof Usable usable) {
			InteractionResult result = usable.useItem(player, hand, stack, hit.getDirection());

			if (result != InteractionResult.PASS) {
				return result;
			}
		}

		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return level.getBlockEntity(pos) instanceof Usable usable ? usable.useEmptyHand(player, hit.getDirection())
				: InteractionResult.PASS;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	/** Comparators read how full the block is. */
	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return level.getBlockEntity(pos) instanceof FillLevel fill && fill.fillLevel() > 0
				? 1 + (int) Math.floor(14 * Math.min(1.0, fill.fillLevel())) : 0;
	}

	/** Something that can be partly full, from 0 to 1. */
	public interface FillLevel {
		double fillLevel();
	}
}

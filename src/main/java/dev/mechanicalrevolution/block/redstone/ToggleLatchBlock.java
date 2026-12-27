package dev.mechanicalrevolution.block.redstone;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Every signal from behind switches it over: on, off, on, off. A click does the same. */
public class ToggleLatchBlock extends DirectedDeviceBlock {
	public static final MapCodec<ToggleLatchBlock> CODEC = simpleCodec(ToggleLatchBlock::new);

	public ToggleLatchBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void inputChanged(BlockState state, Level level, BlockPos pos, boolean powered) {
		update(level, pos, powered ? state.cycle(LIT) : state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			update(level, pos, state.cycle(LIT));
		}

		return InteractionResult.SUCCESS;
	}
}

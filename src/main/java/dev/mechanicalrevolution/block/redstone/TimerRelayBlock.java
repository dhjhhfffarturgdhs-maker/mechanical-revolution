package dev.mechanicalrevolution.block.redstone;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.blockentity.redstone.TimerRelayBlockEntity;
import dev.mechanicalrevolution.network.ClientBridge;

/**
 * Keeps a signal alive for some time after it has ended. The wrench turns it into a clock that gives a short signal again and
 * again until somebody stops it with a signal from behind.
 */
public class TimerRelayBlock extends DirectedDeviceBlock implements EntityBlock, WrenchTarget {
	public static final MapCodec<TimerRelayBlock> CODEC = simpleCodec(TimerRelayBlock::new);
	/** Whether it works as a clock. */
	public static final BooleanProperty CLOCK = BlockStateProperties.INVERTED;

	public TimerRelayBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(CLOCK, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(CLOCK);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TimerRelayBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : (world, pos, blockState, blockEntity) -> {
			if (blockEntity instanceof TimerRelayBlockEntity timer && world instanceof ServerLevel server) {
				timer.serverTick(server);
			}
		};
	}

	@Override
	protected void inputChanged(BlockState state, Level level, BlockPos pos, boolean powered) {
		boolean lit = state.getValue(CLOCK) ? !powered && state.getValue(LIT) : powered || state.getValue(LIT);
		update(level, pos, state.setValue(LIT, lit));

		if (level.getBlockEntity(pos) instanceof TimerRelayBlockEntity timer) {
			timer.restart();
		}
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState changed = state.cycle(CLOCK).setValue(LIT, false);
		update(level, pos, changed);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".timer."
				+ (changed.getValue(CLOCK) ? "clock" : "delay")), true);

		if (level.getBlockEntity(pos) instanceof TimerRelayBlockEntity timer) {
			timer.restart();
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			ClientBridge.openAdjustment(pos);
		}

		return InteractionResult.SUCCESS;
	}
}

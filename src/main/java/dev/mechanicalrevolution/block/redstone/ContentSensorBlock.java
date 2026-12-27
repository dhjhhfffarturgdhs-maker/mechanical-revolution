package dev.mechanicalrevolution.block.redstone;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import dev.mechanicalrevolution.blockentity.redstone.ContentSensorBlockEntity;
import dev.mechanicalrevolution.network.ClientBridge;

/**
 * Looks at the block behind it and gives a signal to the front while that block is full enough. The wrench turns the rule
 * round, then it reports that something is running out. A comparator reads how full the block is.
 */
public class ContentSensorBlock extends DirectedDeviceBlock implements EntityBlock, WrenchTarget {
	public static final MapCodec<ContentSensorBlock> CODEC = simpleCodec(ContentSensorBlock::new);
	/** Whether the signal comes when there is too little. */
	public static final BooleanProperty INVERTED = BlockStateProperties.INVERTED;

	public ContentSensorBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(INVERTED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(INVERTED);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ContentSensorBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : (world, pos, blockState, blockEntity) -> {
			if (blockEntity instanceof ContentSensorBlockEntity sensor && world instanceof ServerLevel server) {
				sensor.serverTick(server);
			}
		};
	}

	/** Signals from behind mean nothing to a sensor. */
	@Override
	protected void inputChanged(BlockState state, Level level, BlockPos pos, boolean powered) {
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState changed = state.cycle(INVERTED);
		update(level, pos, changed);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".content_sensor."
				+ (changed.getValue(INVERTED) ? "less" : "more")), true);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			ClientBridge.openAdjustment(pos);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return level.getBlockEntity(pos) instanceof ContentSensorBlockEntity sensor ? sensor.comparatorSignal() : 0;
	}
}

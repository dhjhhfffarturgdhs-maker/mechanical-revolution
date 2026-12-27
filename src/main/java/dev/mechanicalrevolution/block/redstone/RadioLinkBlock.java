package dev.mechanicalrevolution.block.redstone;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.network.ClientBridge;

/** Sends redstone signals through the air to all receivers on the same channel. The wrench switches between both roles. */
public class RadioLinkBlock extends SimpleEntityBlock implements WrenchTarget {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	/** Whether it receives. A new one sends. */
	public static final BooleanProperty RECEIVING = BlockStateProperties.INVERTED;
	public static final IntegerProperty POWER = BlockStateProperties.POWER;

	public RadioLinkBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RECEIVING, false).setValue(POWER, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, RECEIVING, POWER);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return DirectedDeviceBlock.SHAPE;
	}

	/** Shows and gives out a new strength. */
	public static void setPower(Level level, BlockPos pos, BlockState state, int power) {
		if (state.getValue(POWER) != power) {
			level.setBlock(pos, state.setValue(POWER, power), Block.UPDATE_ALL);
			level.updateNeighborsAt(pos.below(), state.getBlock(), null);
		}
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState changed = state.cycle(RECEIVING).setValue(POWER, 0);
		level.setBlock(pos, changed, Block.UPDATE_ALL);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".radio."
				+ (changed.getValue(RECEIVING) ? "receiver" : "transmitter")), true);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			ClientBridge.openAdjustment(pos);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return state.getValue(RECEIVING) ? state.getValue(POWER) : 0;
	}

	/** Goes through the block it stands on, so that a machine below reacts as well. */
	@Override
	protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return side == Direction.UP ? getSignal(state, level, pos, side) : 0;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return state.getValue(POWER);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}
}

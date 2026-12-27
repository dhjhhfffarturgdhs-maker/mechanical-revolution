package dev.mechanicalrevolution.block.electric;

import java.util.Map;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;

/** A camera for walls, ceilings and floors. It gives a signal when it sees what it has to watch for. */
public class CameraBlock extends SimpleEntityBlock implements WrenchTarget {
	/** Points away from the block that carries it. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	/** Whether it raises the alarm. */
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.UP, box(4, 0, 4, 12, 13, 12), Direction.DOWN, box(4, 3, 4, 12, 16, 12),
			Direction.NORTH, box(4, 4, 3, 12, 13, 16), Direction.SOUTH, box(4, 4, 0, 12, 13, 13),
			Direction.WEST, box(3, 4, 4, 16, 13, 12), Direction.EAST, box(0, 4, 4, 13, 13, 12));

	public CameraBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(POWERED, false).setValue(Electronics.RUNNING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWERED, Electronics.RUNNING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getClickedFace());
	}

	/** On a wall it looks into the room, elsewhere in the direction in which the player looks. */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);

		if (level.getBlockEntity(pos) instanceof CameraBlockEntity camera) {
			Direction facing = state.getValue(FACING);
			camera.lookTowards(facing.getAxis().isHorizontal() ? facing.toYRot() : placer == null ? 0 : placer.getYRot());
		}
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		if (level.getBlockEntity(pos) instanceof CameraBlockEntity camera) {
			camera.watchForNext();
			player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".camera.watch." + camera.watch().key()), true);
		}
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return state.getValue(POWERED) ? 15 : 0;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return false;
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

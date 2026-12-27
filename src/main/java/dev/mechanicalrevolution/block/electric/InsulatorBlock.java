package dev.mechanicalrevolution.block.electric;

import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;

/** Holds wires that hang through the air. Its foot touches cables, accumulators and devices. The wrench takes all wires off. */
public class InsulatorBlock extends SimpleEntityBlock implements WrenchTarget {
	/** Points away from the block that carries it. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.UP, box(5, 0, 5, 11, 13, 11), Direction.DOWN, box(5, 3, 5, 11, 16, 11),
			Direction.NORTH, box(5, 5, 3, 11, 11, 16), Direction.SOUTH, box(5, 5, 0, 11, 11, 13),
			Direction.WEST, box(3, 5, 5, 16, 11, 11), Direction.EAST, box(0, 5, 5, 13, 11, 11));

	public InsulatorBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getClickedFace());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		if (level.getBlockEntity(pos) instanceof InsulatorBlockEntity insulator) {
			insulator.cutAll();
			player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".wire.cut"), true);
		}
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

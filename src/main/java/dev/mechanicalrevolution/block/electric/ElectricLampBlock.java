package dev.mechanicalrevolution.block.electric;

import java.util.Map;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.blockentity.electric.ElectricLampBlockEntity;

/** A lamp that needs electricity. A signal switches it off, and the wrench decides whether it also shines by day. */
public class ElectricLampBlock extends SimpleEntityBlock implements WrenchTarget {
	/** Points away from the block that carries it. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** Whether it saves electricity as long as there is enough daylight. */
	public static final BooleanProperty AUTOMATIC = BooleanProperty.create("automatic");
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(
			Direction.UP, box(3, 0, 3, 13, 7, 13), Direction.DOWN, box(3, 9, 3, 13, 16, 13),
			Direction.NORTH, box(3, 3, 9, 13, 13, 16), Direction.SOUTH, box(3, 3, 0, 13, 13, 7),
			Direction.WEST, box(9, 3, 3, 16, 13, 13), Direction.EAST, box(0, 3, 3, 7, 13, 13));

	public ElectricLampBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(LIT, false).setValue(AUTOMATIC, false));
	}

	public static int lightLevel(BlockState state) {
		return state.getValue(LIT) ? 15 : 0;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT, AUTOMATIC);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getClickedFace());
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, @Nullable Orientation orientation,
			boolean movedByPiston) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ElectricLampBlockEntity lamp) {
			lamp.look();
		}
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState changed = state.cycle(AUTOMATIC);
		level.setBlock(pos, changed, Block.UPDATE_ALL);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".electric_lamp."
				+ (changed.getValue(AUTOMATIC) ? "automatic" : "always")), true);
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

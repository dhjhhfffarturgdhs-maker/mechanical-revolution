package dev.mechanicalrevolution.block.warehouse;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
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

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.WrenchTarget;

/** Has a storage behind it and a tunnel for parcels at its front. The wrench decides whether it packs or unpacks. */
public class PackerBlock extends SimpleEntityBlock implements WrenchTarget {
	/** Side with the tunnel. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final BooleanProperty UNPACKING = BooleanProperty.create("unpacking");

	public PackerBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(UNPACKING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, UNPACKING);
	}

	/** Turns its back to the container that was clicked, or its front to the player if there is none. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction side = context.getClickedFace();
		boolean atStorage = ItemStorage.SIDED.find(context.getLevel(), context.getClickedPos().relative(side.getOpposite()), side) != null;
		return defaultBlockState().setValue(FACING, atStorage ? side : context.getNearestLookingDirection().getOpposite());
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState changed = state.cycle(UNPACKING);
		level.setBlock(pos, changed, Block.UPDATE_ALL);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".packer."
				+ (changed.getValue(UNPACKING) ? "unpacks" : "packs")), true);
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

package dev.mechanicalrevolution.block.aviation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;

/** Propellers and rotors. The blades reach far beyond the block but do not get in anybody's way. */
public class HubBlock extends EngineBlock implements EntityBlock {
	private static final VoxelShape HUB = Block.box(4, 4, 4, 12, 12, 12);
	private static final VoxelShape MAST = Block.box(5, 0, 5, 11, 14, 11);

	public HubBlock(Properties properties, PartKind kind) {
		super(properties, kind);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		if (kind().isMainRotor()) {
			return defaultBlockState().setValue(FACING, Direction.UP);
		}

		Direction face = context.getClickedFace();
		// Tail rotors only make sense at the side of a tail boom, propellers may point anywhere.
		return kind() == PartKind.TAIL_ROTOR && face.getAxis().isVertical()
				? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise()) : defaultBlockState().setValue(FACING, face);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return kind().isMainRotor() ? MAST : HUB;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AircraftPartBlockEntity(pos, state);
	}
}

package dev.mechanicalrevolution.block.aviation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;

/** A part with something that moves: ailerons, elevators, rudders and wheels. */
public class HingedPartBlock extends DirectedPartBlock implements EntityBlock {
	public HingedPartBlock(Properties properties, PartKind kind, VoxelShape north) {
		super(properties, kind, north);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AircraftPartBlockEntity(pos, state);
	}
}

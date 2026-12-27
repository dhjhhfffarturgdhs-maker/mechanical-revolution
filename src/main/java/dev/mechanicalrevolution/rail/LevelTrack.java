package dev.mechanicalrevolution.rail;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

import dev.mechanicalrevolution.rail.Rail.End;

/** Finds the ordinary rails of the game. */
public record LevelTrack(Level level) implements Track {
	public static BlockPos pos(Rail.Cell cell) {
		return new BlockPos(cell.x(), cell.y(), cell.z());
	}

	public static Rail.Cell cell(BlockPos pos) {
		return new Rail.Cell(pos.getX(), pos.getY(), pos.getZ());
	}

	@Override
	public @Nullable Rail rail(Rail.Cell cell) {
		BlockPos pos = pos(cell);

		if (!level.isLoaded(pos)) {
			return null;
		}

		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof BaseRailBlock block ? of(cell, state.getValue(block.getShapeProperty())) : null;
	}

	private static Rail of(Rail.Cell cell, RailShape shape) {
		return switch (shape) {
			case NORTH_SOUTH -> new Rail(cell, End.NORTH, End.SOUTH);
			case EAST_WEST -> new Rail(cell, End.WEST, End.EAST);
			case ASCENDING_EAST -> new Rail(cell, End.WEST, End.EAST.up());
			case ASCENDING_WEST -> new Rail(cell, End.EAST, End.WEST.up());
			case ASCENDING_NORTH -> new Rail(cell, End.SOUTH, End.NORTH.up());
			case ASCENDING_SOUTH -> new Rail(cell, End.NORTH, End.SOUTH.up());
			case SOUTH_EAST -> new Rail(cell, End.SOUTH, End.EAST);
			case SOUTH_WEST -> new Rail(cell, End.SOUTH, End.WEST);
			case NORTH_WEST -> new Rail(cell, End.NORTH, End.WEST);
			case NORTH_EAST -> new Rail(cell, End.NORTH, End.EAST);
		};
	}
}

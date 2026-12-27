package dev.mechanicalrevolution.rail;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

import dev.mechanicalrevolution.rail.Rail.End;

/** Finds the ordinary rails of the game. */
public record LevelTrack(Level level) implements Navigator.Yard {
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

	/** Only plain rails have curves. */
	@Override
	public boolean isFlexible(Rail.Cell cell) {
		return level.getBlockState(pos(cell)).hasProperty(RailBlock.SHAPE);
	}

	/** Gives a level rail another shape, as redstone would do with a switch. */
	public void bend(Rail wanted) {
		BlockPos pos = pos(wanted.cell());
		BlockState state = level.getBlockState(pos);

		for (RailShape shape : RailShape.values()) {
			Rail rail = of(wanted.cell(), shape);
			boolean same = rail.first().equals(wanted.first()) && rail.second().equals(wanted.second())
					|| rail.first().equals(wanted.second()) && rail.second().equals(wanted.first());

			if (same && state.hasProperty(RailBlock.SHAPE) && state.getValue(RailBlock.SHAPE) != shape) {
				level.setBlock(pos, state.setValue(RailBlock.SHAPE, shape), Block.UPDATE_ALL);
				level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6F, 0.7F);
			}
		}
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

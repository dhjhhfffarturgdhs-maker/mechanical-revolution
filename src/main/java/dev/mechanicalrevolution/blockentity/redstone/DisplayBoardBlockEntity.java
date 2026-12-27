package dev.mechanicalrevolution.blockentity.redstone;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.blockentity.electric.ElectronicBlockEntity;
import dev.mechanicalrevolution.power.Appliance;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** The electricity of a display board. What it says is worked out by the players themselves. */
public class DisplayBoardBlockEntity extends ElectronicBlockEntity {
	public DisplayBoardBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DISPLAY_BOARD, pos, state, Appliance.BOARD);
	}
}

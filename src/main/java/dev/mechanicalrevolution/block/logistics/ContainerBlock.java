package dev.mechanicalrevolution.block.logistics;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import dev.mechanicalrevolution.blockentity.logistics.ContainerBlockEntity;

/** A steel box with room for 54 different stacks. Works on moving structures and vehicles, too. */
public class ContainerBlock extends CrateBlock {
	public ContainerBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ContainerBlockEntity container) {
			player.openMenu(container);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
	}
}

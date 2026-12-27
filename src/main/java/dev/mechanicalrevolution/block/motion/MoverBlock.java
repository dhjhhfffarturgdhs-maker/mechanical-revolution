package dev.mechanicalrevolution.block.motion;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.block.kinetic.MachineBlock;
import dev.mechanicalrevolution.blockentity.motion.MoverBlockEntity;

/** Housing of bearings, actuators and winches. The wrench chooses whether the shaft or a signal decides the direction. */
public class MoverBlock extends MachineBlock implements WrenchTarget {
	public MoverBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Design design) {
		super(properties, type, design);
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		if (level.getBlockEntity(pos) instanceof MoverBlockEntity mover) {
			mover.switchMode();
			player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".mover."
					+ (mover.mode() == 0 ? "shaft" : "signal")), true);
		}
	}
}

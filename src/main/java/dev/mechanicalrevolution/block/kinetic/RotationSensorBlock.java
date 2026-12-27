package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.blockentity.kinetic.RotationSensorBlockEntity;

/** An axle that gives a redstone signal depending on its speed. */
public class RotationSensorBlock extends MachineBlock {
	public RotationSensorBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Design design) {
		super(properties, type, design);
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return level.getBlockEntity(pos) instanceof RotationSensorBlockEntity sensor ? sensor.signal() : 0;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return getSignal(state, level, pos, side);
	}
}

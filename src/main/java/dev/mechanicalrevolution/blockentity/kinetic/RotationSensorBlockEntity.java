package dev.mechanicalrevolution.blockentity.kinetic;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Measures speed. The signal grows from 0 to 15 while the speed grows from 0 to the chosen value. */
public class RotationSensorBlockEntity extends KineticBlockEntity implements ServerTicking, Adjustable {
	private int fullScale = 128;
	private int signal;

	public RotationSensorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ROTATION_SENSOR, pos, state);
	}

	/** Redstone signal from 0 to 15. */
	public int signal() {
		return signal;
	}

	@Override
	public void serverTick(ServerLevel level) {
		double share = Math.abs(rpm()) / fullScale;
		int measured = share < 0.01 ? 0 : Math.clamp((int) Math.ceil(share * 15 - 0.25), 1, 15);

		if (measured != signal) {
			signal = measured;
			setChanged();
			level.updateNeighborsAt(worldPosition, getBlockState().getBlock(), null);
		}
	}

	@Override
	public int minValue() {
		return 8;
	}

	@Override
	public int maxValue() {
		return 2048;
	}

	@Override
	public int valueStep() {
		return 8;
	}

	@Override
	public int value() {
		return fullScale;
	}

	@Override
	public void setValue(int value) {
		fullScale = value;
		sync();
	}

	@Override
	public String valueName() {
		return "full_scale";
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("FullScale", fullScale);
		output.putInt("Signal", signal);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		fullScale = input.getIntOr("FullScale", 128);
		signal = input.getIntOr("Signal", 0);
	}
}

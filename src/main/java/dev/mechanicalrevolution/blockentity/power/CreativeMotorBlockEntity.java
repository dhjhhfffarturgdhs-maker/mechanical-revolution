package dev.mechanicalrevolution.blockentity.power;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.power.GovernedSource;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Unlimited rotation for creative mode and for trying things out. */
public class CreativeMotorBlockEntity extends KineticBlockEntity implements Adjustable {
	private static final double TORQUE = 100_000;

	private final GovernedSource source = new GovernedSource();
	private int rpm = 64;

	public CreativeMotorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CREATIVE_MOTOR, pos, state);
		apply();
	}

	private void apply() {
		source.set(Math.abs(rpm), TORQUE, rpm);
	}

	@Override
	public TorqueSource torqueSource() {
		return source;
	}

	@Override
	public int minValue() {
		return -2048;
	}

	@Override
	public int maxValue() {
		return 2048;
	}

	@Override
	public int valueStep() {
		return 16;
	}

	@Override
	public int value() {
		return rpm;
	}

	@Override
	public void setValue(int value) {
		rpm = value;
		apply();
		sync();
	}

	@Override
	public String valueName() {
		return "speed";
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Rpm", rpm);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		rpm = input.getIntOr("Rpm", 64);
		apply();
	}
}

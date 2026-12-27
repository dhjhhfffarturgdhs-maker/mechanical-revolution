package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.electric.PowerPlug;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.power.ElectricMotor;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Turns electricity from accumulators into rotation at a speed the player chooses. A redstone signal stops it. */
public class ElectricMotorBlockEntity extends KineticBlockEntity
		implements ServerTicking, Adjustable, RedstoneListener, Inspectable {
	private final ElectricMotor motor = new ElectricMotor(15_000, 400);
	private final PowerPlug plug = new PowerPlug();
	private int rpm = 128;
	private boolean stopped;
	private double available;

	public ElectricMotorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ELECTRIC_MOTOR, pos, state);
	}

	@Override
	public TorqueSource torqueSource() {
		return motor;
	}

	@Override
	public void serverTick(ServerLevel level) {
		plug.update(level, worldPosition);
		boolean hadPower = available > 0;
		available = plug.available();
		motor.setTargetRpm(stopped ? 0 : rpm);
		plug.drain(motor.step(0.05, omega(), available));

		if (level.getGameTime() % 20 == 0 || hadPower != available > 0) {
			sync();
		}
	}

	@Override
	public void onRedstone(boolean powered) {
		stopped = powered;
	}

	@Override
	public int minValue() {
		return -1024;
	}

	@Override
	public int maxValue() {
		return 1024;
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
		sync();
	}

	@Override
	public String valueName() {
		return "speed";
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("target_speed", String.valueOf(rpm));
		lines.accept("energy", String.format(Locale.ROOT, "%.0f", available / 1000));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Rpm", rpm);
		output.putBoolean("Stopped", stopped);
		output.putDouble("Available", available);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		rpm = input.getIntOr("Rpm", 128);
		stopped = input.getBooleanOr("Stopped", false);
		available = input.getDoubleOr("Available", 0);
	}
}

package dev.mechanicalrevolution.blockentity.kinetic;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/**
 * A stepless gearbox. It keeps its front at the chosen speed by changing the gear ratio, so a slow front has more torque
 * and a fast one less.
 */
public class SpeedControllerBlockEntity extends KineticBlockEntity implements ServerTicking, Adjustable, Inspectable {
	private static final double MAX_RATIO = 8.0;
	private static final int INTERVAL = 10;

	private int target = 64;
	private double ratio = 1.0;

	public SpeedControllerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SPEED_CONTROLLER, pos, state);
	}

	/** Speed of the front compared with the back. */
	public double ratio() {
		return ratio;
	}

	@Override
	public void addPorts(PortList ports) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		ports.axle(front.getOpposite()).axle(front, ratio);
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (level.getGameTime() % INTERVAL != 0) {
			return;
		}

		double input = Math.abs(rpm());

		if (input < 1.0) {
			return; // Keep the last gear until something turns again.
		}

		double wanted = Math.clamp(target / input, 1.0 / MAX_RATIO, MAX_RATIO);

		if (Math.abs(wanted / ratio - 1.0) > 0.03) {
			ratio = wanted;
			refreshNetwork();
			sync();
		}
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return 1024;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return target;
	}

	@Override
	public void setValue(int value) {
		target = value;
		sync();
	}

	@Override
	public String valueName() {
		return "speed";
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("target_speed", String.valueOf(target));
		lines.accept("ratio", String.format(Locale.ROOT, "%.2f", ratio));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Target", target);
		output.putDouble("Ratio", ratio);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		target = input.getIntOr("Target", 64);
		ratio = Math.clamp(input.getDoubleOr("Ratio", 1.0), 1.0 / MAX_RATIO, MAX_RATIO);
	}
}

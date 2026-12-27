package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Stores electricity. */
public class AccumulatorBlockEntity extends KineticBlockEntity implements ServerTicking, EnergyStore, Inspectable {
	private static final double CAPACITY = 4.0e6;

	private double energy;
	private double sentEnergy;

	public AccumulatorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ACCUMULATOR, pos, state);
	}

	@Override
	public double energy() {
		return energy;
	}

	@Override
	public double capacity() {
		return CAPACITY;
	}

	@Override
	public double drain(double joules) {
		double taken = Math.clamp(joules, 0.0, energy);
		energy -= taken;
		return taken;
	}

	@Override
	public double charge(double joules) {
		double added = Math.clamp(joules, 0.0, CAPACITY - energy);
		energy += added;
		return added;
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (level.getGameTime() % 20 == 0 && Math.abs(energy - sentEnergy) > 0.002 * CAPACITY) {
			sentEnergy = energy;
			sync();
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("charge", String.format(Locale.ROOT, "%.0f / %.0f", energy / 1000, CAPACITY / 1000));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putDouble("Energy", energy);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		energy = Math.clamp(input.getDoubleOr("Energy", 0), 0.0, CAPACITY);
	}
}

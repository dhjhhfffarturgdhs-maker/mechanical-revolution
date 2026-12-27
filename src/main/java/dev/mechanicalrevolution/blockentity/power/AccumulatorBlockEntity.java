package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.electric.AccumulatorBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.electric.PowerNetwork;
import dev.mechanicalrevolution.electric.PowerPlug;
import dev.mechanicalrevolution.power.EnergyStore;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Stores electricity and knows what happens in its network. */
public class AccumulatorBlockEntity extends KineticBlockEntity implements ServerTicking, EnergyStore, Inspectable {
	public static final double CAPACITY = 4.0e6;
	private static final int INTERVAL = 20;
	/** Changes that are smaller than this share are not worth a message to the players. */
	private static final double NOTICEABLE = 0.002;
	private static final double KILO = 1000;

	/**
	 * What instruments say about the whole network.
	 *
	 * @param stored      energy in all accumulators
	 * @param capacity    what all accumulators can hold together
	 * @param income      power in watts that flows in
	 * @param consumption power in watts that is used
	 */
	private record Report(double stored, double capacity, double income, double consumption) {
		private static final Report NOTHING = new Report(0, 0, 0, 0);

		private boolean isLike(Report other) {
			return capacity == other.capacity && Math.abs(stored - other.stored) <= NOTICEABLE * capacity
					&& Math.abs(income - other.income) <= 1 && Math.abs(consumption - other.consumption) <= 1;
		}
	}

	private final PowerPlug plug = new PowerPlug();
	private double energy;
	private double sentEnergy = -1;
	private Report report = Report.NOTHING;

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
		if ((level.getGameTime() + worldPosition.asLong()) % INTERVAL != 0) {
			return;
		}

		plug.update(level, worldPosition);
		Report measured = plug.networks().isEmpty() ? Report.NOTHING : report(plug.networks().getFirst());

		if (Math.abs(energy - sentEnergy) > NOTICEABLE * CAPACITY || !measured.isLike(report)) {
			sentEnergy = energy;
			report = measured;
			sync();
			showCharge(level);
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	private static Report report(PowerNetwork network) {
		return new Report(network.pool().energy(), network.pool().capacity(), network.income(), network.consumption());
	}

	/** Switches the lights. They do not flicker when the charge swings around the border between two of them. */
	private void showCharge(ServerLevel level) {
		double lights = AccumulatorBlock.LIGHTS * energy / CAPACITY;
		int shown = getBlockState().getValue(AccumulatorBlock.CHARGE);

		if (Math.abs(lights - shown) > 0.6) {
			level.setBlock(worldPosition, getBlockState().setValue(AccumulatorBlock.CHARGE, (int) Math.round(lights)), Block.UPDATE_CLIENTS);
		}
	}

	private static String kilo(String format, double value) {
		return String.format(Locale.ROOT, format, value / KILO);
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("charge", kilo("%.0f", energy) + " / " + kilo("%.0f", CAPACITY));

		if (report.capacity > CAPACITY) {
			lines.accept("network_charge", kilo("%.0f", report.stored) + " / " + kilo("%.0f", report.capacity));
		}

		lines.accept("electric_income", kilo("%.2f", report.income));
		lines.accept("electric_consumption", kilo("%.2f", report.consumption));
		double gain = report.income - report.consumption;

		// Within these limits it takes hours, which nobody needs to know exactly.
		if (gain < -1 && report.stored > 0) {
			lines.accept("minutes_left", minutes(report.stored / -gain));
		} else if (gain > 1 && report.stored < report.capacity) {
			lines.accept("minutes_until_full", minutes((report.capacity - report.stored) / gain));
		}
	}

	private static String minutes(double seconds) {
		long whole = Math.round(seconds);
		return String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putDouble("Energy", energy);
		output.putDouble("Stored", report.stored);
		output.putDouble("Capacity", report.capacity);
		output.putDouble("Income", report.income);
		output.putDouble("Consumption", report.consumption);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		energy = Math.clamp(input.getDoubleOr("Energy", 0), 0.0, CAPACITY);
		report = new Report(input.getDoubleOr("Stored", 0), input.getDoubleOr("Capacity", 0), input.getDoubleOr("Income", 0),
				input.getDoubleOr("Consumption", 0));
	}
}

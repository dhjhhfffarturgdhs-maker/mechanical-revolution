package dev.mechanicalrevolution.blockentity.fluid;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;

import dev.mechanicalrevolution.block.fluid.PipeBlock;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Remembers what flows through a pipe, for display, and which liquid a filter lets through. */
public class PipeBlockEntity extends SyncedBlockEntity implements Inspectable, Demonstrable {
	/** How long a pipe still counts as flowing after a pump has last reported. */
	private static final int MEMORY = 40;
	/** Time in places that belong to no world. */
	private static final long TIMELESS = Long.MAX_VALUE / 2;

	private FluidVariant content = FluidVariant.blank();
	private FluidVariant filter = FluidVariant.blank();
	private double pressure;
	private long reportedAt = Long.MIN_VALUE / 2;
	private boolean powered;

	public PipeBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.PIPE, pos, state);
	}

	/** Called by a pump that presses liquid through this pipe. */
	public void report(FluidVariant flowing, double bar, long time) {
		boolean stale = time - reportedAt > MEMORY / 2;
		reportedAt = time;

		if (stale || !content.equals(flowing) || Math.abs(bar - pressure) > 0.05) {
			content = flowing;
			pressure = bar;
			sync();
		}
	}

	/** What flows through the pipe right now, or blank. */
	public FluidVariant flowing() {
		long now = level == null ? TIMELESS : level.getGameTime();
		return now - reportedAt <= MEMORY ? content : FluidVariant.blank();
	}

	@Override
	public void demonstrate() {
		content = FluidVariant.of(Fluids.WATER);
		reportedAt = TIMELESS;
	}

	public FluidVariant filter() {
		return filter;
	}

	public void setFilter(FluidVariant wanted) {
		filter = wanted;
		sync();
	}

	/** Whether a liquid can pass here. */
	public boolean allows(FluidVariant liquid) {
		return getBlockState().getValue(PipeBlock.OPEN) && (filter.isBlank() || filter.equals(liquid));
	}

	/** A changing signal moves the valve; a constant one leaves it to the player. */
	public BlockState applySignal(BlockState state, boolean signal) {
		if (signal == powered) {
			return state;
		}

		powered = signal;
		setChanged();
		return state.setValue(PipeBlock.OPEN, !signal);
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		FluidVariant flowing = flowing();

		if (flowing.isBlank()) {
			lines.accept("no_flow", "");
		} else {
			lines.accept("flow", FluidVariantAttributes.getName(flowing).getString());
			lines.accept("pressure", String.format(Locale.ROOT, "%.1f", pressure));
		}

		if (!filter.isBlank()) {
			lines.accept("lets_through", FluidVariantAttributes.getName(filter).getString());
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("Content", FluidVariant.CODEC, content);
		output.store("Filter", FluidVariant.CODEC, filter);
		output.putDouble("Pressure", pressure);
		output.putLong("ReportedAt", reportedAt);
		output.putBoolean("Powered", powered);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		content = input.read("Content", FluidVariant.CODEC).orElse(FluidVariant.blank());
		filter = input.read("Filter", FluidVariant.CODEC).orElse(FluidVariant.blank());
		pressure = input.getDoubleOr("Pressure", 0);
		reportedAt = input.getLongOr("ReportedAt", Long.MIN_VALUE / 2);
		powered = input.getBooleanOr("Powered", false);
	}
}

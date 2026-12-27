package dev.mechanicalrevolution.blockentity.fluid;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.block.PowerCableBlock;
import dev.mechanicalrevolution.block.fluid.PipeBlock;
import dev.mechanicalrevolution.block.fluid.PumpBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.fluid.PipeSearch;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/**
 * Sucks liquid out of tanks, pipes or open water behind it and presses it through the pipes in front. The speed decides
 * both the amount and the pressure: water for a high tower needs a fast pump.
 */
public class PumpBlockEntity extends KineticBlockEntity implements ServerTicking, Inspectable, Adjustable {
	private static final double BAR_PER_RPM = 3.0 / 128;
	private static final double MILLIBUCKETS_PER_REVOLUTION = 100;
	private static final double SUCTION = 0.8;
	private static final double TORQUE = 30;
	private static final int MAX_PIPES = 256;
	private static final int SEARCH_INTERVAL = 20;
	/** Water next to this many other water blocks counts as a lake that never runs dry. */
	private static final int LAKE = 2;

	private final MechanicalLoad load = speed -> isPumping() ? TORQUE : 2;
	private PipeSearch.Result<BlockPos> inlet = new PipeSearch.Result<>(List.of(), List.of());
	private PipeSearch.Result<BlockPos> outlet = new PipeSearch.Result<>(List.of(), List.of());
	private FluidVariant liquid = FluidVariant.blank();
	private double flow;
	/** Share of the possible amount the player wants, in percent. */
	private int limit = 100;
	private double unusedDroplets;
	private int cooldown;

	public PumpBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MECHANICAL_PUMP, pos, state);
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return load;
	}

	@Override
	public int minValue() {
		return 10;
	}

	@Override
	public int maxValue() {
		return 100;
	}

	@Override
	public int valueStep() {
		return 10;
	}

	@Override
	public int value() {
		return limit;
	}

	@Override
	public void setValue(int value) {
		limit = value;
		sync();
	}

	@Override
	public String valueName() {
		return "flow_limit";
	}

	private boolean isPumping() {
		return flow > 0;
	}

	/** Pressure in bar at the outlet. */
	private double pressure() {
		return Math.abs(rpm()) * BAR_PER_RPM;
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (--cooldown <= 0) {
			cooldown = SEARCH_INTERVAL;
			search(level);

			if (level.getGameTime() % 40 < SEARCH_INTERVAL) {
				sync();
			}
		}

		double droplets = Math.abs(rpm()) / 1200 * MILLIBUCKETS_PER_REVOLUTION * FluidConstants.BUCKET / 1000
				* ServerConfig.get().get(ServerConfig.Option.FLUID_FLOW) * limit / 100 + unusedDroplets;
		long whole = (long) droplets;
		unusedDroplets = Math.min(1, droplets - whole);

		if (whole <= 0 || outlet.ends().isEmpty()) {
			flow = 0;
			return;
		}

		long moved = pump(level, whole);
		// Smoothed for the display, because machines often take liquid in gulps.
		flow = moved == 0 ? flow < 1 ? 0 : flow * 0.8 : flow + (moved * 20.0 / FluidConstants.BUCKET * 1000 - flow) * 0.2;

		if (moved > 0 && level.getGameTime() % 10 == 0) {
			report(level, inlet.pipes());
			report(level, outlet.pipes());
		}
	}

	private void report(ServerLevel level, List<PipeSearch.Pipe<BlockPos>> pipes) {
		for (PipeSearch.Pipe<BlockPos> pipe : pipes) {
			if (level.getBlockEntity(pipe.pos()) instanceof PipeBlockEntity entity && entity.allows(liquid)) {
				entity.report(liquid, pipe.pressure(), level.getGameTime());
			}
		}
	}

	private void search(ServerLevel level) {
		Direction front = PumpBlock.flow(getBlockState());
		inlet = search(level, front.getOpposite(), SUCTION, -1);
		outlet = search(level, front, pressure(), 1);
	}

	private PipeSearch.Result<BlockPos> search(ServerLevel level, Direction side, double pressure, int downhill) {
		PipeSearch<BlockPos> search = new PipeSearch<>(pos -> exits(level, pos),
				pos -> level.getBlockState(pos).getBlock() instanceof PipeBlock && level.getBlockState(pos).getValue(PipeBlock.OPEN),
				pos -> !(level.getBlockState(pos).getBlock() instanceof PipeBlock), MAX_PIPES);
		return search.run(worldPosition, new PipeSearch.Step<>(worldPosition.relative(side), side.getStepY()), pressure, downhill);
	}

	/** The blocks to which the arms of a pipe lead. */
	private static List<PipeSearch.Step<BlockPos>> exits(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		List<PipeSearch.Step<BlockPos>> result = new ArrayList<>();

		for (Map.Entry<Direction, BooleanProperty> arm : PowerCableBlock.ARMS.entrySet()) {
			if (state.getValue(arm.getValue())) {
				result.add(new PipeSearch.Step<>(pos.relative(arm.getKey()), arm.getKey().getStepY()));
			}
		}

		return result;
	}

	private static @Nullable Storage<FluidVariant> storage(ServerLevel level, PipeSearch.End<BlockPos> end) {
		BlockPos way = end.from().subtract(end.pos());
		Direction side = Direction.getNearest(way.getX(), way.getY(), way.getZ(), Direction.UP);
		return FluidStorage.SIDED.find(level, end.pos(), side);
	}

	/** Moves up to the given amount in this tick and returns how much it was. */
	private long pump(ServerLevel level, long droplets) {
		long moved = 0;

		for (PipeSearch.End<BlockPos> source : inlet.ends()) {
			if (moved >= droplets) {
				break;
			}

			Storage<FluidVariant> storage = storage(level, source);

			if (storage != null) {
				FluidVariant found = StorageUtil.findExtractableResource(storage, candidate -> canPass(level, inlet, source, candidate), null);

				if (found != null) {
					moved += distribute(level, found, storage, droplets - moved);
				}
			}
		}

		return moved > 0 ? moved : pumpFromWorld(level, droplets);
	}

	/** Whether all pipes on the way to an end let a liquid through. */
	private static boolean canPass(ServerLevel level, PipeSearch.Result<BlockPos> result, PipeSearch.End<BlockPos> end,
			FluidVariant candidate) {
		BlockPos at = end.from();

		// The list is ordered by distance, so walking it backwards follows the way back to the pump.
		for (int index = result.pipes().size() - 1; index >= 0; index--) {
			PipeSearch.Pipe<BlockPos> pipe = result.pipes().get(index);

			if (pipe.pos().equals(at)) {
				if (!(level.getBlockEntity(at) instanceof PipeBlockEntity entity) || !entity.allows(candidate)) {
					return false;
				}

				at = pipe.previous();
			}
		}

		return true;
	}

	/** Shares liquid between everything in front of the pump. Closer and lower tanks have more pressure and get more. */
	private long distribute(ServerLevel level, FluidVariant found, @Nullable Storage<FluidVariant> source, long droplets) {
		record Taker(Storage<FluidVariant> storage, double pressure) {
		}

		List<Taker> takers = new ArrayList<>();
		double total = 0;

		for (PipeSearch.End<BlockPos> end : outlet.ends()) {
			Storage<FluidVariant> storage = storage(level, end);

			if (storage != null && storage.supportsInsertion() && canPass(level, outlet, end, found)
					&& StorageUtil.simulateInsert(storage, found, droplets, null) > 0) {
				takers.add(new Taker(storage, end.pressure()));
				total += end.pressure();
			}
		}

		long moved = 0;

		for (Taker taker : takers) {
			long share = Math.min(droplets - moved, Math.max(1, (long) Math.ceil(droplets * taker.pressure() / total)));

			try (Transaction transaction = Transaction.openOuter()) {
				long available = source == null ? share : StorageUtil.simulateExtract(source, found, share, transaction);
				long inserted = available <= 0 ? 0 : taker.storage().insert(found, available, transaction);

				if (inserted > 0 && (source == null || source.extract(found, inserted, transaction) == inserted)) {
					transaction.commit();
					moved += inserted;
				}
			}
		}

		if (moved > 0) {
			liquid = found;
		}

		return moved;
	}

	/** Takes water or lava directly out of the world when the pump or an open pipe touches a source block. */
	private long pumpFromWorld(ServerLevel level, long droplets) {
		for (PipeSearch.End<BlockPos> end : inlet.ends()) {
			long moved = pumpFromSource(level, end.pos(), droplets);

			if (moved > 0) {
				return moved;
			}
		}

		for (PipeSearch.Pipe<BlockPos> pipe : inlet.pipes()) {
			// The open end of a pipe: exactly one arm, and liquid on the opposite side or below.
			for (Direction side : Direction.values()) {
				if (level.getFluidState(pipe.pos().relative(side)).isSource()) {
					long moved = pumpFromSource(level, pipe.pos().relative(side), droplets);

					if (moved > 0) {
						return moved;
					}
				}
			}
		}

		return 0;
	}

	private long pumpFromSource(ServerLevel level, BlockPos pos, long droplets) {
		FluidState state = level.getFluidState(pos);

		if (!state.isSource()) {
			return 0;
		}

		if (state.getType() == Fluids.WATER) {
			int water = 0;

			for (Direction side : Direction.Plane.HORIZONTAL) {
				water += level.getFluidState(pos.relative(side)).isSource() ? 1 : 0;
			}

			if (water >= LAKE) {
				return distribute(level, FluidVariant.of(Fluids.WATER), null, droplets);
			}
		}

		// Everything else is taken up one whole block at a time, as with a bucket.
		FluidVariant found = FluidVariant.of(state.getType());
		boolean room = outlet.ends().stream().map(end -> storage(level, end)).anyMatch(storage -> storage != null
				&& StorageUtil.simulateInsert(storage, found, FluidConstants.BUCKET, null) == FluidConstants.BUCKET);

		if (!room || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
			return 0;
		}

		long moved = distribute(level, found, null, FluidConstants.BUCKET);

		if (moved > 0) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}

		return moved;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		if (liquid.isBlank() || flow < 1) {
			lines.accept("no_flow", "");
		} else {
			lines.accept("flow", FluidVariantAttributes.getName(liquid).getString());
			lines.accept("flow_rate", String.format(Locale.ROOT, "%.0f", flow));
		}

		lines.accept("pressure", String.format(Locale.ROOT, "%.1f", pressure()));

		if (limit < 100) {
			lines.accept("flow_limit", Integer.toString(limit));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("Liquid", FluidVariant.CODEC, liquid);
		output.putDouble("Flow", flow);
		output.putInt("Limit", limit);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		liquid = input.read("Liquid", FluidVariant.CODEC).orElse(FluidVariant.blank());
		flow = input.getDoubleOr("Flow", 0);
		limit = input.getIntOr("Limit", 100);
	}
}

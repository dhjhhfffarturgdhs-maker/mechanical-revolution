package dev.mechanicalrevolution.blockentity.electric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.block.electric.InsulatorBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.power.WireCurve;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModItems;

/** Knows to which other insulators its wires lead. Both ends always know each other. */
public class InsulatorBlockEntity extends SyncedBlockEntity implements ServerTicking, Inspectable {
	public static final int MOST_WIRES = 6;
	private static final int CHECK_INTERVAL = 40;
	/** Distance between the middle of the block and the place where wires are fastened. */
	private static final double HEAD = 0.27;

	private final List<BlockPos> wires = new ArrayList<>();

	public InsulatorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.INSULATOR, pos, state);
	}

	/** Places of the insulators at the other ends. */
	public List<BlockPos> wires() {
		return Collections.unmodifiableList(wires);
	}

	/** Where its wires begin, measured from the corner of the block. */
	public Vec3 head() {
		return head(getBlockState());
	}

	private static Vec3 head(BlockState state) {
		Direction facing = state.getValue(InsulatorBlock.FACING);
		return new Vec3(0.5 + HEAD * facing.getStepX(), 0.5 + HEAD * facing.getStepY(), 0.5 + HEAD * facing.getStepZ());
	}

	/** The way of a wire from its beginning here to its end at another insulator, or as if it stood upright if that one is too far away. */
	public WireCurve curve(BlockPos other) {
		Vec3 start = head();
		Vec3 end = level != null && level.isLoaded(other) && level.getBlockEntity(other) instanceof InsulatorBlockEntity insulator ? insulator.head()
				: new Vec3(0.5, 0.5 + HEAD, 0.5);
		BlockPos way = other.subtract(worldPosition);
		return new WireCurve(way.getX() + end.x - start.x, way.getY() + end.y - start.y, way.getZ() + end.z - start.z);
	}

	/** Why a wire cannot be hung up, or that everything is fine. */
	public enum Result {
		DONE, SAME, TWICE, FULL, TOO_FAR, NOT_ENOUGH
	}

	/**
	 * Hangs up a wire.
	 *
	 * @param pieces how many pieces of wire there are
	 */
	public static Result connect(InsulatorBlockEntity first, InsulatorBlockEntity second, int pieces) {
		double distance = Math.sqrt(first.worldPosition.distSqr(second.worldPosition));

		if (first == second) {
			return Result.SAME;
		} else if (first.wires.contains(second.worldPosition)) {
			return Result.TWICE;
		} else if (distance > WireCurve.LONGEST) {
			return Result.TOO_FAR;
		} else if (first.wires.size() >= MOST_WIRES || second.wires.size() >= MOST_WIRES) {
			return Result.FULL;
		} else if (pieces < WireCurve.cost(distance)) {
			return Result.NOT_ENOUGH;
		}

		first.wires.add(second.worldPosition);
		second.wires.add(first.worldPosition);
		first.sync();
		second.sync();
		return Result.DONE;
	}

	/** Takes all wires off at both ends and gives the wire back. */
	public void cutAll() {
		if (level == null || level.isClientSide()) {
			return;
		}

		for (BlockPos other : wires) {
			if (!isMissing(level, other)) {
				Block.popResource(level, worldPosition, new ItemStack(ModItems.COPPER_WIRE, WireCurve.cost(Math.sqrt(worldPosition.distSqr(other)))));
			}

			if (level.isLoaded(other) && level.getBlockEntity(other) instanceof InsulatorBlockEntity insulator) {
				insulator.wires.remove(worldPosition);
				insulator.sync();
			}
		}

		wires.clear();
		sync();
	}

	/** Whether the other end of a wire is certainly not there any more. */
	private boolean isMissing(Level level, BlockPos other) {
		return level.isLoaded(other) && !(level.getBlockEntity(other) instanceof InsulatorBlockEntity insulator
				&& insulator.wires.contains(worldPosition));
	}

	/** Forgets wires whose other end has disappeared without saying goodbye, for example with a structure that drove away. */
	@Override
	public void serverTick(ServerLevel server) {
		if ((server.getGameTime() + worldPosition.asLong()) % CHECK_INTERVAL == 0 && wires.removeIf(other -> isMissing(server, other))) {
			sync();
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		cutAll();
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("wires", wires.size() + " / " + MOST_WIRES);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("Wires", BlockPos.CODEC.listOf(), wires);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		wires.clear();
		input.read("Wires", BlockPos.CODEC.listOf()).ifPresent(wires::addAll);
	}
}

package dev.mechanicalrevolution.blockentity.motion;

import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.entity.ContraptionEntity;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.StructureAssembler;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Base of everything that moves blocks. At rest the moved blocks are ordinary blocks; they only become a moving structure
 * while there is something to do.
 */
public abstract class MoverBlockEntity extends KineticBlockEntity
		implements ServerTicking, ClientTicking, RedstoneListener, Inspectable {
	private static final int RETRY = 20;
	private static final int MISSING = 100;
	private static final int CORRECTION_TICKS = 10;

	private @Nullable ContraptionEntity contraption;
	private @Nullable UUID contraptionId;
	private int entityId = -1;
	private int movedBlocks;
	private final MechanicalLoad load = speed -> isMoving() ? 5 + torquePerBlock() * movedBlocks : 1;
	private int missing;
	private int cooldown;
	private int mode;
	private boolean powered;
	private String problem = "";
	/** Way or angle the structure has covered. */
	protected double position;
	private double previousPosition;
	/** Change of the position in the last tick. */
	private double speed;
	private double sentSpeed;
	/** Players spread the difference to the server over a few ticks. */
	private double correction;

	protected MoverBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return load;
	}

	protected abstract double torquePerBlock();

	/** Place of the first block when the structure is put back onto the grid. */
	protected abstract BlockPos origin();

	/** Where the structure is at a certain position. */
	protected abstract MovingFrame frame(double at);

	/** Axis around which the structure turns. */
	protected abstract Direction.Axis turningAxis();

	/** Whether the structure has to start moving. */
	protected abstract boolean wantsToStart(ServerLevel level);

	/** Next position of a moving structure. Calls {@link #settle} when it has arrived. */
	protected abstract double nextPosition(ServerLevel level, ContraptionEntity moving);

	protected Direction front() {
		return getBlockState().getValue(FacingKineticBlock.FACING);
	}

	public boolean isMoving() {
		return contraption != null || entityId >= 0;
	}

	protected boolean isPowered() {
		return powered;
	}

	/** 0 follows the direction of the shaft, 1 follows the redstone signal. */
	public int mode() {
		return mode;
	}

	public void switchMode() {
		mode = 1 - mode;
		sync();
	}

	/** Position for drawing between two ticks. */
	public double position(float partialTick) {
		return previousPosition + (position - previousPosition) * partialTick;
	}

	@Override
	public void onRedstone(boolean signal) {
		if (powered != signal) {
			powered = signal;
			sync();
		}
	}

	@Override
	public void serverTick(ServerLevel level) {
		previousPosition = position;

		if (contraption == null && contraptionId != null) {
			findContraption(level);
			return;
		}

		if (contraption != null && contraption.isRemoved()) {
			forget();
		}

		if (contraption == null) {
			if (--cooldown <= 0 && wantsToStart(level)) {
				cooldown = RETRY;
				start(level);
			}

			return;
		}

		ContraptionEntity moving = contraption;

		if (moving.work(level)) {
			speed = 0; // Something is in front of a drill.
		} else {
			double next = nextPosition(level, moving);
			speed = next - position;
			position = next;
		}

		if (contraption != null) {
			moving.advance(frame(position), position);
		}

		if (Math.abs(speed - sentSpeed) > 0.04 * Math.abs(sentSpeed) + 1.0e-4 || level.getGameTime() % 20 == 0) {
			sentSpeed = speed;
			sync();
		}
	}

	private void findContraption(ServerLevel level) {
		if (level.getEntity(contraptionId) instanceof ContraptionEntity found) {
			contraption = found;
			missing = 0;
			sync();
		} else if (++missing > MISSING) {
			forget();
		}
	}

	private void start(ServerLevel level) {
		int limit = (int) ServerConfig.get().get(ServerConfig.Option.MAX_CONTRAPTION_BLOCKS);
		StructureAssembler.Outcome outcome = StructureAssembler.collect(level, origin(), worldPosition, limit);
		String before = problem;
		problem = outcome.problem() == null ? "" : outcome.problem();

		if (outcome.structure() == null) {
			if (!before.equals(problem)) {
				sync();
			}

			return;
		}

		contraption = ContraptionEntity.create(level, outcome.structure(), origin(), turningAxis());
		contraptionId = contraption.getUUID();
		movedBlocks = outcome.structure().size();
		started();
		contraption.place(frame(position));
		WorldEffects.sound(level, worldPosition, ModSounds.CLUNK, 0.7, 0.7);
		sync();
	}

	/** Called right after the blocks have left the grid. */
	protected void started() {
	}

	/** Puts the structure back onto the grid. */
	protected void settle(ServerLevel level, BlockPos place, int quarters) {
		if (contraption != null) {
			// The last step takes everybody along. Without it they would be stuck in the blocks.
			contraption.advance(frame(position), position);
			contraption.settle(place, quarters);
			WorldEffects.sound(level, worldPosition, ModSounds.CLUNK, 0.7, 0.9);
		}

		forget();
	}

	private void forget() {
		contraption = null;
		contraptionId = null;
		movedBlocks = 0;
		speed = 0;
		cooldown = 5;
		sync();
	}

	@Override
	public void clientTick() {
		previousPosition = position;
		double part = Math.abs(correction) < 1.0e-5 ? correction : correction / CORRECTION_TICKS;
		correction -= part;
		position += speed + part;

		if (level != null && entityId >= 0 && level.getEntity(entityId) instanceof ContraptionEntity moving) {
			moving.advance(frame(position), position);
		}
	}

	/** Without its mover the structure becomes blocks again. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);

		if (contraption != null && level instanceof ServerLevel) {
			contraption.settle(origin(), (int) Math.round(turnedAngle() / (Math.PI / 2)));
			contraption = null;
		}
	}

	/** Angle by which the structure has been turned, 0 for movers that only push. */
	protected double turnedAngle() {
		return 0.0;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept(mode == 0 ? "mover_by_shaft" : "mover_by_signal", "");

		if (isMoving()) {
			lines.accept("moved_blocks", String.valueOf(movedBlocks));
		} else if (!problem.isEmpty()) {
			lines.accept("mover_problem_" + problem, "");
		}
	}

	protected static String format(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("Contraption", UUIDUtil.CODEC, contraptionId);
		output.putDouble("Position", position);
		output.putDouble("Speed", speed);
		output.putInt("Mode", mode);
		output.putBoolean("Powered", powered);
		output.putInt("MovedBlocks", movedBlocks);
		output.putString("Problem", problem);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		double loaded = input.getDoubleOr("Position", 0);
		speed = input.getDoubleOr("Speed", 0);
		mode = input.getIntOr("Mode", 0);
		powered = input.getBooleanOr("Powered", false);
		movedBlocks = input.getIntOr("MovedBlocks", 0);
		problem = input.getStringOr("Problem", "");
		contraptionId = input.read("Contraption", UUIDUtil.CODEC).orElse(null);
		int before = entityId;
		entityId = input.getIntOr("EntityId", -1);

		if (level != null && level.isClientSide() && before == entityId && entityId >= 0 && Math.abs(loaded - position) < 0.5) {
			correction = loaded - position;
		} else {
			position = loaded;
			previousPosition = loaded;
			correction = 0;
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = super.getUpdateTag(registries);
		tag.putInt("EntityId", contraption == null ? -1 : contraption.getId());
		return tag;
	}
}

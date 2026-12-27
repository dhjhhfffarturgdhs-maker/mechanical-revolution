package dev.mechanicalrevolution.blockentity.motion;

import java.util.function.BiConsumer;

import com.mojang.serialization.Codec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.entity.ContraptionEntity;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.motion.LinearTravel;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureAssembler;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModBlocks;

/**
 * Pushes a structure along a straight line. The actuator does so with a rod in any direction, the winch lowers and lifts a
 * platform on a rope. The position is the distance between the mover and the structure in blocks.
 */
public class LinearMoverBlockEntity extends MoverBlockEntity implements Adjustable {
	/** Way in blocks for one radian of the shaft. */
	private static final double PITCH = 0.15;

	private final LinearTravel travel;
	/** Height of the floor to which the winch was called before it knew the size of its platform. */
	private @Nullable Integer calledFloor;
	/** What shaft or signal asked for when the winch reached the floor it was called to. It stays there until they change their mind. */
	private int ignoredWish;

	public LinearMoverBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LINEAR_MOVER, pos, state);
		travel = new LinearTravel(isWinch() ? 32 : 8);
	}

	public boolean isWinch() {
		return getBlockState().is(ModBlocks.WINCH);
	}

	@Override
	protected Direction front() {
		return isWinch() ? Direction.DOWN : super.front();
	}

	/** Direction in which the structure is pushed. */
	public Direction way() {
		return front();
	}

	@Override
	protected double torquePerBlock() {
		return 0.9;
	}

	private BlockPos originAt(int cell) {
		return worldPosition.relative(front(), cell + 1);
	}

	@Override
	protected BlockPos origin() {
		return originAt((int) Math.round(position));
	}

	@Override
	protected Direction.Axis turningAxis() {
		return Direction.Axis.Y;
	}

	@Override
	protected MovingFrame frame(double at) {
		Direction way = front();
		MovingFrame start = ContraptionEntity.frameAt(originAt(0), Rotation.IDENTITY);
		return new MovingFrame(start.pivot(), start.position().plus(new Vector3(way.getStepX(), way.getStepY(), way.getStepZ()), at), Rotation.IDENTITY);
	}

	/** Available speed in blocks per tick. */
	private double drive() {
		return Math.abs(omega()) * RotationUnits.TICK_SECONDS * PITCH;
	}

	/** Direction that shaft or signal ask for. */
	private int wish() {
		return mode() == 0 ? (int) Math.signum(omega()) : isPowered() ? 1 : -1;
	}

	/** Whether the platform waits at a floor. */
	private boolean isWaiting() {
		int wish = wish();

		if (wish != 0 && wish != ignoredWish) {
			ignoredWish = 0;
		}

		return ignoredWish != 0;
	}

	/** Calls the platform of a winch to a floor. */
	public void call(int floor) {
		if (isWinch()) {
			calledFloor = floor;
			setChanged();
		}
	}

	@Override
	protected boolean wantsToStart(ServerLevel level) {
		if (isWinch()) {
			findPlatform(level);
		}

		travel.setPosition(position);
		return calledFloor != null ? drive() > 1.0e-4 : !isWaiting() && travel.wantsToMove(drive(), wish());
	}

	/** Whatever hangs first below a resting winch is its platform. */
	private void findPlatform(ServerLevel level) {
		int place = 0;

		while (place <= travel.range() && level.getBlockState(originAt(place)).isAir()) {
			place++;
		}

		if (place <= travel.range() && place != Math.round(position)) {
			position = place;
			sync();
		}
	}

	@Override
	protected double nextPosition(ServerLevel level, ContraptionEntity moving) {
		MovingStructure structure = moving.structure();
		travel.setPosition(position);

		if (calledFloor != null) {
			// The lowest layer of the platform has to end up level with the floor, one block below the caller.
			travel.setTarget(worldPosition.getY() - calledFloor + structure.min().getY());
			calledFloor = null;
		}

		Direction front = front();
		boolean isCalled = !Double.isNaN(travel.target());

		if (travel.advance(drive(), wish(), (place, direction) -> StructureAssembler.canAdvance(level, structure, originAt(place),
				direction > 0 ? front : front.getOpposite()))) {
			position = travel.position();
			ignoredWish = isCalled ? wish() : 0;
			settle(level, origin(), 0);
		}

		return travel.position();
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return isWinch() ? 64 : 16;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return travel.range();
	}

	@Override
	public void setValue(int value) {
		travel.setRange(value);
		sync();
	}

	@Override
	public String valueName() {
		return "range";
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);
		lines.accept("mover_distance", format(position) + " / " + travel.range());
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Range", travel.range());
		output.putDouble("Target", travel.target());
		output.putInt("Direction", travel.direction());
		output.storeNullable("CalledFloor", Codec.INT, calledFloor);
		output.putInt("IgnoredWish", ignoredWish);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		travel.restore(position, input.getIntOr("Range", travel.range()), input.getDoubleOr("Target", Double.NaN),
				input.getIntOr("Direction", 1));
		calledFloor = input.read("CalledFloor", Codec.INT).orElse(null);
		ignoredWish = input.getIntOr("IgnoredWish", 0);
	}
}

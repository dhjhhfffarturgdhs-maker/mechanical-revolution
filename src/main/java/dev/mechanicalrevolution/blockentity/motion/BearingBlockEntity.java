package dev.mechanicalrevolution.blockentity.motion;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.entity.ContraptionEntity;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/**
 * Turns the structure in front of it. Following the shaft it turns without end, for example a carousel or a crane;
 * following a signal it works as a hinge that opens by a quarter turn, for example a gate or a drawbridge.
 */
public class BearingBlockEntity extends MoverBlockEntity implements Usable {
	private static final double GEAR_RATIO = 0.25;
	private static final double QUARTER = Math.PI / 2;
	private static final double SLOWEST = 0.01;

	private boolean active;
	/** Whether the hinge is open. */
	private boolean open;

	public BearingBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ROTARY_BEARING, pos, state);
	}

	@Override
	protected double torquePerBlock() {
		return 0.4;
	}

	@Override
	protected BlockPos origin() {
		return worldPosition.relative(front());
	}

	@Override
	protected Direction.Axis turningAxis() {
		return front().getAxis();
	}

	@Override
	protected MovingFrame frame(double angle) {
		return ContraptionEntity.frameAt(origin(), ContraptionEntity.turned(turningAxis(), angle));
	}

	@Override
	protected double turnedAngle() {
		return position;
	}

	private boolean isHinge() {
		return mode() == 1;
	}

	/** Turn per tick in radians. */
	private double turn() {
		return omega() * RotationUnits.TICK_SECONDS * GEAR_RATIO;
	}

	@Override
	protected boolean wantsToStart(ServerLevel level) {
		return Math.abs(turn()) > 1.0e-4 && (isHinge() ? isPowered() != open : active);
	}

	@Override
	protected void started() {
		position = 0;
	}

	@Override
	protected double nextPosition(ServerLevel level, ContraptionEntity moving) {
		if (!isHinge() && active) {
			return position + turn();
		}

		// A hinge moves to its goal, a bearing that was switched off to the nearest place where it fits the grid.
		double goal = isHinge() ? ((isPowered() ? 1 : 0) - (open ? 1 : 0)) * QUARTER : Math.round(position / QUARTER) * QUARTER;
		double step = Math.max(SLOWEST, Math.abs(turn()));

		if (Math.abs(goal - position) > step) {
			// Without rotation a gate stays where it is.
			return isHinge() && turn() == 0 ? position : position + Math.copySign(step, goal - position);
		}

		int quarters = (int) Math.round(goal / QUARTER);
		position = goal;
		open = isHinge() && quarters != 0 ? !open : open;
		settle(level, origin(), quarters);
		position = 0;
		return 0;
	}

	/** Lets a bearing go or stop. */
	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (isHinge()) {
			return InteractionResult.PASS;
		}

		if (level != null && !level.isClientSide()) {
			active = !active;
			sync();
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);

		if (!isHinge()) {
			lines.accept(active ? "bearing_active" : "bearing_inactive", "");
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("Active", active);
		output.putBoolean("Open", open);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		active = input.getBooleanOr("Active", false);
		open = input.getBooleanOr("Open", false);
	}
}

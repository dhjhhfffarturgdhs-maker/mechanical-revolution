package dev.mechanicalrevolution.blockentity.logistics;

import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.entity.FrameEntity;
import dev.mechanicalrevolution.entity.SeatEntity;
import dev.mechanicalrevolution.logistics.Trajectory;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.registry.Deed;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Winds up a spring with its shaft and throws whatever lies on its plate over the chosen distance. A redstone signal holds
 * it back.
 */
public class CatapultBlockEntity extends KineticBlockEntity
		implements ServerTicking, ClientTicking, Adjustable, RedstoneListener, Inspectable {
	/** Turns of the shaft that are needed to wind it up for one block of distance. */
	private static final double TURNS_PER_BLOCK = 0.15;
	private static final double TORQUE = 40;
	/** Time something may lie on the plate before it is thrown, so that a whole stack comes along. */
	private static final int PATIENCE = 6;

	private final MechanicalLoad load = speed -> isWound() ? 1 : TORQUE;
	private int distance = 8;
	private double wound;
	private boolean held;
	private int waited;
	private int thrown;

	// Picture
	private float arm;
	private float previousArm;
	private int seenThrows = -1;

	public CatapultBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CATAPULT, pos, state);
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return load;
	}

	private boolean isWound() {
		return wound >= 1;
	}

	@Override
	public void onRedstone(boolean powered) {
		held = powered;
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (!isWound()) {
			wound = Math.min(1, wound + Math.abs(rpm()) / 1200 / (TURNS_PER_BLOCK * distance));

			if (isWound()) {
				sync();
			}

			return;
		}

		List<Entity> load = level.getEntitiesOfClass(Entity.class, new AABB(worldPosition.above()).setMaxY(worldPosition.getY() + 1.5),
				entity -> entity.isAlive() && !entity.isPassenger() && !(entity instanceof FrameEntity) && !(entity instanceof SeatEntity) && !entity.isSpectator());
		waited = load.isEmpty() || held ? 0 : waited + 1;

		if (waited < PATIENCE) {
			return;
		}

		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);

		for (Entity entity : load) {
			// Living things fly flatter, because they get hurt when they fall from high up.
			Trajectory.Throw flight = entity instanceof ItemEntity ? Trajectory.ITEM.to(distance, 16 + distance / 2)
					: (entity instanceof Player ? Trajectory.PLAYER : Trajectory.CREATURE).to(distance, 12 + distance * 3 / 10);
			entity.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5);
			entity.setDeltaMovement(front.getStepX() * flight.forward(), flight.up(), front.getStepZ() * flight.forward());
			entity.hurtMarked = true;
			entity.setOnGround(false);

			if (entity instanceof ServerPlayer player) {
				Deed.CATAPULT.award(player);
			}
		}

		wound = 0;
		waited = 0;
		thrown++;
		WorldEffects.sound(level, worldPosition, ModSounds.CLUNK, 0.8, 0.6);
		sync();
	}

	/** Lets the arm snap up after every throw and sink back slowly. */
	@Override
	public void clientTick() {
		previousArm = arm;

		if (seenThrows >= 0 && seenThrows != thrown) {
			arm = 1;
		} else {
			arm = Math.max(0, arm - 0.06F);
		}

		seenThrows = thrown;
	}

	/** Position of the arm from 0, lying flat, to 1. */
	public float arm(float partialTick) {
		return Mth.lerp(partialTick, previousArm, arm);
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept(isWound() ? "catapult_ready" : "catapult_winding", "");
	}

	@Override
	public int minValue() {
		return 3;
	}

	@Override
	public int maxValue() {
		return 40;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return distance;
	}

	@Override
	public void setValue(int value) {
		distance = value;
		wound = 0;
		sync();
	}

	@Override
	public String valueName() {
		return "distance";
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Distance", distance);
		output.putDouble("Wound", wound);
		output.putInt("Thrown", thrown);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		distance = input.getIntOr("Distance", 8);
		wound = input.getDoubleOr("Wound", 0);
		thrown = input.getIntOr("Thrown", 0);
	}
}

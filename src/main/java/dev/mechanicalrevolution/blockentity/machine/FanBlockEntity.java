package dev.mechanicalrevolution.blockentity.machine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Moves air. Turned forwards it blows, turned backwards it sucks, and faster means further. */
public class FanBlockEntity extends MachineBlockEntity implements ClientTicking {
	private static final double MAX_RANGE = 16;
	private static final double FULL_RPM = 256;
	private static final double MAX_PUSH = 0.9;

	private double shownRpm;

	public FanBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FAN, pos, state, MachineKind.FAN);
	}

	/** Air resists with the square of the speed. */
	@Override
	protected double workingTorque() {
		double share = Math.min(4.0, Math.abs(rpm()) / 64);
		return kind().torque() * share * share;
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		double rpm = rpm();

		if (Math.abs(rpm - shownRpm) > 0.05 * Math.abs(shownRpm) + 1) {
			shownRpm = rpm;
			sync();
		}

		if (rate <= 0) {
			return true; // The blades always meet air, so even a slow start needs torque.
		}

		AABB stream = stream(level);

		if (stream != null) {
			for (Entity entity : level.getEntitiesOfClass(Entity.class, stream, entity -> !(entity instanceof Player))) {
				push(entity);
			}
		}

		return true;
	}

	/** Players are moved by their own computer, otherwise they would jerk back and forth. */
	@Override
	public void clientTick() {
		if (level == null || Math.abs(shownRpm) < 8) {
			return;
		}

		AABB stream = stream(level);

		if (stream == null) {
			return;
		}

		for (Player player : level.getEntitiesOfClass(Player.class, stream, Player::isLocalPlayer)) {
			if (!player.getAbilities().flying) {
				push(player);
			}
		}

		RandomSource random = level.getRandom();
		Vec3 wind = wind();

		if (random.nextFloat() < 0.6F) {
			level.addParticle(ParticleTypes.CLOUD, stream.minX + random.nextDouble() * stream.getXsize(),
					stream.minY + random.nextDouble() * stream.getYsize(), stream.minZ + random.nextDouble() * stream.getZsize(),
					wind.x * 0.5, wind.y * 0.5, wind.z * 0.5);
		}
	}

	private Vec3 wind() {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		double push = Math.clamp(shownRpm / FULL_RPM, -1.0, 1.0) * MAX_PUSH;
		return new Vec3(front.getStepX() * push, front.getStepY() * push, front.getStepZ() * push);
	}

	/** The space the wind reaches: up to the first solid block. */
	private @Nullable AABB stream(Level level) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		int range = (int) Math.ceil(Math.min(1.0, Math.abs(shownRpm) / FULL_RPM) * MAX_RANGE);
		int open = 0;

		while (open < range && !level.getBlockState(worldPosition.relative(front, open + 1))
				.isFaceSturdy(level, worldPosition.relative(front, open + 1), front.getOpposite())) {
			open++;
		}

		return open == 0 ? null : new AABB(worldPosition.relative(front)).minmax(new AABB(worldPosition.relative(front, open)));
	}

	private void push(Entity entity) {
		Vec3 wind = wind();
		Vec3 motion = entity.getDeltaMovement();
		// Accelerates towards the speed of the air instead of adding up without end.
		Vec3 changed = new Vec3(motion.x + (wind.x - motion.x) * (wind.x == 0 ? 0 : 0.12),
				motion.y + (wind.y - motion.y) * (wind.y == 0 ? 0 : 0.2), motion.z + (wind.z - motion.z) * (wind.z == 0 ? 0 : 0.12));
		entity.setDeltaMovement(changed);

		if (wind.y > 0) {
			entity.resetFallDistance();
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putDouble("Rpm", shownRpm);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		shownRpm = input.getDoubleOr("Rpm", 0);
	}
}

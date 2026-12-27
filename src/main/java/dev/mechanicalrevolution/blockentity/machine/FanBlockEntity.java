package dev.mechanicalrevolution.blockentity.machine;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.blockentity.logistics.ConveyorBlockEntity;
import dev.mechanicalrevolution.logistics.CargoLine;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/**
 * Moves air. Turned forwards it blows, turned backwards it sucks, and faster means further. Wind that has passed water washes
 * the items behind it, wind from lava smelts them and wind from a fire smokes them.
 */
public class FanBlockEntity extends MachineBlockEntity implements ClientTicking {
	private static final double MAX_RANGE = 16;
	private static final double FULL_RPM = 256;
	private static final double MAX_PUSH = 0.9;
	/** Ticks at 64 RPM until a single item has been treated. */
	private static final double TREATMENT = 60;
	private static final double TREATMENT_PER_ITEM = 1.5;

	/** How far the treatment of an item in the wind has come. */
	private static final class Treated {
		private double done;
		private long seen;
	}

	/** Items on the ground and on belts that are being treated. */
	private final Map<Object, Treated> treated = new HashMap<>();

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
		if (rate <= 0) {
			return true; // The blades always meet air, so even a slow start needs torque.
		}

		AABB stream = stream(level);

		if (stream != null) {
			for (Entity entity : level.getEntitiesOfClass(Entity.class, stream, entity -> !(entity instanceof Player))) {
				push(entity);
			}

			treat(level, stream, rate);
		}

		return true;
	}

	/** Distance to the first water, fire or lava in the wind. Zero if nothing could lie behind it or there is none. */
	private int source(Level level, int reach) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		int source = 1;

		while (source <= reach && AirTreatment.of(level, worldPosition.relative(front, source)) == AirTreatment.NONE) {
			source++;
		}

		return rpm() < 0 || source >= reach ? 0 : source;
	}

	private AirTreatment treatment(Level level, int source) {
		return source == 0 ? AirTreatment.NONE : AirTreatment.of(level, worldPosition.relative(getBlockState().getValue(FacingKineticBlock.FACING), source));
	}

	/** How many blocks the wind passes, for the window of the fan. */
	public int reach() {
		return level == null ? 0 : reach(level);
	}

	/** What the wind does with items: plain, washing, smoking or smelting. */
	public String treatment() {
		return (level == null ? AirTreatment.NONE : treatment(level, source(level, reach(level)))).key();
	}

	/** Treats everything behind the first water, fire or lava in the wind. */
	private void treat(ServerLevel level, AABB stream, double rate) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		int reach = reach(level);
		int source = source(level, reach);

		if (source == 0) {
			treated.clear();
			return;
		}

		AirTreatment treatment = treatment(level, source);
		AABB behind = new AABB(worldPosition.relative(front, source + 1)).minmax(new AABB(worldPosition.relative(front, reach)));

		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, behind, ItemEntity::isAlive)) {
			List<ItemStack> results = finish(level, treatment, item, item.getItem(), rate, item.blockPosition());

			if (!results.isEmpty()) {
				item.setItem(results.getFirst());
				results.stream().skip(1).forEach(extra -> drop(level, item.position(), extra));
			}
		}

		for (int step = source + 1; step <= reach; step++) {
			if (level.getBlockEntity(worldPosition.relative(front, step)) instanceof ConveyorBlockEntity belt) {
				for (CargoLine.Cargo<ItemStack> cargo : List.copyOf(belt.line().cargo())) {
					List<ItemStack> results = finish(level, treatment, cargo, cargo.load(), rate, belt.getBlockPos());

					if (!results.isEmpty()) {
						belt.exchange(cargo, results.getFirst());
						results.stream().skip(1).forEach(extra -> drop(level, belt.place(cargo.position(), 0).add(0, 0.2, 0), extra));
					}
				}
			}
		}

		treated.values().removeIf(state -> state.seen != level.getGameTime());
	}

	/** Treats an item for another tick and returns what it has become, or nothing as long as it is not ready. */
	private List<ItemStack> finish(ServerLevel level, AirTreatment treatment, Object item, ItemStack stack, double rate, BlockPos where) {
		Treated state = treated.computeIfAbsent(item, key -> new Treated());
		state.seen = level.getGameTime();
		state.done += rate;

		if (state.done < TREATMENT + TREATMENT_PER_ITEM * stack.getCount()) {
			if (level.getGameTime() % 10 == 0) {
				WorldEffects.burst(level, where, 0.4, treatment.particle, 2, 0.2, 0.1, 0.01);
			}

			return List.of();
		}

		state.done = 0;
		return treatment.apply(level, stack);
	}

	private static void drop(ServerLevel level, Vec3 at, ItemStack stack) {
		level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, stack));
	}

	/** Players are moved by their own computer, otherwise they would jerk back and forth. */
	@Override
	public void clientTick() {
		if (level == null || Math.abs(rpm()) < 8) {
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

		if (random.nextFloat() < 0.6F * ClientBridge.effects().particles()) {
			level.addParticle(windParticle(level), stream.minX + random.nextDouble() * stream.getXsize(),
					stream.minY + random.nextDouble() * stream.getYsize(), stream.minZ + random.nextDouble() * stream.getZsize(),
					wind.x * 0.5, wind.y * 0.5, wind.z * 0.5);
		}
	}

	private ParticleOptions windParticle(Level level) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		return rpm() < 0 ? ParticleTypes.CLOUD : AirTreatment.of(level, worldPosition.relative(front)).particle;
	}

	private Vec3 wind() {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		double push = Math.clamp(rpm() / FULL_RPM, -1.0, 1.0) * MAX_PUSH;
		return new Vec3(front.getStepX() * push, front.getStepY() * push, front.getStepZ() * push);
	}

	/** Number of blocks the wind passes before it meets something solid or runs out of strength. */
	private int reach(Level level) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		int range = (int) Math.ceil(Math.min(1.0, Math.abs(rpm()) / FULL_RPM) * MAX_RANGE);
		int open = 0;

		while (open < range && !level.getBlockState(worldPosition.relative(front, open + 1))
				.isFaceSturdy(level, worldPosition.relative(front, open + 1), front.getOpposite())) {
			open++;
		}

		return open;
	}

	/** The space the wind reaches. */
	private @Nullable AABB stream(Level level) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		int open = reach(level);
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
}

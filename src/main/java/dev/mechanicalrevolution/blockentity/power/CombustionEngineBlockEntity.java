package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;

import dev.mechanicalrevolution.blockentity.FluidHolder;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.power.CombustionEngine;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/** Burns biofuel. Started by hand or by a redstone signal, held at its working speed by a governor. */
public class CombustionEngineBlockEntity extends KineticBlockEntity
		implements ServerTicking, Usable, RedstoneListener, Inspectable, FluidHolder {
	/** Energy in one bucket of biofuel in joules. */
	public static final double ENERGY_PER_BUCKET = 2.5e7;
	private static final CombustionEngine.Design DESIGN = new CombustionEngine.Design(320, 600, 1800, 3000, 60_000, 900);
	private static final double RATED_RPM = 1600;
	private static final double GOVERNOR_BAND = 0.05;

	private final CombustionEngine engine = new CombustionEngine(DESIGN);
	private final SingleFluidStorage tank = new SingleFluidStorage() {
		@Override
		protected long getCapacity(FluidVariant variant) {
			return 4 * FluidConstants.BUCKET;
		}

		@Override
		protected boolean canInsert(FluidVariant variant) {
			return variant.isOf(ModFluids.BIOFUEL.source());
		}

		@Override
		protected void onFinalCommit() {
			setChanged();
		}
	};
	private final TorqueSource source = new Governor();
	private double unusedDroplets;
	private boolean powered;
	private String shownState = "OFF";

	/** Lets the engine give full torque below its working speed and closes the throttle just before reaching it. */
	private final class Governor implements TorqueSource {
		private double share(double omega) {
			double rpm = RotationUnits.radPerSecondToRpm(omega);
			return Math.clamp((RATED_RPM - rpm) / (GOVERNOR_BAND * RATED_RPM), 0.0, 1.0);
		}

		@Override
		public double torque(double omega) {
			if (engine.state() == CombustionEngine.State.STARTING) {
				return engine.torque(omega);
			}

			return engine.fullThrottleTorque(omega) * share(omega) * generation();
		}

		@Override
		public double maxTorque() {
			return engine.maxTorque() * generation();
		}

		@Override
		public int direction() {
			return engine.direction();
		}

		private double generation() {
			return ServerConfig.get().get(ServerConfig.Option.POWER_GENERATION);
		}
	}

	public CombustionEngineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.COMBUSTION_ENGINE, pos, state);
	}

	@Override
	public TorqueSource torqueSource() {
		return source;
	}

	@Override
	public SingleFluidStorage tank() {
		return tank;
	}

	@Override
	public void serverTick(ServerLevel level) {
		double omega = omega();
		boolean running = engine.state() == CombustionEngine.State.RUNNING;
		engine.setThrottle(running ? ((Governor) source).share(omega) : 0.0);
		double energyPerDroplet = ENERGY_PER_BUCKET / FluidConstants.BUCKET;
		double used = engine.step(0.05, omega, tank.amount * energyPerDroplet, 0.8)
				* ServerConfig.get().get(ServerConfig.Option.FUEL_CONSUMPTION);

		if (used > 0.0) {
			unusedDroplets += used / energyPerDroplet;
			long whole = Math.min(tank.amount, (long) unusedDroplets);
			tank.amount -= whole;
			unusedDroplets -= whole;

			if (tank.amount == 0) {
				tank.variant = FluidVariant.blank();
			}

			setChanged();
		}

		if (!shownState.equals(engine.state().name()) || level.getGameTime() % 40 == 0) {
			shownState = engine.state().name();
			sync();
		}

		if (running && level.getGameTime() % 5 == 0) {
			level.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
					worldPosition.getZ() + 0.5, 1, 0.05, 0.02, 0.05, 0.02);
			level.playSound(null, worldPosition, ModSounds.ENGINE, SoundSource.BLOCKS, 0.4F,
					(float) Math.clamp(0.6 + 0.5 * rpm() / RATED_RPM, 0.5, 1.4));
		}
	}

	private void toggle(boolean on) {
		if (on) {
			engine.start();
		} else {
			engine.stop();
		}
	}

	@Override
	public void onRedstone(boolean signal) {
		if (signal != powered) {
			powered = signal;
			toggle(signal);
		}
	}

	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		if (level != null && FluidStorageUtil.interactWithFluidStorage(tank, player, hand)) {
			sync();
			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (level != null && !level.isClientSide()) {
			toggle(engine.state() != CombustionEngine.State.RUNNING);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("engine_" + shownState.toLowerCase(Locale.ROOT), "");
		lines.accept("fuel", String.format(Locale.ROOT, "%.1f / 4", (double) tank.amount / FluidConstants.BUCKET));
		lines.accept("temperature", String.format(Locale.ROOT, "%.0f", engine.temperature()));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		tank.writeData(output.child("Tank"));
		output.putString("State", engine.state().name());
		output.putDouble("Temperature", engine.temperature());
		output.putDouble("Health", engine.health());
		output.putBoolean("Powered", powered);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		tank.readData(input.childOrEmpty("Tank"));
		shownState = input.getStringOr("State", "OFF");
		engine.restore(shownState.equals("RUNNING"), input.getDoubleOr("Temperature", 20), input.getDoubleOr("Health", 1));
		powered = input.getBooleanOr("Powered", false);
	}
}

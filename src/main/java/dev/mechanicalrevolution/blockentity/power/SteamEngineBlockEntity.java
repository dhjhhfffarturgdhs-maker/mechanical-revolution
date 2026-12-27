package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.power.GovernedSource;
import dev.mechanicalrevolution.power.SteamEngine;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/** Turns steam from a boiler next to it into rotation. A redstone signal reverses it. */
public class SteamEngineBlockEntity extends KineticBlockEntity implements ServerTicking, RedstoneListener, Inspectable {
	private static final double DISPLACEMENT = 0.02;
	private static final double RATED_RPM = 128;

	private final GovernedSource source = new GovernedSource();
	private boolean reversed;
	private double pressure = 1.0;
	private double turned;

	public SteamEngineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STEAM_ENGINE, pos, state);
	}

	@Override
	public TorqueSource torqueSource() {
		return source;
	}

	@Override
	public void serverTick(ServerLevel level) {
		SteamBoilerBlockEntity boiler = findBoiler(level);
		double before = pressure;
		pressure = boiler == null ? 1.0 : boiler.pressure();
		double torque = SteamEngine.torqueAt(pressure, DISPLACEMENT)
				* ServerConfig.get().get(ServerConfig.Option.POWER_GENERATION);
		source.set(RATED_RPM, torque, torque > 1.0 ? reversed ? -1 : 1 : 0);

		if (boiler != null && torque > 1.0) {
			double omega = omega();
			double effort = Math.abs(source.torque(omega)) / torque;
			boiler.drawSteam(DISPLACEMENT * Math.abs(omega) / (2 * Math.PI) * effort);
			puff(level, omega);
		}

		if (Math.abs(pressure - before) > 0.5) {
			sync();
		}
	}

	/** One puff of steam and one chuff for every half turn. */
	private void puff(ServerLevel level, double omega) {
		turned += Math.abs(omega) * 0.05;

		if (turned > Math.PI) {
			turned %= Math.PI;
			level.sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
					worldPosition.getZ() + 0.5, 2, 0.1, 0.05, 0.1, 0.03);

			if (level.getGameTime() % 4 == 0) {
				level.playSound(null, worldPosition, ModSounds.STEAM_ENGINE, SoundSource.BLOCKS, 0.35F, 1.0F);
			}
		}
	}

	private @Nullable SteamBoilerBlockEntity findBoiler(ServerLevel level) {
		for (Direction side : Direction.values()) {
			if (level.getBlockEntity(worldPosition.relative(side)) instanceof SteamBoilerBlockEntity boiler) {
				return boiler;
			}
		}

		return null;
	}

	@Override
	public void onRedstone(boolean powered) {
		if (powered != reversed) {
			reversed = powered;
			sync();
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("pressure", String.format(Locale.ROOT, "%.1f", pressure));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("Reversed", reversed);
		output.putDouble("Pressure", pressure);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		reversed = input.getBooleanOr("Reversed", false);
		pressure = input.getDoubleOr("Pressure", 1.0);
	}
}

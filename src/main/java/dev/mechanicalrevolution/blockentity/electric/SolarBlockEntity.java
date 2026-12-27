package dev.mechanicalrevolution.blockentity.electric;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.electric.SolarBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.electric.PowerPlug;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.power.Sunlight;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Measures the light once per second. The players see the same numbers, because both sides know the time and the weather. */
public class SolarBlockEntity extends SyncedBlockEntity implements ServerTicking, Inspectable, SimpleEntityBlock.FillLevel {
	private static final int INTERVAL = 20;
	private static final double BRIGHTEST = 15;

	private final PowerPlug plug = new PowerPlug();
	private boolean connected;
	private int signal;
	/** Tilt in a picture of the encyclopedia, where the sun does not move. */
	private double shown;

	public SolarBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SOLAR_PANEL, pos, state);
	}

	private SolarBlock.Kind kind() {
		return getBlockState().getBlock() instanceof SolarBlock block ? block.kind() : SolarBlock.Kind.PANEL;
	}

	private boolean hasSun() {
		return level != null && !level.dimensionType().hasFixedTime();
	}

	/** Angle in radians by which the panel leans to the west. */
	public double tilt() {
		if (level == null) {
			return shown;
		}

		return kind() == SolarBlock.Kind.TRACKER && hasSun() ? Sunlight.trackerTilt(level.getDayTime()) : 0;
	}

	/** Turns the panel of a block that belongs to no world. */
	public void show(double tilt) {
		shown = tilt;
	}

	/** Share of its full power that it delivers right now. */
	@Override
	public double fillLevel() {
		if (!hasSun()) {
			return 0;
		}

		double sky = level.getBrightness(LightLayer.SKY, worldPosition.above()) / BRIGHTEST;
		return Sunlight.yield(level.getDayTime(), tilt(), sky, level.getRainLevel(1), level.getThunderLevel(1));
	}

	@Override
	public void serverTick(ServerLevel server) {
		if ((server.getGameTime() + worldPosition.asLong()) % INTERVAL != 0) {
			return;
		}

		double share = fillLevel();
		plug.update(server, worldPosition);
		plug.charge(share * kind().watts() * ServerConfig.get().get(ServerConfig.Option.POWER_GENERATION) * INTERVAL * RotationUnits.TICK_SECONDS);

		if (connected != plug.isConnected()) {
			connected = plug.isConnected();
			sync();
		}

		int measured = (int) (14 * share);

		if (signal != measured) {
			signal = measured;
			server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("solar_power", String.format(Locale.ROOT, "%.0f", fillLevel() * kind().watts()));

		if (!connected && level != null) {
			lines.accept("no_accumulator", "");
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("Connected", connected);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		connected = input.getBooleanOr("Connected", false);
	}
}

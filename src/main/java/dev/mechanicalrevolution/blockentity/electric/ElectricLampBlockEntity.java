package dev.mechanicalrevolution.blockentity.electric;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.electric.ElectricLampBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.electric.PowerPlug;
import dev.mechanicalrevolution.power.Appliance;
import dev.mechanicalrevolution.power.Sunlight;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Pays for the light of a lamp once per second. */
public class ElectricLampBlockEntity extends SyncedBlockEntity implements ServerTicking, Inspectable {
	private static final int INTERVAL = 20;
	private static final double DARK = 8;

	private final PowerPlug plug = new PowerPlug();
	private boolean powerless;
	private boolean impatient = true;

	public ElectricLampBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ELECTRIC_LAMP, pos, state);
	}

	/** Makes it notice a changed signal at once. */
	public void look() {
		impatient = true;
	}

	private boolean isDark(ServerLevel server) {
		return Sunlight.naturalLight(server.getDayTime(), server.getBrightness(LightLayer.SKY, worldPosition), server.getRainLevel(1),
				server.getThunderLevel(1)) < DARK;
	}

	@Override
	public void serverTick(ServerLevel server) {
		if (!impatient && (server.getGameTime() + worldPosition.asLong()) % INTERVAL != 0) {
			return;
		}

		impatient = false;
		BlockState state = getBlockState();
		boolean wanted = !server.hasNeighborSignal(worldPosition) && (!state.getValue(ElectricLampBlock.AUTOMATIC) || isDark(server));
		plug.update(server, worldPosition);
		boolean lit = wanted && plug.use(Appliance.LAMP.watts(), INTERVAL);

		if (powerless != (wanted && !lit)) {
			powerless = wanted && !lit;
			sync();
		}

		if (state.getValue(ElectricLampBlock.LIT) != lit) {
			server.setBlock(worldPosition, state.setValue(ElectricLampBlock.LIT, lit), Block.UPDATE_ALL);
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		if (powerless) {
			lines.accept("no_power", "");
		} else {
			lines.accept(getBlockState().getValue(ElectricLampBlock.AUTOMATIC) ? "lamp_automatic" : "lamp_always", "");
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("Powerless", powerless);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		powerless = input.getBooleanOr("Powerless", false);
	}
}

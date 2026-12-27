package dev.mechanicalrevolution.blockentity.electric;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.electric.Electronics;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.electric.PowerPlug;
import dev.mechanicalrevolution.power.Appliance;

/** Base of all devices that only work while an accumulator supplies them. They pay once per second. */
public abstract class ElectronicBlockEntity extends SyncedBlockEntity implements ServerTicking, Inspectable {
	private static final int INTERVAL = 20;

	private final PowerPlug plug = new PowerPlug();
	private final Appliance appliance;

	protected ElectronicBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Appliance appliance) {
		super(type, pos, state);
		this.appliance = appliance;
	}

	/** Whether it has electricity. Known on both sides. */
	public boolean isRunning() {
		return getBlockState().getValue(Electronics.RUNNING);
	}

	/** The connection to the power network. Up to date while the server demands electricity for electronics. */
	protected PowerPlug plug() {
		return plug;
	}

	@Override
	public void serverTick(ServerLevel server) {
		if ((server.getGameTime() + worldPosition.asLong()) % INTERVAL == 0) {
			boolean supplied = plug.supply(server, worldPosition, appliance.watts(), INTERVAL);

			if (supplied != isRunning()) {
				server.setBlock(worldPosition, getBlockState().setValue(Electronics.RUNNING, supplied), Block.UPDATE_ALL);
			}
		}
	}

	/** Tells a player why nothing happens. */
	protected void complain(Player player) {
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".no_power"), true);
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		if (!isRunning()) {
			lines.accept("no_power", "");
		}
	}
}

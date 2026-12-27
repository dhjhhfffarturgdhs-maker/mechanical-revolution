package dev.mechanicalrevolution.blockentity.machine;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.electric.ElectricFurnaceBlock;
import dev.mechanicalrevolution.electric.PowerPlug;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.power.Appliance;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Knows the same recipes as the industrial furnace, but only needs electricity, and only while there is something inside. */
public class ElectricFurnaceBlockEntity extends SmeltingBlockEntity {
	/** As fast as an industrial furnace at 128 RPM. */
	private static final double SPEED = 2;
	/** Ticks for which the wires keep glowing. */
	private static final int COOLING = 15;

	private final PowerPlug plug = new PowerPlug();
	private int glow;
	private boolean powerless;

	public ElectricFurnaceBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ELECTRIC_FURNACE, pos, state, MachineKind.ELECTRIC_FURNACE);
	}

	private boolean hasPower() {
		return plug.available() >= Appliance.FURNACE.watts() * RotationUnits.TICK_SECONDS;
	}

	@Override
	protected double workingSpeed() {
		return hasPower() ? SPEED : 0;
	}

	@Override
	protected boolean isReady(ServerLevel level, double rate) {
		if (rate <= 0 || !plug.use(Appliance.FURNACE.watts(), 1)) {
			return false;
		}

		glow = COOLING;
		return true;
	}

	/** The window shows the charge of the accumulators where others show their fuel. */
	@Override
	protected double fuelLeft() {
		return hasPower() ? plug.level() : 0;
	}

	@Override
	public void serverTick(ServerLevel level) {
		plug.update(level, worldPosition);
		super.serverTick(level);
		boolean lit = glow > 0;
		glow = Math.max(0, glow - 1);

		if (getBlockState().getValue(ElectricFurnaceBlock.LIT) != lit) {
			level.setBlock(worldPosition, getBlockState().setValue(ElectricFurnaceBlock.LIT, lit), Block.UPDATE_ALL);
		}

		if (powerless == hasPower()) {
			powerless = !powerless;
			sync();
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);

		if (powerless) {
			lines.accept("no_power", "");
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

package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.electric.PowerPlug;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.power.Generator;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Charges accumulators. The faster it turns, the more it yields and the harder it is to turn. */
public class GeneratorBlockEntity extends KineticBlockEntity implements ServerTicking, Inspectable {
	private final Generator generator = new Generator(12_000, 512);
	private final PowerPlug plug = new PowerPlug();
	private double output;

	public GeneratorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.GENERATOR, pos, state);
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return generator;
	}

	@Override
	public void serverTick(ServerLevel level) {
		plug.update(level, worldPosition);
		double free = plug.free();
		generator.setExcitation(free > 0 ? 1 : 0);
		output = generator.electricPower(omega());
		plug.charge(output * 0.05);

		if (level.getGameTime() % 20 == 0) {
			sync();
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("electric_power", String.format(Locale.ROOT, "%.1f", output / 1000));
	}

	@Override
	protected void saveAdditional(ValueOutput valueOutput) {
		super.saveAdditional(valueOutput);
		valueOutput.putDouble("Power", output);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		output = input.getDoubleOr("Power", 0);
	}
}

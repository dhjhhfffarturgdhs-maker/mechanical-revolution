package dev.mechanicalrevolution.blockentity.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.FuelBurner;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.network.WorldEffects;

/** The industrial furnace. A blower on the shaft makes the fire hot enough, so it needs both fuel and rotation. */
public class FurnaceBlockEntity extends SmeltingBlockEntity {
	private final FuelBurner burner = new FuelBurner(this, kind().fuelSlot());

	public FurnaceBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.INDUSTRIAL_FURNACE, pos, state, MachineKind.FURNACE);
	}

	@Override
	protected boolean isReady(ServerLevel level, double rate) {
		return burner.tick(level, rate > 0) && rate > 0;
	}

	@Override
	protected double fuelLeft() {
		return burner.remaining();
	}

	@Override
	protected void showWork(ServerLevel level) {
		super.showWork(level);

		if (burner.isBurning()) {
			WorldEffects.burst(level, worldPosition, 1.1, ParticleTypes.LARGE_SMOKE, 2, 0.1, 0.05, 0.01);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		burner.save(output);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		burner.load(input);
	}
}

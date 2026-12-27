package dev.mechanicalrevolution.block.electric;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import dev.mechanicalrevolution.block.kinetic.MachineBlock;
import dev.mechanicalrevolution.power.EnergyStore;

/** A box full of battery cells. Four lights on its sides show how full it is. */
public class AccumulatorBlock extends MachineBlock {
	public static final int LIGHTS = 4;
	public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, LIGHTS);

	public AccumulatorBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type, Design.of(1, 0, Axle.NONE).upright());
		registerDefaultState(defaultBlockState().setValue(CHARGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(CHARGE);
	}

	/** Comparators read how full it is. */
	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return level.getBlockEntity(pos) instanceof EnergyStore store && store.energy() > 0
				? 1 + (int) (14 * store.energy() / store.capacity()) : 0;
	}
}

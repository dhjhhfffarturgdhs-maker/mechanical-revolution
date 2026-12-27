package dev.mechanicalrevolution.block.electric;

import java.util.function.Supplier;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import dev.mechanicalrevolution.block.kinetic.MachineBlock;

/** A furnace without fire and without a shaft. Its heating wires glow while it works. */
public class ElectricFurnaceBlock extends MachineBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public ElectricFurnaceBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type, Design.of(1, 0, Axle.NONE).upright());
		registerDefaultState(defaultBlockState().setValue(LIT, false));
	}

	public static int lightLevel(BlockState state) {
		return state.getValue(LIT) ? 10 : 0;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LIT);
	}
}

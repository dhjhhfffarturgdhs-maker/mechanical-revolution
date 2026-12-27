package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import dev.mechanicalrevolution.blockentity.kinetic.SequencerBlockEntity;

/** A gearbox with a program. A comparator reads the number of the step it is working on. */
public class SequencerBlock extends MachineBlock {
	/** Whether the program is running. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public SequencerBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Design design) {
		super(properties, type, design);
		registerDefaultState(defaultBlockState().setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LIT);
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return level.getBlockEntity(pos) instanceof SequencerBlockEntity sequencer ? sequencer.step() + 1 : 0;
	}
}

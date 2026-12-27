package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/**
 * Leads rotation around a corner with four bevel gears. Axle ends on opposite sides turn against each other, exactly as in
 * a real differential.
 */
public class AngleGearboxBlock extends KineticBlock {
	/** The axis without axle ends. */
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

	public AngleGearboxBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Y));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
	}

	@Override
	public MechanicalSpec mechanicalSpec(BlockState state) {
		return steel(1.2, 1.0);
	}

	@Override
	public void addPorts(BlockState state, PortList ports) {
		forEachEnd(state, ports::axle);
	}

	/** Receives one axle end and its speed compared with the block. */
	@FunctionalInterface
	public interface EndConsumer {
		void accept(Direction side, double gain);
	}

	/** Lists all four axle ends. */
	public static void forEachEnd(BlockState state, EndConsumer ends) {
		Direction.Axis closed = state.getValue(AXIS);
		int gain = 1;

		for (Direction.Axis axis : Direction.Axis.values()) {
			if (axis != closed) {
				ends.accept(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE), gain);
				ends.accept(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE), -gain);
				// Neighbouring bevel gears turn against each other when seen from outside, opposite ones alike.
				gain = -gain;
			}
		}
	}
}

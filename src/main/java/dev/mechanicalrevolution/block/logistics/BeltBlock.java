package dev.mechanicalrevolution.block.logistics;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import dev.mechanicalrevolution.block.kinetic.KineticBlock;
import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.logistics.ConveyorShape;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/** Everything items travel on: conveyors and the junctions between them. */
public abstract class BeltBlock extends KineticBlock {
	/** Direction of travel. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	protected BeltBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	/** The way items take through this block. */
	public ConveyorShape shape(BlockState state) {
		return ConveyorShape.STRAIGHT;
	}

	@Override
	protected boolean working() {
		return true;
	}

	@Override
	protected boolean animated() {
		return true;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	@Override
	public MechanicalSpec mechanicalSpec(BlockState state) {
		return new MechanicalSpec(0.3, 0.15, 0.0, 512, STEEL_TORQUE);
	}

	/**
	 * A roller with an axle to both sides, and the belt itself. The belt offers itself in all directions from which another
	 * conveyor could lead here; only those that really do are connected.
	 */
	@Override
	public void addPorts(BlockState state, PortList ports) {
		Direction travel = state.getValue(FACING);
		BlockPos pos = ports.pos();
		ports.axle(travel.getClockWise().getAxis());

		switch (shape(state)) {
			case STRAIGHT, LEFT, RIGHT, FALLING -> ports.beltTo(pos.relative(travel)).beltTo(pos.relative(travel).below());
			case RISING -> ports.beltTo(pos.relative(travel).above());
			case LIFT -> ports.beltTo(pos.above()).beltTo(pos.relative(travel));
			case DROP -> ports.beltTo(pos.below()).beltTo(pos.relative(travel));
		}

		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (side != travel) {
				BlockPos neighbour = pos.relative(side);
				ports.beltFrom(neighbour).beltFrom(neighbour.below()).beltFrom(neighbour.above());
			}
		}

		ports.beltFrom(pos.above()).beltFrom(pos.below());
	}
}

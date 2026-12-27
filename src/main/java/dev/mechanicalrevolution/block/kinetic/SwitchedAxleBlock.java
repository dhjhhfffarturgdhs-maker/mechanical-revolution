package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;

import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/** An axle controlled by redstone. */
public class SwitchedAxleBlock extends FacingKineticBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	/** What a redstone signal does. */
	public enum Kind {
		/** Separates front and back. */
		CLUTCH,
		/** Turns the front the other way. */
		REVERSER,
		/** Presses brake pads against the axle. The block entity adds the resistance. */
		BRAKE
	}

	private final Kind kind;

	public SwitchedAxleBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Kind kind) {
		super(properties, type);
		this.kind = kind;
		registerDefaultState(defaultBlockState().setValue(POWERED, false));
	}

	public Kind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POWERED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return super.getStateForPlacement(context)
				.setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
			@Nullable Orientation orientation, boolean movedByPiston) {
		boolean powered = level.hasNeighborSignal(pos);

		if (!level.isClientSide() && powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_ALL);
		}
	}

	@Override
	public MechanicalSpec mechanicalSpec(BlockState state) {
		return steel(1.0, 0.6);
	}

	/** Speed of the front compared with the back, or 0 while both are separated. */
	public static double frontRatio(BlockState state) {
		if (!state.getValue(POWERED) || !(state.getBlock() instanceof SwitchedAxleBlock block)) {
			return 1.0;
		}

		return switch (block.kind) {
			case CLUTCH -> 0.0;
			case REVERSER -> -1.0;
			case BRAKE -> 1.0;
		};
	}

	@Override
	public void addPorts(BlockState state, PortList ports) {
		Direction front = state.getValue(FACING);
		double ratio = frontRatio(state);
		ports.axle(front.getOpposite());

		if (ratio != 0.0) {
			ports.axle(front, ratio);
		}
	}
}

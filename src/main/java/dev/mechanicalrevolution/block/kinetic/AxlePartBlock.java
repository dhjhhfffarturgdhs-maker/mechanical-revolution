package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.kinetic.GearSize;
import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/** Everything that simply sits on an axle: shafts, cogwheels, chain sprockets and flywheels. */
public class AxlePartBlock extends KineticBlock {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

	/**
	 * @param spec      inertia, friction and limits
	 * @param gear      size of the teeth, or null
	 * @param chain     whether neighbours are connected with a chain
	 * @param thickness thickness of the disc in sixteenths of a block, or 0 for a bare shaft
	 */
	public record Design(MechanicalSpec spec, @Nullable GearSize gear, boolean chain, int thickness) {
		public static Design shaft(MechanicalSpec spec) {
			return new Design(spec, null, false, 0);
		}

		public static Design gear(MechanicalSpec spec, GearSize size) {
			return new Design(spec, size, false, 6);
		}
	}

	private final Design design;

	public AxlePartBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Design design) {
		super(properties, type);
		this.design = design;
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Y));
	}

	public Design design() {
		return design;
	}

	@Override
	public MechanicalSpec mechanicalSpec(BlockState state) {
		return design.spec();
	}

	@Override
	public void addPorts(BlockState state, PortList ports) {
		Direction.Axis axis = state.getValue(AXIS);
		ports.axle(axis);

		if (design.gear() != null) {
			ports.gear(axis, design.gear());
		}

		if (design.chain()) {
			ports.chain(axis);
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
	}

	/** The whole part turns, so the renderer for moving parts draws it. */
	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		double reach = design.thickness() == 0 ? 6 : 0;
		double start = design.thickness() == 0 ? 0 : 8 - design.thickness() / 2.0;
		return switch (state.getValue(AXIS)) {
			case X -> box(start, reach, reach, 16 - start, 16 - reach, 16 - reach);
			case Y -> box(reach, start, reach, 16 - reach, 16 - start, 16 - reach);
			case Z -> box(reach, reach, start, 16 - reach, 16 - reach, 16 - start);
		};
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		Direction.Axis axis = state.getValue(AXIS);
		boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;

		if (!quarter || axis == Direction.Axis.Y) {
			return state;
		}

		return state.setValue(AXIS, axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
	}
}

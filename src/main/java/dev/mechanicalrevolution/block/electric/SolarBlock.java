package dev.mechanicalrevolution.block.electric;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.mechanicalrevolution.block.SimpleEntityBlock;

/** Turns sunlight into electricity for the accumulators of its network. */
public class SolarBlock extends SimpleEntityBlock {
	public enum Kind {
		/** Lies still and passes electricity on, so that a whole field needs only one cable. */
		PANEL(400, box(0, 0, 0, 16, 10, 16)),
		/** Has a large panel on a post, which turns with the sun. */
		TRACKER(1200, Shapes.or(box(2, 0, 2, 14, 4, 14), box(6, 4, 6, 10, 22, 10)));

		private final double watts;
		private final VoxelShape shape;

		Kind(double watts, VoxelShape shape) {
			this.watts = watts;
			this.shape = shape;
		}

		/** Power in full sunlight. */
		public double watts() {
			return watts;
		}
	}

	private final Kind kind;

	public SolarBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Kind kind) {
		super(properties, type);
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return kind.shape;
	}
}

package dev.mechanicalrevolution.fluid;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/** A liquid that flows like water, only slower, and does not refill itself. */
public abstract class IndustrialFluid extends FlowingFluid {
	/** The objects that belong together. Filled in while they are registered one after the other. */
	public static final class Family {
		FlowingFluid source;
		FlowingFluid flowing;
		Block block;
		Item bucket;

		public FlowingFluid source() {
			return source;
		}

		public FlowingFluid flowing() {
			return flowing;
		}

		public Block block() {
			return block;
		}

		public Item bucket() {
			return bucket;
		}
	}

	private final Family family;

	protected IndustrialFluid(Family family) {
		this.family = family;
	}

	@Override
	public Fluid getFlowing() {
		return family.flowing;
	}

	@Override
	public Fluid getSource() {
		return family.source;
	}

	@Override
	public boolean isSame(Fluid fluid) {
		return fluid == family.source || fluid == family.flowing;
	}

	@Override
	public Item getBucket() {
		return family.bucket;
	}

	@Override
	protected boolean canConvertToSource(ServerLevel level) {
		return false;
	}

	@Override
	protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
		BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
		Block.dropResources(state, level, pos, blockEntity);
	}

	@Override
	protected int getSlopeFindDistance(LevelReader level) {
		return 3;
	}

	@Override
	protected BlockState createLegacyBlock(FluidState state) {
		return family.block.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
	}

	@Override
	public int getDropOff(LevelReader level) {
		return 1;
	}

	@Override
	public int getTickDelay(LevelReader level) {
		return 12;
	}

	@Override
	public boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
		return direction == Direction.DOWN && !isSame(fluid);
	}

	@Override
	protected float getExplosionResistance() {
		return 100.0F;
	}

	@Override
	public Optional<SoundEvent> getPickupSound() {
		return Optional.of(SoundEvents.BUCKET_FILL);
	}

	/** Spreading liquid. */
	static class Flowing extends IndustrialFluid {
		Flowing(Family family) {
			super(family);
		}

		@Override
		protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
			super.createFluidStateDefinition(builder);
			builder.add(LEVEL);
		}

		@Override
		public int getAmount(FluidState state) {
			return state.getValue(LEVEL);
		}

		@Override
		public boolean isSource(FluidState state) {
			return false;
		}
	}

	/** A full block of liquid. */
	static class Source extends IndustrialFluid {
		Source(Family family) {
			super(family);
		}

		@Override
		public int getAmount(FluidState state) {
			return 8;
		}

		@Override
		public boolean isSource(FluidState state) {
			return true;
		}
	}
}

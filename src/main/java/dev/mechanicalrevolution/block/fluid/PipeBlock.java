package dev.mechanicalrevolution.block.fluid;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.PowerCableBlock;
import dev.mechanicalrevolution.blockentity.fluid.PipeBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Leads liquids. Valves and filters are pipes with an additional condition. */
public class PipeBlock extends PowerCableBlock implements EntityBlock {
	/** Whether a valve lets liquid through. Plain pipes are always open. */
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

	/** What a pipe can do. */
	public enum Kind {
		PLAIN,
		/** Opened and closed by hand or by redstone. */
		VALVE,
		/** Only lets one kind of liquid through. */
		FILTER
	}

	private final Supplier<? extends BlockEntityType<?>> type;
	private final Kind kind;

	public PipeBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Kind kind) {
		super(properties);
		this.type = type;
		this.kind = kind;
		registerDefaultState(defaultBlockState().setValue(OPEN, true));
	}

	public Kind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(OPEN);
	}

	@Override
	protected double thickness() {
		return 3;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return type.get().create(pos, state);
	}

	/** Pipes reach towards other pipes, the two openings of a pump and everything with a tank. */
	@Override
	protected boolean connectsTo(BlockGetter level, BlockPos neighbour, Direction side) {
		return connects(level, neighbour, side);
	}

	private static boolean connects(BlockGetter level, BlockPos neighbour, Direction side) {
		BlockState state = level.getBlockState(neighbour);

		if (state.getBlock() instanceof PipeBlock) {
			return true;
		}

		if (state.is(ModBlocks.MECHANICAL_PUMP)) {
			return PumpBlock.flow(state).getAxis() == side.getAxis();
		}

		return level instanceof Level world && FluidStorage.SIDED.find(world, neighbour, side.getOpposite()) != null;
	}

	/** Checks the arms again after a neighbour has changed its block entity, which the update of shapes comes too early for. */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
			@Nullable Orientation orientation, boolean movedByPiston) {
		if (level.isClientSide()) {
			return;
		}

		BlockState updated = withArms(state, level, pos);

		if (kind == Kind.VALVE && level.getBlockEntity(pos) instanceof PipeBlockEntity pipe) {
			updated = pipe.applySignal(updated, level.hasNeighborSignal(pos));
		}

		if (updated != state) {
			level.setBlock(pos, updated, Block.UPDATE_ALL);
		}
	}

	/** Shows the filter which liquid to let through. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (kind != Kind.FILTER || !(level.getBlockEntity(pos) instanceof PipeBlockEntity pipe)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		var held = ContainerItemContext.ofPlayerHand(player, hand).find(FluidStorage.ITEM);
		FluidVariant liquid = held == null ? null : StorageUtil.findStoredResource(held);

		if (liquid == null) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		if (!level.isClientSide()) {
			pipe.setFilter(liquid);
			player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".fluid_filter.set",
					FluidVariantAttributes.getName(liquid)), true);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (kind == Kind.VALVE) {
			if (!level.isClientSide()) {
				level.setBlock(pos, state.cycle(OPEN), Block.UPDATE_ALL);
			}

			return InteractionResult.SUCCESS;
		}

		if (kind == Kind.FILTER && level.getBlockEntity(pos) instanceof PipeBlockEntity pipe) {
			if (!level.isClientSide()) {
				pipe.setFilter(FluidVariant.blank());
				player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID
						+ ".fluid_filter.cleared"), true);
			}

			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}
}

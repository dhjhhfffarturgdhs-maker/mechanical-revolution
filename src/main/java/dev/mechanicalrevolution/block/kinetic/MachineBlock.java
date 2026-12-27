package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;

import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;
import dev.mechanicalrevolution.network.ClientBridge;

/** An engine or machine. What it does is up to its block entity, this class only describes the housing. */
public class MachineBlock extends FacingKineticBlock {
	/** Where the axle comes out of the housing. */
	public enum Axle {
		NONE,
		FRONT,
		BACK,
		/** From the back through to the front. */
		THROUGH,
		/** From the left to the right side, so that a row of machines shares one line of shafts. */
		CROSS,
		/** At the bottom and the top. */
		VERTICAL
	}

	/**
	 * @param spec       inertia, friction and limits
	 * @param axle       where rotation goes in or out
	 * @param horizontal whether the front can only point to the four compass directions
	 * @param working    whether the block entity needs a server tick
	 * @param animated   whether the block entity needs a client tick
	 */
	public record Design(MechanicalSpec spec, Axle axle, boolean horizontal, boolean working, boolean animated) {
		public static Design of(double inertia, double friction, Axle axle) {
			return new Design(steel(inertia, friction), axle, false, true, false);
		}

		public Design upright() {
			return new Design(spec, axle, true, working, animated);
		}

		public Design withAnimation() {
			return new Design(spec, axle, horizontal, working, true);
		}
	}

	private final Design design;

	public MachineBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type, Design design) {
		super(properties, type);
		this.design = design;
	}

	/** Direction of the axle for renderers. */
	public Direction axleDirection(BlockState state) {
		Direction front = state.getValue(FACING);
		return switch (design.axle()) {
			case NONE, FRONT, THROUGH -> front;
			case BACK -> front.getOpposite();
			case CROSS -> front.getAxis().isVertical() ? Direction.EAST : front.getClockWise();
			case VERTICAL -> Direction.UP;
		};
	}

	public Axle axle() {
		return design.axle();
	}

	@Override
	protected boolean working() {
		return design.working();
	}

	@Override
	protected boolean animated() {
		return design.animated();
	}

	@Override
	public MechanicalSpec mechanicalSpec(BlockState state) {
		return design.spec();
	}

	@Override
	public void addPorts(BlockState state, PortList ports) {
		switch (design.axle()) {
			case NONE -> {
			}
			case FRONT, BACK -> ports.axle(axleDirection(state));
			case THROUGH, CROSS, VERTICAL -> ports.axle(axleDirection(state).getAxis());
		}
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		if (design.horizontal()) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
		}

		return super.getStateForPlacement(context);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof Usable usable) {
			InteractionResult result = usable.useItem(player, hand, stack, hit.getDirection());

			if (result != InteractionResult.PASS) {
				return result;
			}
		}

		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		var blockEntity = level.getBlockEntity(pos);

		if (blockEntity instanceof Usable usable) {
			InteractionResult result = usable.useEmptyHand(player, hit.getDirection());

			if (result != InteractionResult.PASS) {
				return result;
			}
		}

		if (blockEntity instanceof Adjustable) {
			if (level.isClientSide()) {
				ClientBridge.openAdjustment(pos);
			}

			return InteractionResult.SUCCESS;
		}

		if (blockEntity instanceof MenuProvider provider) {
			if (!level.isClientSide()) {
				player.openMenu(provider);
			}

			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
			@Nullable Orientation orientation, boolean movedByPiston) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RedstoneListener listener) {
			listener.onRedstone(level.hasNeighborSignal(pos));
		}
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
	}
}

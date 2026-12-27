package dev.mechanicalrevolution.blockentity.fluid;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.FluidHolder;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModComponents;

/**
 * Stores liquid. Used for the large tank, the portable drum, the distributor and the fuel tank of aircraft, which differ in
 * size and behaviour.
 */
public class TankBlockEntity extends SyncedBlockEntity
		implements ServerTicking, Usable, Inspectable, FluidHolder, Demonstrable, SimpleEntityBlock.FillLevel {
	private static final int LEVELS = 64;
	private static final long SHARE_PER_TICK = FluidConstants.BUCKET / 10;

	private final long capacity;
	private boolean changed;
	private long sentLevel = -1;
	private final SingleFluidStorage tank = new SingleFluidStorage() {
		@Override
		protected long getCapacity(FluidVariant variant) {
			return capacity;
		}

		@Override
		protected boolean canInsert(FluidVariant variant) {
			return !getBlockState().is(ModBlocks.AIRCRAFT_TANK) || variant.isOf(ModFluids.BIOFUEL.source());
		}

		@Override
		protected void onFinalCommit() {
			changed = true;
			setChanged();
		}
	};

	public TankBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TANK, pos, state);
		capacity = FluidConstants.BUCKET * (state.is(ModBlocks.FLUID_TANK) ? 16 : state.is(ModBlocks.DRUM) ? 8 : 4);
	}

	@Override
	public SingleFluidStorage tank() {
		return tank;
	}

	/** Sets the content without any pipe, from 0 for empty to 1 for full. */
	public void fill(FluidVariant variant, double share) {
		tank.amount = Math.round(capacity * Math.clamp(share, 0.0, 1.0));
		tank.variant = tank.amount > 0 ? variant : FluidVariant.blank();
		changed = true;
		setChanged();
	}

	@Override
	public void demonstrate() {
		fill(FluidVariant.of(getBlockState().is(ModBlocks.AIRCRAFT_TANK) ? ModFluids.BIOFUEL.source() : Fluids.WATER), 0.6);
	}

	@Override
	public double fillLevel() {
		return (double) tank.amount / capacity;
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (tank.amount > 0) {
			if (getBlockState().is(ModBlocks.FLUID_TANK)) {
				drainDown(level);
			} else if (getBlockState().is(ModBlocks.FLUID_DISTRIBUTOR)) {
				share(level);
			}
		}

		long shown = tank.amount * LEVELS / capacity;

		if (changed && level.getGameTime() % 5 == 0) {
			changed = false;
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());

			if (shown != sentLevel) {
				sentLevel = shown;
				sync();
			}
		}
	}

	/** Tanks on top of each other behave like one tall tank. */
	private void drainDown(ServerLevel level) {
		if (level.getBlockEntity(worldPosition.below()) instanceof TankBlockEntity lower && lower.getBlockState().is(ModBlocks.FLUID_TANK)) {
			StorageUtil.move(tank, lower.tank, variant -> true, FluidConstants.BUCKET, null);
		}
	}

	/** The distributor gives every neighbour the same amount. */
	private void share(ServerLevel level) {
		for (Direction side : Direction.values()) {
			Storage<FluidVariant> neighbour = FluidStorage.SIDED.find(level, worldPosition.relative(side), side.getOpposite());

			if (neighbour != null && !(level.getBlockEntity(worldPosition.relative(side)) instanceof TankBlockEntity)) {
				StorageUtil.move(tank, neighbour, variant -> true, SHARE_PER_TICK, null);
			}
		}
	}

	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		return FluidStorageUtil.interactWithFluidStorage(tank, player, hand) ? InteractionResult.SUCCESS : InteractionResult.PASS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		if (tank.amount > 0) {
			lines.accept("flow", FluidVariantAttributes.getName(tank.variant).getString());
		}

		lines.accept("content", String.format(Locale.ROOT, "%.1f / %d", (double) tank.amount / FluidConstants.BUCKET,
				capacity / FluidConstants.BUCKET));
	}

	/** A drum keeps its content when it is carried away. */
	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		StoredFluid stored = components.get(ModComponents.STORED_FLUID);

		if (stored != null) {
			tank.variant = stored.variant();
			tank.amount = Math.min(capacity, stored.amount());
		}
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);

		if (tank.amount > 0) {
			components.set(ModComponents.STORED_FLUID, new StoredFluid(tank.variant, tank.amount));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		tank.writeData(output.child("Tank"));
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		tank.readData(input.childOrEmpty("Tank"));
	}
}

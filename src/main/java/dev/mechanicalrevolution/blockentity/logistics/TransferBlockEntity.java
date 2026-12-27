package dev.mechanicalrevolution.blockentity.logistics;

import java.util.List;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.block.logistics.TransferBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** The working part of loaders, unloaders and collectors. A redstone signal stops them. */
public class TransferBlockEntity extends KineticBlockEntity implements ServerTicking, Filtered, RedstoneListener, Inspectable {
	private static final double TICKS_PER_MOVE = 16;
	private static final int ITEMS_PER_MOVE = 16;
	private static final double TORQUE = 8;
	private static final double MAX_REACH = 8;

	private final ItemFilter filter = new ItemFilter(this::setChanged);
	private final MechanicalLoad load = speed -> TORQUE;
	private double progress;
	private boolean stopped;

	public TransferBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TRANSFER, pos, state);
	}

	@Override
	public ItemFilter filter() {
		return filter;
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return load;
	}

	@Override
	public void onRedstone(boolean powered) {
		stopped = powered;
	}

	private Direction front() {
		return getBlockState().getValue(FacingKineticBlock.FACING);
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (stopped) {
			return;
		}

		double rpm = Math.abs(rpm());
		TransferBlock.Kind kind = ((TransferBlock) getBlockState().getBlock()).kind();

		if (kind == TransferBlock.Kind.COLLECTOR && rpm >= 8) {
			attract(level, rpm);
		}

		progress += Math.min(rpm, 512) / 64 / TICKS_PER_MOVE;

		if (progress < 1.0) {
			return;
		}

		progress = Math.min(progress - 1.0, 1.0);

		switch (kind) {
			case LOADER -> StorageUtil.move(storage(level, front().getOpposite()), storage(level, front()),
					item -> filter.test(item.toStack()), ITEMS_PER_MOVE, null);
			case UNLOADER -> unload(level);
			case COLLECTOR -> collect(level);
		}
	}

	private @Nullable Storage<ItemVariant> storage(ServerLevel level, Direction side) {
		return ItemStorage.SIDED.find(level, worldPosition.relative(side), side.getOpposite());
	}

	/** Takes from a conveyor behind. Containers work as well, then it does the same as a loader. */
	private void unload(ServerLevel level) {
		Storage<ItemVariant> target = storage(level, front());

		if (target == null) {
			return;
		}

		if (level.getBlockEntity(worldPosition.relative(front().getOpposite())) instanceof ConveyorBlockEntity belt) {
			ItemStack taken = belt.take(stack -> filter.test(stack) && fits(target, stack), ITEMS_PER_MOVE);
			insert(target, taken);

			if (!taken.isEmpty()) {
				belt.receive(taken, belt.travel(), 0, 0, true);
			}
		} else {
			StorageUtil.move(storage(level, front().getOpposite()), target, item -> filter.test(item.toStack()), ITEMS_PER_MOVE, null);
		}
	}

	private static boolean fits(Storage<ItemVariant> target, ItemStack stack) {
		int count = Math.min(stack.getCount(), ITEMS_PER_MOVE);
		return StorageUtil.simulateInsert(target, ItemVariant.of(stack), count, null) == count;
	}

	/** Puts a stack into a storage and shrinks it by what fitted. */
	static void insert(Storage<ItemVariant> target, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}

		try (Transaction transaction = Transaction.openOuter()) {
			long inserted = target.insert(ItemVariant.of(stack), stack.getCount(), transaction);
			transaction.commit();
			stack.shrink((int) inserted);
		}
	}

	private double reach(double rpm) {
		return Math.min(MAX_REACH, 2 + rpm / 32);
	}

	private List<ItemEntity> itemsAround(ServerLevel level, double reach) {
		Vec3 centre = worldPosition.relative(front()).getCenter();
		AABB space = new AABB(centre, centre).inflate(reach);
		return level.getEntitiesOfClass(ItemEntity.class, space, item -> item.isAlive() && filter.test(item.getItem()));
	}

	private void attract(ServerLevel level, double rpm) {
		Vec3 mouth = worldPosition.relative(front()).getCenter();

		for (ItemEntity item : itemsAround(level, reach(rpm))) {
			Vec3 way = mouth.subtract(item.position());

			if (way.length() > 0.6) {
				item.setDeltaMovement(item.getDeltaMovement().scale(0.8).add(way.normalize().scale(0.08)));
			}
		}
	}

	private void collect(ServerLevel level) {
		Storage<ItemVariant> target = storage(level, front().getOpposite());

		if (target == null) {
			return;
		}

		for (ItemEntity item : itemsAround(level, 1.2)) {
			ItemStack stack = item.getItem().copy();
			int before = stack.getCount();
			insert(target, stack);

			if (stack.getCount() < before) {
				WorldEffects.burst(level, item.blockPosition(), 0.3, ParticleTypes.CLOUD, 2, 0.15, 0.05, 0.01);

				if (stack.isEmpty()) {
					item.discard();
				} else {
					item.setItem(stack);
				}
			}
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		if (((TransferBlock) getBlockState().getBlock()).kind() == TransferBlock.Kind.COLLECTOR) {
			lines.accept("reach", String.valueOf(Math.round(reach(Math.abs(rpm())))));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		filter.save(output);
		output.putBoolean("Stopped", stopped);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		filter.load(input);
		stopped = input.getBooleanOr("Stopped", false);
	}
}

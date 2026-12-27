package dev.mechanicalrevolution.blockentity.logistics;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleItemStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.logistics.ChuteBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** The items inside a chute on their way down. */
public class ChuteBlockEntity extends SyncedBlockEntity implements ServerTicking, Inspectable, SimpleEntityBlock.FillLevel {
	private static final int INTERVAL = 4;
	private static final int ITEMS_PER_MOVE = 16;

	private final SingleItemStorage content = new SingleItemStorage() {
		@Override
		protected long getCapacity(ItemVariant variant) {
			return variant.isBlank() ? 64 : variant.toStack().getMaxStackSize();
		}

		@Override
		protected void onFinalCommit() {
			setChanged();
		}
	};

	public ChuteBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CHUTE, pos, state);
	}

	public SingleItemStorage content() {
		return content;
	}

	@Override
	public double fillLevel() {
		return (double) content.amount / content.getCapacity();
	}

	@Override
	public void serverTick(ServerLevel level) {
		// Chutes above each other take turns, so that a whole pipe of them moves at once.
		if ((level.getGameTime() + worldPosition.getY()) % INTERVAL != 0) {
			return;
		}

		if (!getBlockState().getValue(ChuteBlock.POWERED)) {
			drop(level);
		}

		fill(level);
	}

	private void drop(ServerLevel level) {
		if (content.amount == 0) {
			return;
		}

		BlockPos below = worldPosition.below();
		Storage<ItemVariant> target = ItemStorage.SIDED.find(level, below, Direction.UP);

		if (target != null) {
			StorageUtil.move(content, target, item -> true, ITEMS_PER_MOVE, null);
		} else if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
			int count = (int) Math.min(content.amount, ITEMS_PER_MOVE);
			ItemEntity item = new ItemEntity(level, worldPosition.getX() + 0.5, worldPosition.getY() - 0.3, worldPosition.getZ() + 0.5,
					content.variant.toStack(count));
			item.setDeltaMovement(0, -0.1, 0);
			level.addFreshEntity(item);
			content.amount -= count;

			if (content.amount == 0) {
				content.variant = ItemVariant.blank();
			}

			setChanged();
		}
	}

	private void fill(ServerLevel level) {
		if (content.amount >= content.getCapacity()) {
			return;
		}

		BlockPos above = worldPosition.above();

		if (level.getBlockEntity(above) instanceof ChuteBlockEntity) {
			return;
		}

		Storage<ItemVariant> source = ItemStorage.SIDED.find(level, above, Direction.DOWN);

		if (source != null) {
			StorageUtil.move(source, content, item -> true, ITEMS_PER_MOVE, null);
			return;
		}

		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(above).setMaxY(above.getY() + 0.6), ItemEntity::isAlive)) {
			ItemStack stack = item.getItem().copy();
			TransferBlockEntity.insert(content, stack);

			if (stack.isEmpty()) {
				item.discard();
			} else {
				item.setItem(stack);
			}
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept(getBlockState().getValue(ChuteBlock.POWERED) ? "flap_closed" : "flap_open", "");
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);

		if (level != null && content.amount > 0) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), content.variant.toStack((int) content.amount));
			content.amount = 0;
			content.variant = ItemVariant.blank();
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		content.writeData(output.child("Content"));
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		content.readData(input.childOrEmpty("Content"));
	}
}

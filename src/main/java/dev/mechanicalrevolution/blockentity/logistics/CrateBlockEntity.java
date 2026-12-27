package dev.mechanicalrevolution.blockentity.logistics;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleItemStorage;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Holds a lot of a single kind of item. Its front shows what and how many. */
public class CrateBlockEntity extends SyncedBlockEntity
		implements ServerTicking, Usable, Inspectable, Demonstrable, SimpleEntityBlock.FillLevel {
	/** Capacity in stacks. */
	private static final int STACKS = 64;

	private boolean changed;
	private final SingleItemStorage content = new SingleItemStorage() {
		@Override
		protected long getCapacity(ItemVariant variant) {
			return (long) STACKS * (variant.isBlank() ? 64 : variant.toStack().getMaxStackSize());
		}

		@Override
		protected void onFinalCommit() {
			changed = true;
			setChanged();
		}
	};

	public CrateBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CRATE, pos, state);
	}

	public SingleItemStorage content() {
		return content;
	}

	@Override
	public void demonstrate() {
		demonstrate(new ItemStack(Items.IRON_INGOT));
	}

	@Override
	public void demonstrate(ItemStack example) {
		content.variant = ItemVariant.of(example);
		content.amount = 256;
	}

	@Override
	public double fillLevel() {
		return (double) content.amount / content.getCapacity();
	}

	/** Sends news at most twice per second, however fast items come and go. */
	@Override
	public void serverTick(ServerLevel level) {
		if (changed && level.getGameTime() % 10 == 0) {
			changed = false;
			sync();
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	private void add(ItemStack stack) {
		TransferBlockEntity.insert(content, stack);
	}

	/** Puts in what the player holds. */
	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		if (stack.isEmpty() || content.amount > 0 && !content.variant.matches(stack)) {
			return InteractionResult.PASS;
		}

		if (level != null && !level.isClientSide()) {
			add(stack);
			sync();
		}

		return InteractionResult.SUCCESS;
	}

	/** Takes out a stack, or puts in everything of the same kind while sneaking. */
	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (level == null || level.isClientSide() || content.amount == 0) {
			return InteractionResult.SUCCESS;
		}

		if (player.isShiftKeyDown()) {
			for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
				ItemStack stack = player.getInventory().getItem(slot);

				if (content.variant.matches(stack)) {
					add(stack);
				}
			}
		} else {
			int count = (int) Math.min(content.amount, content.variant.toStack().getMaxStackSize());
			ItemStack taken = content.variant.toStack(count);
			content.amount -= count;

			if (content.amount == 0) {
				content.variant = ItemVariant.blank();
			}

			player.getInventory().placeItemBackInInventory(taken);
		}

		sync();
		return InteractionResult.SUCCESS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("stored_items", content.amount + " / " + content.getCapacity());
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);

		if (level == null || content.amount == 0) {
			return;
		}

		int stackSize = content.variant.toStack().getMaxStackSize();

		for (long left = content.amount; left > 0; left -= stackSize) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), content.variant.toStack((int) Math.min(left, stackSize)));
		}

		content.amount = 0;
		content.variant = ItemVariant.blank();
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

package dev.mechanicalrevolution.machine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import dev.mechanicalrevolution.blockentity.machine.MachineBlockEntity;
import dev.mechanicalrevolution.registry.ModMenus;

/** The window of every machine. Its slots follow from the {@link MachineKind}. */
public class MachineMenu extends AbstractContainerMenu {
	/** Numbers the server keeps sending: progress, busy, mode and fuel. */
	public static final int DATA_COUNT = 4;
	public static final int SWITCH_MODE = 0;
	/** Distance from the top of the window to the first row of the player's items. */
	public static final int INVENTORY_Y = 118;

	/** Tells the client which window to open. */
	public record Opening(BlockPos pos, MachineKind kind) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Opening> CODEC = StreamCodec.of((buffer, opening) -> {
			buffer.writeBlockPos(opening.pos);
			buffer.writeByte(opening.kind.ordinal());
		}, buffer -> new Opening(buffer.readBlockPos(),
				MachineKind.values()[Math.floorMod(buffer.readByte(), MachineKind.values().length)]));
	}

	private final Container container;
	private final MachineKind kind;
	private final ContainerData data;
	private final BlockPos pos;

	/** A slot with the rules of its role. */
	private static final class MachineSlot extends Slot {
		private final MachineKind.Role role;

		private MachineSlot(Container container, MachineKind.Place place) {
			super(container, place.index(), place.x(), place.y());
			role = place.role();
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return role != MachineKind.Role.OUTPUT && role != MachineKind.Role.TEMPLATE
					&& container.canPlaceItem(getContainerSlot(), stack);
		}

		@Override
		public boolean mayPickup(Player player) {
			return role != MachineKind.Role.TEMPLATE;
		}
	}

	/** Used by the client. */
	public MachineMenu(int id, Inventory inventory, Opening opening) {
		this(id, inventory, new SimpleContainer(opening.kind().slotCount()), opening.kind(), new SimpleContainerData(DATA_COUNT),
				opening.pos());
	}

	/** Used by the server. */
	public MachineMenu(int id, Inventory inventory, Container container, MachineKind kind, ContainerData data, BlockPos pos) {
		super(ModMenus.MACHINE, id);
		this.container = container;
		this.kind = kind;
		this.data = data;
		this.pos = pos;

		for (MachineKind.Place place : kind.places()) {
			addSlot(new MachineSlot(container, place));
		}

		addStandardInventorySlots(inventory, 8, INVENTORY_Y);
		addDataSlots(data);
	}

	public MachineKind kind() {
		return kind;
	}

	public BlockPos pos() {
		return pos;
	}

	public double progress() {
		return data.get(0) / 1000.0;
	}

	public boolean isBusy() {
		return data.get(1) != 0;
	}

	public int mode() {
		return data.get(2);
	}

	public double fuel() {
		return data.get(3) / 1000.0;
	}

	/** The machine itself, for the tanks. */
	public @Nullable MachineBlockEntity machine(Player player) {
		return player.level().getBlockEntity(pos) instanceof MachineBlockEntity machine ? machine : null;
	}

	/** Clicking a template slot only copies the item, nothing is taken away. */
	@Override
	public void clicked(int index, int button, ClickType type, Player player) {
		if (index >= 0 && index < kind.slotCount() && kind.places().get(index).role() == MachineKind.Role.TEMPLATE) {
			ItemStack held = getCarried();
			slots.get(index).set(held.isEmpty() ? ItemStack.EMPTY : held.copyWithCount(1));
			return;
		}

		super.clicked(index, button, type, player);
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (button == SWITCH_MODE && kind.hasModes() && container instanceof MachineBlockEntity machine) {
			machine.switchMode();
			return true;
		}

		return false;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);

		if (!slot.hasItem() || !slot.mayPickup(player)) {
			return ItemStack.EMPTY;
		}

		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		int own = kind.slotCount();
		int usable = kind.templateSlot() < 0 ? own : kind.templateSlot();
		boolean moved = index < own ? moveItemStackTo(stack, own, slots.size(), true)
				: usable > 0 && moveItemStackTo(stack, 0, usable, false);

		if (!moved) {
			return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}

		if (stack.getCount() == before.getCount()) {
			return ItemStack.EMPTY;
		}

		slot.onTake(player, stack);
		return before;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}
}

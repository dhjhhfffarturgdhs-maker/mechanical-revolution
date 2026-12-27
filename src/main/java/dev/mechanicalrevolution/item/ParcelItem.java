package dev.mechanicalrevolution.item;

import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModItems;
import dev.mechanicalrevolution.warehouse.Address;
import dev.mechanicalrevolution.warehouse.Parcel;

/** A box with up to nine stacks and an address. A click opens it. */
public class ParcelItem extends Item {
	private static final String KEY = "message." + MechanicalRevolution.MOD_ID + ".parcel.";
	private static final int SHOWN_ITEMS = 5;

	public ParcelItem(Properties properties) {
		super(properties);
	}

	public static ItemStack pack(String address, List<ItemStack> content) {
		ItemStack result = new ItemStack(ModItems.PARCEL);
		result.set(ModComponents.PARCEL, new Parcel(address, content));
		return result;
	}

	/** The parcel in a stack, or null for all other items and for empty boxes. */
	public static @Nullable Parcel read(ItemStack stack) {
		return stack.is(ModItems.PARCEL) ? stack.get(ModComponents.PARCEL) : null;
	}

	/** Whether something may travel in a parcel. A parcel may not, because boxes inside boxes would never end. */
	public static boolean mayPack(ItemVariant item) {
		return item.getItem().canFitInsideContainerItems();
	}

	/** Whether a parcel may be handed out at a place. Everything without an address may, other items included. */
	public static boolean mayLeaveAt(String place, ItemVariant item) {
		Parcel parcel = item.isOf(ModItems.PARCEL) ? read(item.toStack()) : null;
		return parcel == null || parcel.address().isEmpty() || Address.matches(place, parcel.address());
	}

	/** Whether filters should treat two items alike. Parcels are compared by their address, whatever is in them. */
	public static boolean isAlike(ItemStack first, ItemStack second) {
		return ItemStack.isSameItem(first, second) && address(first).equals(address(second));
	}

	private static String address(ItemStack stack) {
		Parcel parcel = read(stack);
		return parcel == null ? "" : parcel.address();
	}

	/** One item that stands for all of its kind on a filter. */
	public static ItemStack picture(ItemStack stack) {
		Parcel parcel = read(stack);
		return parcel == null ? stack.copyWithCount(1) : pack(parcel.address(), List.of());
	}

	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack box = player.getItemInHand(hand);
		Parcel parcel = read(box);

		if (!level.isClientSide()) {
			box.shrink(1);

			if (parcel != null) {
				parcel.content().forEach(stack -> player.getInventory().placeItemBackInInventory(stack.copy()));
			}

			level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.7F);
		}

		return InteractionResult.SUCCESS;
	}

	/** Fire and cactus only destroy the box. */
	@Override
	public void onDestroyed(ItemEntity entity) {
		Parcel parcel = read(entity.getItem());

		if (parcel != null) {
			entity.getItem().remove(ModComponents.PARCEL);
			ItemUtils.onContainerDestroyed(entity, parcel.content().stream().map(ItemStack::copy).toList());
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Parcel parcel = read(stack);

		if (parcel == null) {
			return;
		}

		lines.accept(parcel.address().isEmpty() ? Component.translatable(KEY + "no_address") : Component.translatable(KEY + "address", parcel.address()));

		for (ItemStack content : parcel.content().subList(0, Math.min(SHOWN_ITEMS, parcel.content().size()))) {
			lines.accept(Component.translatable(KEY + "content", content.getCount(), content.getHoverName()));
		}

		if (parcel.content().size() > SHOWN_ITEMS) {
			lines.accept(Component.translatable(KEY + "more", parcel.content().size() - SHOWN_ITEMS));
		}
	}
}

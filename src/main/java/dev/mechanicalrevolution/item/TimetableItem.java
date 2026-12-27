package dev.mechanicalrevolution.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.rail.StationBlockEntity;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.ModComponents;

/** Clicks on stations write them down one after the other. A click on the driver's seat of a train makes it follow the list. */
public class TimetableItem extends Item {
	private static final String KEY = "message." + MechanicalRevolution.MOD_ID + ".timetable.";

	public TimetableItem(Properties properties) {
		super(properties);
	}

	public static List<String> stops(ItemStack timetable) {
		return timetable.getOrDefault(ModComponents.STOPS, List.of());
	}

	public static void setStops(ItemStack timetable, List<String> stops) {
		List<String> clean = Timetable.clean(stops);

		if (clean.isEmpty()) {
			timetable.remove(ModComponents.STOPS);
		} else {
			timetable.set(ModComponents.STOPS, clean);
		}
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();

		if (player == null || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof StationBlockEntity station)) {
			return InteractionResult.PASS;
		}

		if (!context.getLevel().isClientSide()) {
			List<String> stops = new ArrayList<>(stops(context.getItemInHand()));

			if (stops.size() >= Timetable.MOST_STOPS) {
				player.displayClientMessage(Component.translatable(KEY + "full"), true);
			} else {
				stops.add(station.givenName());
				setStops(context.getItemInHand(), stops);
				player.displayClientMessage(Component.translatable(KEY + "added", stops.size(), station.givenName()), true);
				context.getLevel().playSound(null, context.getClickedPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.3F);
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			ClientBridge.openTimetable(hand);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		List<String> stops = stops(stack);

		if (stops.isEmpty()) {
			lines.accept(Component.translatable(KEY + "empty"));
		}

		for (int index = 0; index < stops.size(); index++) {
			lines.accept(Component.literal(index + 1 + ". " + stops.get(index)));
		}
	}
}

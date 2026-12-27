package dev.mechanicalrevolution.item;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.redstone.RadioLinkBlockEntity;
import dev.mechanicalrevolution.registry.ModComponents;

/** A radio transmitter for the pocket. It sends for as long as its button is held down. */
public class RadioRemoteItem extends Item {
	private static final int LONGEST = 72000;
	private static final int FULL_SIGNAL = 15;

	public RadioRemoteItem(Properties properties) {
		super(properties);
	}

	public static int channel(ItemStack remote) {
		return remote.getOrDefault(ModComponents.CHANNEL, 1);
	}

	/** Takes over the channel of the clicked radio link. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof RadioLinkBlockEntity link)) {
			return InteractionResult.PASS;
		}

		if (!context.getLevel().isClientSide()) {
			context.getItemInHand().set(ModComponents.CHANNEL, link.value());

			if (context.getPlayer() != null) {
				context.getPlayer().displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".radio.tuned", link.value()), true);
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		level.playSound(player, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.3F, 1.4F);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return LONGEST;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
		if (level instanceof ServerLevel server) {
			RadioLinkBlockEntity.transmit(server, user.blockPosition(), channel(stack), FULL_SIGNAL);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("adjust." + MechanicalRevolution.MOD_ID + ".channel", channel(stack)));
	}
}

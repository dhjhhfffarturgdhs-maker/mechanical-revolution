package dev.mechanicalrevolution.item;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.registry.ModSounds;

/** Something made with the forge hammer. Crafting it can be heard. */
public class ForgedItem extends Item {
	/** Game time of the last strike, so that crafting a whole stack at once rings only once. */
	private static long lastStrike = Long.MIN_VALUE;

	public ForgedItem(Properties properties) {
		super(properties);
	}

	@Override
	public void onCraftedBy(ItemStack stack, Player player) {
		super.onCraftedBy(stack, player);
		Level level = player.level();

		if (!level.isClientSide() && level.getGameTime() != lastStrike) {
			lastStrike = level.getGameTime();
			float pitch = 0.9F + 0.2F * level.getRandom().nextFloat();
			level.playSound(null, player.blockPosition(), ModSounds.FORGE_HAMMER_STRIKE, SoundSource.PLAYERS, 0.5F, pitch);
		}
	}
}

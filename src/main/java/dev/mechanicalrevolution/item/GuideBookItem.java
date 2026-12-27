package dev.mechanicalrevolution.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.network.ClientBridge;

/** The encyclopedia as a book in the hand. Used on a block of this mod it opens the page about that block. */
public class GuideBookItem extends Item {
	public GuideBookItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Identifier block = BuiltInRegistries.BLOCK.getKey(context.getLevel().getBlockState(context.getClickedPos()).getBlock());
		return block.getNamespace().equals(MechanicalRevolution.MOD_ID) ? open(context.getLevel(), block.getPath()) : InteractionResult.PASS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return open(level, "");
	}

	private static InteractionResult open(Level level, String page) {
		if (level.isClientSide()) {
			ClientBridge.openGuide(page);
		}

		return InteractionResult.SUCCESS;
	}
}

package dev.mechanicalrevolution.item;

import java.util.Locale;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.power.WireCurve;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModSounds;

/** Material for coils and cables, and a wire that can be hung up between two insulators. */
public class CopperWireItem extends Item {
	private static final String MESSAGE = "message." + MechanicalRevolution.MOD_ID + ".wire.";

	public CopperWireItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();

		if (player == null || !(level.getBlockEntity(pos) instanceof InsulatorBlockEntity insulator)
				|| !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
			// Somebody who misses the second insulator must not lose the first one.
			return context.getItemInHand().get(ModComponents.FIRST_CORNER) == null ? InteractionResult.PASS : InteractionResult.FAIL;
		}

		if (!level.isClientSide()) {
			hang(level, insulator, player, context.getItemInHand());
		}

		return InteractionResult.SUCCESS;
	}

	private static void hang(Level level, InsulatorBlockEntity insulator, Player player, ItemStack wire) {
		BlockPos start = wire.get(ModComponents.FIRST_CORNER);
		BlockPos end = insulator.getBlockPos();

		if (start == null || !level.isLoaded(start) || !(level.getBlockEntity(start) instanceof InsulatorBlockEntity first)) {
			wire.set(ModComponents.FIRST_CORNER, end);
			tell(player, "started");
			return;
		}

		int pieces = player.hasInfiniteMaterials() ? Integer.MAX_VALUE : wire.getCount();
		InsulatorBlockEntity.Result result = InsulatorBlockEntity.connect(first, insulator, pieces);
		int cost = WireCurve.cost(Math.sqrt(start.distSqr(end)));

		if (result == InsulatorBlockEntity.Result.NOT_ENOUGH) {
			// The first end stays where it is, so that the player only has to fetch more wire.
			player.displayClientMessage(Component.translatable(MESSAGE + "not_enough", cost), true);
			return;
		}

		wire.remove(ModComponents.FIRST_CORNER);
		tell(player, result.name().toLowerCase(Locale.ROOT));

		if (result == InsulatorBlockEntity.Result.DONE) {
			level.playSound(null, end, ModSounds.SCREW, SoundSource.BLOCKS, 0.6F, 1.4F);

			if (!player.hasInfiniteMaterials()) {
				wire.shrink(cost);
			}
		}
	}

	/** A click into the air lets go of the first end. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack wire = player.getItemInHand(hand);

		if (wire.get(ModComponents.FIRST_CORNER) == null) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			wire.remove(ModComponents.FIRST_CORNER);
			tell(player, "same");
		}

		return InteractionResult.SUCCESS;
	}

	private static void tell(Player player, String message) {
		player.displayClientMessage(Component.translatable(MESSAGE + message), true);
	}
}

package dev.mechanicalrevolution.item;

import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import dev.mechanicalrevolution.construction.Construction;
import dev.mechanicalrevolution.construction.Plan;
import dev.mechanicalrevolution.construction.Site;
import dev.mechanicalrevolution.registry.ModComponents;

/**
 * Copies buildings. Two clicks mark the corners of the original, another one chooses the place for the copy. A building
 * machine does the rest; in creative mode a click into the air is enough.
 */
public class BlueprintItem extends Item {
	private static final String KEY = "message." + MechanicalRevolution.MOD_ID + ".blueprint.";

	public BlueprintItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();

		if (player == null) {
			return InteractionResult.PASS;
		}

		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}

		ItemStack sheet = context.getItemInHand();

		if (player.isSecondaryUseActive()) {
			forget(sheet, player);
			return InteractionResult.SUCCESS;
		}

		BlockPos pos = context.getClickedPos();
		Plan plan = sheet.get(ModComponents.PLAN);

		if (plan != null) {
			sheet.set(ModComponents.SITE, Site.inFrontOf(plan, pos.relative(context.getClickedFace()), context.getHorizontalDirection()));
			tell(player, "placed");
		} else if (sheet.get(ModComponents.FIRST_CORNER) == null) {
			sheet.set(ModComponents.FIRST_CORNER, pos.immutable());
			tell(player, "first");
		} else {
			copy(level, sheet, pos, player, context);
		}

		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.1F);
		return InteractionResult.SUCCESS;
	}

	private static void copy(ServerLevel level, ItemStack sheet, BlockPos pos, Player player, UseOnContext context) {
		Plan.Outcome outcome = Plan.capture(level, sheet.get(ModComponents.FIRST_CORNER), pos, context.getHorizontalDirection());
		sheet.remove(ModComponents.FIRST_CORNER);

		if (outcome.plan() == null) {
			tell(player, outcome.problem());
		} else {
			sheet.set(ModComponents.PLAN, outcome.plan());
			tell(player, "copied", outcome.plan().count());
		}
	}

	/** Gives up the last thing that was chosen: a corner, the place of the copy or the plan itself. */
	private static void forget(ItemStack sheet, Player player) {
		if (sheet.remove(ModComponents.FIRST_CORNER) != null) {
			tell(player, "no_corner");
		} else if (sheet.remove(ModComponents.SITE) != null) {
			tell(player, "no_site");
		} else if (sheet.remove(ModComponents.PLAN) != null) {
			tell(player, "cleared");
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack sheet = player.getItemInHand(hand);

		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}

		if (player.isSecondaryUseActive()) {
			forget(sheet, player);
			return InteractionResult.SUCCESS;
		}

		Plan plan = sheet.get(ModComponents.PLAN);
		Site site = sheet.get(ModComponents.SITE);

		if (plan == null) {
			tell(player, "how_to_copy");
		} else if (site == null) {
			tell(player, "how_to_place");
		} else if (!player.hasInfiniteMaterials()) {
			tell(player, "how_to_build");
		} else {
			Construction construction = new Construction(plan, site);
			int left = construction.finish(server, player);
			var middle = site.space(plan).getCenter();
			server.sendParticles(ParticleTypes.CLOUD, middle.x, middle.y, middle.z, 60, 2, 2, 2, 0.05);
			tell(player, left == 0 ? "built" : "built_partly", left);
		}

		return InteractionResult.SUCCESS;
	}

	private static void tell(Player player, String message, Object... values) {
		player.displayClientMessage(Component.translatable(KEY + message, values), true);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Plan plan = stack.get(ModComponents.PLAN);
		Site site = stack.get(ModComponents.SITE);

		if (plan == null) {
			lines.accept(Component.translatable(KEY + "empty_sheet"));
			return;
		}

		BlockPos size = plan.size(0);
		lines.accept(Component.translatable(KEY + "size", size.getX(), size.getY(), size.getZ()));
		lines.accept(Component.translatable(KEY + "count", plan.count()));

		if (site != null) {
			lines.accept(Component.translatable(KEY + "site", site.corner().getX(), site.corner().getY(), site.corner().getZ()));
		}
	}
}

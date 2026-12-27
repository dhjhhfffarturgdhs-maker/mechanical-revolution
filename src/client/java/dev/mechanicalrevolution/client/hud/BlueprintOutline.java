package dev.mechanicalrevolution.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import dev.mechanicalrevolution.construction.Plan;
import dev.mechanicalrevolution.construction.Site;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModItems;

/** Shows players with a blueprint in their hands what they are about to copy and where the copy will stand. */
public final class BlueprintOutline {
	private static final int CHOOSING = 0xFFFFB53A;
	private static final int TOO_LARGE = 0xFFE0603C;
	private static final int CHOSEN = 0xFF5BC8F0;
	private static final int POSSIBLE = 0x805BC8F0;

	private BlueprintOutline() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			LocalPlayer player = minecraft.player;

			if (player == null || minecraft.isPaused()) {
				return;
			}

			for (InteractionHand hand : InteractionHand.values()) {
				if (player.getItemInHand(hand).is(ModItems.BLUEPRINT)) {
					show(minecraft, player, player.getItemInHand(hand));
					return;
				}
			}
		});
	}

	private static void show(Minecraft minecraft, LocalPlayer player, ItemStack sheet) {
		Plan plan = sheet.get(ModComponents.PLAN);
		Site site = sheet.get(ModComponents.SITE);
		BlockPos first = sheet.get(ModComponents.FIRST_CORNER);
		BlockHitResult hit = minecraft.hitResult instanceof BlockHitResult found && found.getType() == HitResult.Type.BLOCK ? found : null;

		if (plan == null) {
			if (first != null) {
				chosen(first, hit == null ? first : hit.getBlockPos());
			}

			return;
		}

		if (site != null) {
			outline(site.space(plan), CHOSEN);
		} else if (hit != null) {
			Direction look = player.getDirection();
			outline(Site.inFrontOf(plan, hit.getBlockPos().relative(hit.getDirection()), look).space(plan), POSSIBLE);
		}
	}

	private static void chosen(BlockPos first, BlockPos second) {
		AABB space = new AABB(Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()), Math.min(first.getZ(), second.getZ()),
				Math.max(first.getX(), second.getX()) + 1, Math.max(first.getY(), second.getY()) + 1, Math.max(first.getZ(), second.getZ()) + 1);
		double longest = Math.max(space.maxX - space.minX, Math.max(space.maxY - space.minY, space.maxZ - space.minZ));
		outline(space, longest > Plan.LONGEST ? TOO_LARGE : CHOOSING);
	}

	private static void outline(AABB space, int color) {
		Gizmos.cuboid(space.inflate(0.01), GizmoStyle.stroke(color, 3.0F));
	}
}

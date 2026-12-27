package dev.mechanicalrevolution.item;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.entity.WeldEntity;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Welds blocks together so that movers take them along. Two clicks mark the corners of the welded space, a click while
 * sneaking cuts a weld open.
 */
public class WelderItem extends Item {
	public WelderItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		BlockPos pos = context.getClickedPos();

		if (player == null || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
			return InteractionResult.FAIL;
		}

		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}

		ItemStack welder = context.getItemInHand();
		String message;

		if (player.isSecondaryUseActive()) {
			List<WeldEntity> welds = level.getEntitiesOfClass(WeldEntity.class, new AABB(pos), weld -> weld.contains(pos));
			welds.forEach(WeldEntity::discard);
			welder.remove(ModComponents.FIRST_CORNER);
			message = welds.isEmpty() ? "nothing" : "cut";
		} else {
			BlockPos first = welder.get(ModComponents.FIRST_CORNER);

			if (first == null) {
				welder.set(ModComponents.FIRST_CORNER, pos.immutable());
				message = "first";
			} else {
				welder.remove(ModComponents.FIRST_CORNER);
				int size = Math.max(Math.abs(first.getX() - pos.getX()), Math.max(Math.abs(first.getY() - pos.getY()),
						Math.abs(first.getZ() - pos.getZ()))) + 1;

				if (size > WeldEntity.MAX_SIZE) {
					message = "too_large";
				} else {
					level.addFreshEntity(new WeldEntity(level, first, pos));
					spark(level, first);
					spark(level, pos);
					message = "welded";
				}
			}
		}

		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".welder." + message), true);
		return InteractionResult.SUCCESS;
	}

	private static void spark(ServerLevel level, BlockPos pos) {
		level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.2);
		level.playSound(null, pos, ModSounds.STEAM, SoundSource.PLAYERS, 0.4F, 1.6F);
	}
}

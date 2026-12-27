package dev.mechanicalrevolution.item;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.logistics.ConveyorBlockEntity;
import dev.mechanicalrevolution.logistics.ArmPoint;
import dev.mechanicalrevolution.registry.ModComponents;

/**
 * A mechanical arm that has not been placed yet. Clicking containers and conveyors teaches it where to take and where to put
 * items: the first click makes a source, the second one a target, the third one forgets the place.
 */
public class ArmItem extends BlockItem {
	private static final int MAX_POINTS = 16;

	public ArmItem(Block block, Properties properties) {
		super(block, properties);
	}

	/** Whether an arm can learn the clicked block, because something can be put in or taken out there. */
	static boolean isPlace(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		return context.getPlayer() != null && !context.getPlayer().isSecondaryUseActive() && (level.getBlockEntity(pos) instanceof ConveyorBlockEntity
				|| ItemStorage.SIDED.find(level, pos, context.getClickedFace()) != null);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		Player player = context.getPlayer();

		if (!isPlace(context)) {
			return super.useOn(context);
		}

		if (!level.isClientSide()) {
			List<ArmPoint> points = new ArrayList<>(context.getItemInHand().getOrDefault(ModComponents.ARM_POINTS, List.of()));
			ArmPoint known = points.stream().filter(point -> point.pos().equals(pos)).findFirst().orElse(null);
			String message;

			if (known == null) {
				if (points.size() >= MAX_POINTS) {
					return InteractionResult.FAIL;
				}

				points.add(new ArmPoint(pos.immutable(), context.getClickedFace(), false));
				message = "source";
			} else if (!known.target()) {
				points.set(points.indexOf(known), new ArmPoint(known.pos(), context.getClickedFace(), true));
				message = "target";
			} else {
				points.remove(known);
				message = "forgotten";
			}

			context.getItemInHand().set(ModComponents.ARM_POINTS, List.copyOf(points));
			player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".arm." + message), true);
		}

		return InteractionResult.SUCCESS;
	}
}

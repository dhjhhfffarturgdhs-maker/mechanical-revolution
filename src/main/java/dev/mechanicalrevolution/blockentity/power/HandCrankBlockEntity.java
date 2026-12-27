package dev.mechanicalrevolution.blockentity.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.power.HandCrank;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Turned by holding the use key. Sneaking turns it the other way. */
public class HandCrankBlockEntity extends KineticBlockEntity implements ServerTicking, Usable {
	private final HandCrank crank = new HandCrank();

	public HandCrankBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.HAND_CRANK, pos, state);
	}

	@Override
	public TorqueSource torqueSource() {
		return crank;
	}

	@Override
	public void serverTick(ServerLevel level) {
		crank.tick();
	}

	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (level != null && !level.isClientSide()) {
			if (player.getFoodData().getFoodLevel() <= 4 && !player.hasInfiniteMaterials()) {
				return InteractionResult.PASS; // Too hungry for hard work.
			}

			crank.turn(player.isShiftKeyDown() ? -1 : 1);
			player.causeFoodExhaustion(0.04F);
		}

		return InteractionResult.SUCCESS;
	}
}

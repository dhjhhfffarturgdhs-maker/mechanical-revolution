package dev.mechanicalrevolution.blockentity.machine;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.entity.FakePlayer;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/** A mechanical hand. It uses the item it holds like a player would, or hits with it. A redstone signal stops it. */
public class DeployerBlockEntity extends MachineBlockEntity implements RedstoneListener {
	/** Second mode: hit whatever stands in front. */
	public static final int HIT = 1;
	private static final double TICKS = 30;
	private static final double REACH = 0.5;

	private boolean stopped;
	private boolean acted;

	public DeployerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DEPLOYER, pos, state, MachineKind.DEPLOYER);
	}

	@Override
	protected Direction outputSide(Direction front) {
		return front.getOpposite();
	}

	@Override
	public void onRedstone(boolean powered) {
		stopped = powered;
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		if (stopped || getItem(0).isEmpty() && mode() != HIT) {
			progress = 0;
			acted = false;
			return false;
		}

		progress += rate / TICKS;

		if (!acted && progress >= REACH) {
			acted = true;
			act(level);
		}

		if (progress >= 1.0) {
			progress = 0;
			acted = false;
		}

		return true;
	}

	private void act(ServerLevel level) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		BlockPos target = worldPosition.relative(front);
		FakePlayer hand = FakePlayer.get(level);
		Vec3 eye = worldPosition.getCenter().add(front.getStepX() * 0.6, front.getStepY() * 0.6, front.getStepZ() * 0.6);
		hand.setPos(eye.x, eye.y - hand.getEyeHeight(), eye.z);
		hand.setYRot(front.toYRot());
		hand.setXRot(-90.0F * front.getStepY());
		hand.setItemInHand(InteractionHand.MAIN_HAND, getItem(0));

		if (mode() == HIT) {
			hit(level, hand, target);
		} else {
			use(level, hand, target, front);
		}

		setItem(0, hand.getMainHandItem());
		hand.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		collect(level, hand);
		level.playSound(null, worldPosition, ModSounds.CLUNK, SoundSource.BLOCKS, 0.3F, 1.5F);
	}

	private static void hit(ServerLevel level, FakePlayer hand, BlockPos target) {
		List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, new AABB(target).inflate(0.3),
				victim -> victim.isAlive() && !(victim instanceof Player));

		if (!victims.isEmpty()) {
			hand.attack(victims.getFirst());
		}
	}

	/** Tries the entity first, then the block and finally the item itself, in the same order as the use key. */
	private static void use(ServerLevel level, FakePlayer hand, BlockPos target, Direction front) {
		List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, new AABB(target),
				entity -> entity.isAlive() && !(entity instanceof Player));

		if (!entities.isEmpty() && hand.interactOn(entities.getFirst(), InteractionHand.MAIN_HAND).consumesAction()) {
			return;
		}

		ItemStack held = hand.getMainHandItem();
		BlockPos clicked = level.getBlockState(target).isAir() ? target.relative(front) : target;
		BlockHitResult place = new BlockHitResult(clicked.getCenter(), front.getOpposite(), clicked, false);
		InteractionResult result = hand.gameMode.useItemOn(hand, level, held, InteractionHand.MAIN_HAND, place);

		if (!result.consumesAction()) {
			hand.gameMode.useItem(hand, level, held, InteractionHand.MAIN_HAND);
		}
	}

	/** Takes everything the hand has received, for example a filled bucket. */
	private void collect(ServerLevel level, FakePlayer hand) {
		Inventory pockets = hand.getInventory();

		for (int slot = 0; slot < pockets.getContainerSize(); slot++) {
			ItemStack found = pockets.removeItemNoUpdate(slot);

			if (!found.isEmpty()) {
				outputOrDrop(level, found);
			}
		}
	}
}

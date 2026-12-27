package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.block.logistics.ChuteBlock;
import dev.mechanicalrevolution.block.redstone.DirectedDeviceBlock;
import dev.mechanicalrevolution.block.redstone.RadioLinkBlock;
import dev.mechanicalrevolution.blockentity.logistics.CatapultBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ContainerBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.ContentSensorBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.RadioLinkBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.TimerRelayBlockEntity;
import dev.mechanicalrevolution.item.RadioRemoteItem;
import dev.mechanicalrevolution.logistics.ArmPoint;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModItems;

/** Redstone devices, containers, the catapult, the wind of fans and clicks with tools. */
public class DeviceGameTest {
	private static final BlockPos POS = new BlockPos(2, 2, 2);

	private static InteractionResult click(GameTestHelper helper, BlockPos pos, ItemStack held) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		BlockPos at = helper.absolutePos(pos);
		return UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
	}

	private static BlockState directed(Block device) {
		return device.defaultBlockState().setValue(DirectedDeviceBlock.FACING, Direction.SOUTH);
	}

	private static void motor(GameTestHelper helper, BlockPos pos, Direction front, int rpm) {
		helper.setBlock(pos, ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, front));
		helper.getBlockEntity(pos, CreativeMotorBlockEntity.class).setValue(rpm);
	}

	@GameTest
	public void wrenchGoesBeforeTheWindow(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.RADIO_LINK);
		InteractionResult result = click(helper, POS, new ItemStack(ModItems.WRENCH));
		helper.assertTrue(result.consumesAction(), "the wrench did nothing");
		helper.assertBlockProperty(POS, RadioLinkBlock.RECEIVING, true);
		helper.succeed();
	}

	@GameTest
	public void armsLearnChestsWithoutOpeningThem(GameTestHelper helper) {
		helper.setBlock(POS, Blocks.CHEST);
		ItemStack arm = new ItemStack(ModBlocks.MECHANICAL_ARM);
		helper.assertTrue(click(helper, POS, arm).consumesAction(), "the chest was not learned");
		List<ArmPoint> points = arm.getOrDefault(ModComponents.ARM_POINTS, List.of());
		helper.assertTrue(points.size() == 1 && points.getFirst().pos().equals(helper.absolutePos(POS)), "wrong place");
		helper.assertTrue(click(helper, POS, new ItemStack(Items.STICK)) == InteractionResult.PASS, "other items must not be affected");
		helper.succeed();
	}

	@GameTest
	public void radioCarriesTheSignal(GameTestHelper helper) {
		BlockPos receiver = POS.south(4);
		helper.setBlock(POS, ModBlocks.RADIO_LINK);
		helper.setBlock(receiver, ModBlocks.RADIO_LINK.defaultBlockState().setValue(RadioLinkBlock.RECEIVING, true));
		helper.setBlock(receiver.east(), ModBlocks.INDUSTRIAL_LAMP);
		helper.getBlockEntity(POS, RadioLinkBlockEntity.class).setValue(77);
		helper.getBlockEntity(receiver, RadioLinkBlockEntity.class).setValue(77);
		helper.setBlock(POS.west(), Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(5, () -> {
			helper.assertBlockProperty(receiver, RadioLinkBlock.POWER, 15);
			helper.assertBlockProperty(receiver.east(), BlockStateProperties.LIT, true);
			helper.setBlock(POS.west(), Blocks.AIR);
		});
		helper.runAfterDelay(20, () -> {
			helper.assertBlockProperty(receiver, RadioLinkBlock.POWER, 0);
			helper.succeed();
		});
	}

	@GameTest
	public void remoteControlTakesTheChannel(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.RADIO_LINK.defaultBlockState().setValue(RadioLinkBlock.RECEIVING, true));
		helper.getBlockEntity(POS, RadioLinkBlockEntity.class).setValue(42);
		ItemStack remote = new ItemStack(ModItems.RADIO_REMOTE);
		click(helper, POS, remote);
		helper.assertTrue(RadioRemoteItem.channel(remote) == 42, "the remote did not learn the channel");
		RadioLinkBlockEntity.transmit(helper.getLevel(), helper.absolutePos(POS.above()), 42, 15);
		helper.runAfterDelay(2, () -> {
			helper.assertBlockProperty(POS, RadioLinkBlock.POWER, 15);
			helper.succeed();
		});
	}

	@GameTest
	public void latchRemembers(GameTestHelper helper) {
		helper.setBlock(POS.below(), Blocks.STONE);
		helper.setBlock(POS, directed(ModBlocks.TOGGLE_LATCH));
		helper.setBlock(POS.north(), Blocks.REDSTONE_BLOCK);
		helper.assertBlockProperty(POS, DirectedDeviceBlock.LIT, true);
		helper.setBlock(POS.north(), Blocks.AIR);
		helper.assertBlockProperty(POS, DirectedDeviceBlock.LIT, true);
		helper.setBlock(POS.north(), Blocks.REDSTONE_BLOCK);
		helper.assertBlockProperty(POS, DirectedDeviceBlock.LIT, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void timerKeepsTheSignal(GameTestHelper helper) {
		helper.setBlock(POS, directed(ModBlocks.TIMER_RELAY));
		helper.getBlockEntity(POS, TimerRelayBlockEntity.class).setValue(10);
		helper.setBlock(POS.south(), ModBlocks.INDUSTRIAL_LAMP);
		helper.setBlock(POS.north(), Blocks.REDSTONE_BLOCK);
		helper.setBlock(POS.north(), Blocks.AIR);
		helper.runAfterDelay(14, () -> helper.assertBlockProperty(POS.south(), BlockStateProperties.LIT, true));
		helper.runAfterDelay(30, () -> {
			helper.assertBlockProperty(POS.south(), BlockStateProperties.LIT, false);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void chutesPassItemsDown(GameTestHelper helper) {
		helper.setBlock(POS, Blocks.CHEST);
		helper.setBlock(POS.above(), ModBlocks.CHUTE);
		helper.setBlock(POS.above(2), ModBlocks.CHUTE);
		helper.setBlock(POS.above(3), Blocks.CHEST);
		helper.getBlockEntity(POS.above(3), ChestBlockEntity.class).setItem(4, new ItemStack(Items.IRON_INGOT, 64));
		helper.succeedWhen(() -> {
			int arrived = 0;
			ChestBlockEntity chest = helper.getBlockEntity(POS, ChestBlockEntity.class);

			for (int slot = 0; slot < chest.getContainerSize(); slot++) {
				arrived += chest.getItem(slot).getCount();
			}

			helper.assertTrue(arrived == 64, "only " + arrived + " ingots have arrived");
		});
	}

	@GameTest(maxTicks = 60)
	public void signalsCloseTheFlap(GameTestHelper helper) {
		helper.setBlock(POS, Blocks.CHEST);
		helper.setBlock(POS.above(), ModBlocks.CHUTE);
		helper.setBlock(POS.above().west(), Blocks.REDSTONE_BLOCK);
		helper.assertBlockProperty(POS.above(), ChuteBlock.POWERED, true);
		helper.setBlock(POS.above(2), Blocks.CHEST);
		helper.getBlockEntity(POS.above(2), ChestBlockEntity.class).setItem(0, new ItemStack(Items.COAL, 5));
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(helper.getBlockEntity(POS, ChestBlockEntity.class).isEmpty(), "the closed flap let something through");
			helper.succeed();
		});
	}

	@GameTest
	public void containersKeepTheirContent(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.STEEL_CONTAINER);
		ContainerBlockEntity container = helper.getBlockEntity(POS, ContainerBlockEntity.class);

		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			container.setItem(slot, new ItemStack(Items.COAL, 64));
		}

		BlockPos at = helper.absolutePos(POS);
		int signal = helper.getBlockState(POS).getAnalogOutputSignal(helper.getLevel(), at, Direction.NORTH);
		helper.assertTrue(container.getContainerSize() == 54 && signal == 15, "a full container gives " + signal);
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void catapultHitsItsTarget(GameTestHelper helper) {
		BlockPos start = new BlockPos(1, 2, 1);

		for (int step = 0; step < 7; step++) {
			helper.setBlock(start.south(step), Blocks.STONE);
		}

		helper.setBlock(start, ModBlocks.CATAPULT.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.SOUTH));
		helper.getBlockEntity(start, CatapultBlockEntity.class).setValue(5);
		motor(helper, start.east(), Direction.WEST, 128);
		Vec3 plate = Vec3.atCenterOf(helper.absolutePos(start.above()));
		ItemEntity item = new ItemEntity(helper.getLevel(), plate.x, plate.y, plate.z, new ItemStack(Items.BRICK));
		item.setDeltaMovement(Vec3.ZERO);
		helper.getLevel().addFreshEntity(item);
		helper.succeedWhen(() -> {
			double way = item.getZ() - plate.z;
			helper.assertTrue(item.onGround() && way > 3.5 && way < 6.5, "it lies " + way + " blocks away");
		});
	}

	@GameTest(maxTicks = 400)
	public void windFromAFireSmokesFood(GameTestHelper helper) {
		BlockPos fan = new BlockPos(3, 2, 1);
		helper.setBlock(fan, ModBlocks.FAN.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.SOUTH));
		motor(helper, fan.north(), Direction.SOUTH, 128);
		helper.setBlock(fan.south(), Blocks.CAMPFIRE);
		helper.setBlock(fan.south(2).below(), Blocks.STONE);
		helper.setBlock(fan.south(3).below(), Blocks.STONE);
		helper.setBlock(fan.south(4), Blocks.STONE);
		Vec3 place = Vec3.atCenterOf(helper.absolutePos(fan.south(3)));
		ItemEntity meat = new ItemEntity(helper.getLevel(), place.x, place.y, place.z, new ItemStack(Items.BEEF, 8));
		meat.setDeltaMovement(Vec3.ZERO);
		helper.getLevel().addFreshEntity(meat);
		helper.succeedWhen(() -> {
			List<ItemEntity> found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(fan.south(3))).inflate(1.5),
					entity -> entity.getItem().is(Items.COOKED_BEEF));
			helper.assertTrue(found.stream().mapToInt(entity -> entity.getItem().getCount()).sum() == 8, "the meat is still raw");
		});
	}

	@GameTest(maxTicks = 60)
	public void sensorWatchesTheChest(GameTestHelper helper) {
		helper.setBlock(POS, Blocks.CHEST);
		helper.setBlock(POS.south(), directed(ModBlocks.CONTENT_SENSOR));
		ChestBlockEntity chest = helper.getBlockEntity(POS, ChestBlockEntity.class);
		helper.getBlockEntity(POS.south(), ContentSensorBlockEntity.class).setValue(50);

		for (int slot = 0; slot < 14; slot++) {
			chest.setItem(slot, new ItemStack(Items.STONE, 64));
		}

		helper.runAfterDelay(10, () -> {
			helper.assertBlockProperty(POS.south(), BlockStateProperties.LIT, true);
			chest.setItem(0, ItemStack.EMPTY);
		});
		helper.runAfterDelay(20, () -> {
			helper.assertBlockProperty(POS.south(), BlockStateProperties.LIT, false);
			click(helper, POS.south(), new ItemStack(ModItems.WRENCH));
		});
		helper.runAfterDelay(30, () -> {
			helper.assertBlockProperty(POS.south(), BlockStateProperties.LIT, true);
			helper.succeed();
		});
	}
}

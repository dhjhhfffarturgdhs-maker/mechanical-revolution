package dev.mechanicalrevolution.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;

/** Uses the wrench and the lamp the way a player would. */
public class ToolGameTest {
	private static final BlockPos POS = new BlockPos(2, 2, 2);

	private static Player playerWithWrench(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH));
		return player;
	}

	@GameTest
	public void wrenchTurnsBeams(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.STEEL_TRUSS);
		helper.assertBlockProperty(POS, BlockStateProperties.AXIS, Direction.Axis.Y);
		helper.useBlock(POS, playerWithWrench(helper));
		helper.assertTrue(helper.getBlockState(POS).getValue(BlockStateProperties.AXIS) != Direction.Axis.Y,
				"the beam did not turn");
		helper.succeed();
	}

	@GameTest
	public void wrenchMovesGrates(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.STEEL_GRATE);
		helper.useBlock(POS, playerWithWrench(helper));
		helper.assertBlockProperty(POS, BlockStateProperties.HALF, Half.TOP);
		helper.succeed();
	}

	@GameTest
	public void wrenchLeavesOtherBlocksAlone(GameTestHelper helper) {
		helper.setBlock(POS, Blocks.PISTON);
		var before = helper.getBlockState(POS);
		helper.useBlock(POS, playerWithWrench(helper));
		helper.assertTrue(helper.getBlockState(POS) == before, "pistons must not be turned");
		helper.succeed();
	}

	@GameTest
	public void sneakingPicksBlocksUp(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.BRASS_CASING);
		Player player = playerWithWrench(helper);
		player.setShiftKeyDown(true);
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Blocks.AIR, POS);
		helper.assertTrue(player.getInventory().contains(new ItemStack(ModBlocks.BRASS_CASING)),
				"the casing should be in the inventory");
		helper.succeed();
	}

	@GameTest
	public void lampFollowsRedstoneAndCanBeInverted(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.INDUSTRIAL_LAMP);
		helper.assertBlockProperty(POS, BlockStateProperties.LIT, false);
		helper.setBlock(POS.below(), Blocks.REDSTONE_BLOCK);
		helper.assertBlockProperty(POS, BlockStateProperties.LIT, true);

		helper.useBlock(POS, playerWithWrench(helper));
		helper.assertBlockProperty(POS, BlockStateProperties.INVERTED, true);
		helper.assertBlockProperty(POS, BlockStateProperties.LIT, false);

		helper.setBlock(POS.below(), Blocks.STONE);
		helper.assertBlockProperty(POS, BlockStateProperties.LIT, true);
		helper.succeed();
	}
}

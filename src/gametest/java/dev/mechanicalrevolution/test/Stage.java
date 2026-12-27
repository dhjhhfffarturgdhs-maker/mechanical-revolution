package dev.mechanicalrevolution.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;

import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.registry.DecorBlocks;
import dev.mechanicalrevolution.registry.ModBlocks;

/** What all tests in a real game window need. */
@SuppressWarnings("UnstableApiUsage")
final class Stage {
	private static final int COLUMNS = 20;
	/** Buttons that close a window or open another one. */
	private static final Set<String> LEADS_AWAY = Set.of("screen.mechanical_revolution.settings.done", "screen.mechanical_revolution.monitor.large",
			"aircraft.mechanical_revolution.board");

	private Stage() {
	}

	/** A larger window, empty hands, the sun high in the sky and no messages in the picture. */
	static void prepare(ClientGameTestContext context, TestServerContext server, String mode) {
		context.getInput().resizeWindow(1280, 720);
		server.runCommand("gamemode " + mode + " @a");
		server.runCommand("time set noon");
		server.runCommand("clear @a");
		context.waitTicks(5);
		context.runOnClient(minecraft -> minecraft.gui.getChat().clearMessages(true));
	}

	static List<Block> allBlocks() {
		List<Block> blocks = new ArrayList<>(ModBlocks.all());
		blocks.addAll(DecorBlocks.all());
		return blocks;
	}

	/** Where a block stands in the exhibition. */
	static BlockPos place(int index) {
		return new BlockPos(index % COLUMNS * 2, -58, index / COLUMNS * 2);
	}

	/** Puts every block of the mod somewhere on the meadow. */
	static void exhibit(TestServerContext context) {
		context.runOnServer(server -> {
			List<Block> blocks = allBlocks();

			for (int index = 0; index < blocks.size(); index++) {
				server.overworld().setBlock(place(index), blocks.get(index).defaultBlockState(), Block.UPDATE_ALL);
			}
		});
	}

	/** Builds a picture of the encyclopedia and fills all accumulators and tanks. */
	static void build(TestServerContext context, String scene, BlockPos corner) {
		context.runOnServer(server -> {
			ServerLevel level = server.overworld();

			for (GuideGameTest.Placed placed : GuideGameTest.scene(scene, corner)) {
				if (placed.state().is(Blocks.WATER)) {
					continue; // It would flow over the whole meadow.
				}

				if (placed.state().is(BlockTags.RAILS) && level.getBlockState(placed.pos().below()).isAir()) {
					level.setBlock(placed.pos().below(), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_ALL);
				}

				level.setBlock(placed.pos(), placed.state(), Block.UPDATE_ALL);
			}

			InsulatorBlockEntity last = null;

			for (GuideGameTest.Placed placed : GuideGameTest.scene(scene, corner)) {
				if (level.getBlockEntity(placed.pos()) instanceof AccumulatorBlockEntity battery) {
					battery.charge(battery.capacity());
				} else if (level.getBlockEntity(placed.pos()) instanceof TankBlockEntity tank) {
					tank.demonstrate();
				} else if (level.getBlockEntity(placed.pos()) instanceof InsulatorBlockEntity insulator) {
					if (last != null) {
						InsulatorBlockEntity.connect(last, insulator, Integer.MAX_VALUE);
					}

					last = insulator;
				}
			}
		});
	}

	/** Clicks a block with whatever the player holds. */
	static void click(ClientGameTestContext context, BlockPos pos) {
		context.runOnClient(minecraft -> minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false)));
	}

	/** Presses every button of the open window once, except those that lead somewhere else. */
	static void pressEverything(ClientGameTestContext context) {
		int count = context.computeOnClient(minecraft -> minecraft.screen == null ? 0 : minecraft.screen.children().size());

		for (int index = 0; index < count; index++) {
			int number = index;
			context.runOnClient(minecraft -> press(minecraft.screen, number));
			context.waitTick();
		}
	}

	private static void press(Screen screen, int number) {
		if (screen != null && number < screen.children().size() && screen.children().get(number) instanceof Button button && button.active) {
			String text = button.getMessage().getString();

			if (!text.equals("?") && LEADS_AWAY.stream().noneMatch(key -> text.equals(Component.translatable(key).getString()))) {
				button.onPress(new MouseButtonInfo(0, 0));
			}
		}
	}

	/** Closes the open window like the escape key. */
	static void close(ClientGameTestContext context) {
		context.runOnClient(Stage::closeWindow);
		context.waitTicks(2);
	}

	private static void closeWindow(Minecraft minecraft) {
		if (minecraft.screen != null) {
			minecraft.screen.onClose();
		}
	}

	static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}

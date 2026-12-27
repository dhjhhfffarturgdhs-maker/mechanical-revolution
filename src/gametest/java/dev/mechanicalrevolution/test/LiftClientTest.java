package dev.mechanicalrevolution.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.motion.LinearMoverBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.entity.ContraptionEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Stands on the platform of a lift while it moves. The player must neither fall through it nor be left behind nor get hurt. */
@SuppressWarnings("UnstableApiUsage")
public class LiftClientTest implements FabricClientGameTest {
	private static final BlockPos WINCH = new BlockPos(0, -48, 0);
	private static final int GROUND = -60;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			Stage.prepare(context, world.getServer(), "survival");
			world.getServer().runOnServer(server -> build(server.overworld()));
			world.getServer().runCommand("tp @a 0.5 " + (GROUND + 1) + " 0.5 0 0");
			context.waitTicks(40);
			ride(context, world.getServer(), GROUND + 8, "up");
			ride(context, world.getServer(), GROUND + 1, "down");
			ride(context, world.getServer(), GROUND + 5, "up again");
		}
	}

	private static void build(ServerLevel level) {
		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-1, GROUND, -1), new BlockPos(1, GROUND, 1))) {
			level.setBlock(pos.immutable(), ModBlocks.STEEL_TRUSS.defaultBlockState(), Block.UPDATE_ALL);
		}

		level.setBlock(WINCH, ModBlocks.WINCH.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
		level.setBlock(WINCH.east(), ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.WEST), Block.UPDATE_ALL);

		if (level.getBlockEntity(WINCH) instanceof LinearMoverBlockEntity winch && level.getBlockEntity(WINCH.east()) instanceof CreativeMotorBlockEntity motor) {
			winch.switchMode();
			winch.call(GROUND + 1);
			motor.setValue(128);
		}
	}

	/** Distance between the feet of the player and the platform below them as he sees it. */
	private static double gap(Minecraft minecraft) {
		double gap = 0;

		for (Entity entity : minecraft.level.entitiesForRendering()) {
			if (entity instanceof ContraptionEntity lift) {
				gap = Math.abs(minecraft.player.getY() - lift.frame().position().y() - 0.5);
			}
		}

		return gap;
	}

	/** Where player and platform are on both sides. */
	private static String describe(ClientGameTestContext context, TestServerContext world) {
		String here = context.computeOnClient(minecraft -> {
			StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "player %.3f speed %.3f standing %b", minecraft.player.getY(),
					minecraft.player.getDeltaMovement().y, minecraft.player.onGround()));

			for (Entity entity : minecraft.level.entitiesForRendering()) {
				if (entity instanceof ContraptionEntity lift) {
					text.append(String.format(Locale.ROOT, ", platform %.3f", lift.frame().position().y() + 0.5));
				}
			}

			return text.append(minecraft.level.getBlockState(minecraft.player.blockPosition().below()).isAir() ? "" : ", blocks").toString();
		});
		return here + world.computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			StringBuilder text = new StringBuilder(String.format(Locale.ROOT, " | player %.3f fallen %.3f", player.getY(), player.fallDistance));

			for (ContraptionEntity lift : server.overworld().getEntitiesOfClass(ContraptionEntity.class, player.getBoundingBox().inflate(30))) {
				text.append(String.format(Locale.ROOT, ", platform %.3f", lift.frame().position().y() + 0.5));
			}

			return text.toString();
		});
	}

	/** Calls the lift to a floor. The top of its platform ends up at this height. */
	private static void ride(ClientGameTestContext context, TestServerContext world, int floor, String way) {
		world.runOnServer(server -> {
			if (server.overworld().getBlockEntity(WINCH) instanceof LinearMoverBlockEntity winch) {
				winch.call(floor);
			}
		});
		float health = 20;
		double worst = 0;
		List<String> trace = new ArrayList<>();

		for (int tick = 0; tick < 160; tick++) {
			trace.add(tick + ": " + describe(context, world));
			context.waitTick();
			health = Math.min(health, context.computeOnClient(minecraft -> minecraft.player.getHealth()));
			worst = Math.max(worst, context.computeOnClient(LiftClientTest::gap));

			if (tick == 25) {
				context.takeScreenshot("lift-" + way.replace(' ', '-'));
			}
		}

		if (health < 20 || worst > 0.02) {
			trace.forEach(System.out::println);
			throw new AssertionError("on the way " + way + " the player had " + health + " of 20 hearts and was " + worst + " blocks away from the platform");
		}
		double here = context.computeOnClient(minecraft -> minecraft.player.getY());
		double there = world.computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().getY());
		boolean arrived = world.computeOnServer(server -> server.overworld().getBlockState(new BlockPos(0, floor - 1, 0)).is(ModBlocks.STEEL_TRUSS));
		Stage.check(arrived, "the platform has not arrived on its way " + way);
		Stage.check(Math.abs(here - floor) < 0.01 && Math.abs(there - floor) < 0.01,
				"on the way " + way + " the player stands at " + here + " for himself and at " + there + " for the server instead of " + floor);
	}
}

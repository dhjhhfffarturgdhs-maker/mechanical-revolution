package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import dev.mechanicalrevolution.block.aviation.DirectedPartBlock;
import dev.mechanicalrevolution.block.aviation.EngineBlock;
import dev.mechanicalrevolution.block.rail.StationBlock;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ContainerBlockEntity;
import dev.mechanicalrevolution.blockentity.rail.StationBlockEntity;
import dev.mechanicalrevolution.entity.TrainEntity;
import dev.mechanicalrevolution.entity.WeldEntity;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Runs a small train over ordinary rails. */
public class TrainGameTest {
	private static final BlockPos REAR = new BlockPos(3, 2, 1);
	private static final BlockPos COCKPIT = REAR.south(2).above();

	private static BlockState south(Block block) {
		return block.defaultBlockState().setValue(DirectedPartBlock.FACING, Direction.SOUTH);
	}

	private static void layTrack(GameTestHelper helper) {
		for (int step = 0; step < 8; step++) {
			helper.setBlock(new BlockPos(3, 0, step), Blocks.STONE);
			helper.setBlock(new BlockPos(3, 1, step), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
		}
	}

	/** Three blocks long: two bogies, an engine, a tank, the cockpit and a container on top. */
	private static void buildLocomotive(GameTestHelper helper) {
		helper.setBlock(REAR, south(ModBlocks.RAIL_BOGIE));
		helper.setBlock(REAR.south(), ModBlocks.AIRFRAME);
		helper.setBlock(REAR.south(2), south(ModBlocks.RAIL_BOGIE));
		helper.setBlock(REAR.above(), ModBlocks.PISTON_ENGINE.defaultBlockState().setValue(EngineBlock.FACING, Direction.SOUTH));
		helper.setBlock(REAR.south().above(), ModBlocks.AIRCRAFT_TANK);
		helper.getBlockEntity(REAR.south().above(), TankBlockEntity.class).fill(FluidVariant.of(ModFluids.BIOFUEL.source()), 1);
		helper.setBlock(COCKPIT, south(ModBlocks.COCKPIT));
		BlockPos top = REAR.south().above(2);
		helper.setBlock(top, ModBlocks.STEEL_CONTAINER);
		helper.getLevel().addFreshEntity(new WeldEntity(helper.getLevel(), helper.absolutePos(top.below()), helper.absolutePos(top)));
	}

	@GameTest(maxTicks = 600)
	public void trainStopsAtTheStationAndIsLoaded(GameTestHelper helper) {
		layTrack(helper);
		BlockPos station = new BlockPos(3, 0, 6);
		helper.setBlock(station, ModBlocks.TRAIN_STATION.defaultBlockState().setValue(StationBlock.MODE, StationBlock.Mode.LOAD));
		helper.getBlockEntity(station, StationBlockEntity.class).setValue(60);
		helper.setBlock(station.west(), Blocks.CHEST);
		helper.getBlockEntity(station.west(), ChestBlockEntity.class).setItem(0, new ItemStack(Items.COAL, 48));
		buildLocomotive(helper);
		TrainEntity train = TrainEntity.assemble(helper.getLevel(), helper.absolutePos(COCKPIT), null);
		helper.assertTrue(train != null, "the blocks do not form a train");
		helper.assertBlockPresent(Blocks.AIR, COCKPIT);
		train.setAutomatic(true);
		helper.succeedWhen(() -> {
			helper.assertBlockProperty(station, StationBlock.LIT, true);
			helper.assertTrue(helper.getBlockEntity(station.west(), ChestBlockEntity.class).isEmpty(), "the chest is not empty yet");
			helper.assertTrue(train.park(null), "the train cannot be taken apart");
			// Its first bogie has come from the fourth rail to the seventh.
			helper.assertBlockPresent(ModBlocks.COCKPIT, COCKPIT.south(3));
			ContainerBlockEntity cargo = helper.getBlockEntity(REAR.south(4).above(2), ContainerBlockEntity.class);
			helper.assertTrue(cargo.getItem(0).is(Items.COAL) && cargo.getItem(0).getCount() == 48, "the cargo is lost");
		});
	}

	@GameTest
	public void trainsNeedRails(GameTestHelper helper) {
		buildLocomotive(helper);
		helper.assertTrue(TrainEntity.assemble(helper.getLevel(), helper.absolutePos(COCKPIT), null) == null, "a train without rails");
		helper.assertBlockPresent(ModBlocks.COCKPIT, COCKPIT);
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void timetablesThrowSwitches(GameTestHelper helper) {
		layTrack(helper);
		BlockPos goal = new BlockPos(6, 0, 5);

		for (int x = 4; x < 8; x++) {
			helper.setBlock(new BlockPos(x, 0, 5), Blocks.STONE);
			helper.setBlock(new BlockPos(x, 1, 5), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
		}

		// The switch leads straight on to a station that is not on the timetable.
		helper.setBlock(new BlockPos(3, 1, 5), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
		helper.setBlock(new BlockPos(3, 0, 7), ModBlocks.TRAIN_STATION);
		helper.setBlock(goal, ModBlocks.TRAIN_STATION);
		helper.getBlockEntity(goal, StationBlockEntity.class).setGivenName("Порт");
		buildLocomotive(helper);
		TrainEntity train = TrainEntity.assemble(helper.getLevel(), helper.absolutePos(COCKPIT), null);
		helper.assertTrue(train != null, "the blocks do not form a train");
		train.setTimetable(List.of("Порт"));
		train.setAutomatic(true);
		helper.succeedWhen(() -> {
			helper.assertBlockProperty(new BlockPos(3, 1, 5), RailBlock.SHAPE, RailShape.NORTH_EAST);
			helper.assertBlockProperty(goal, StationBlock.LIT, true);
		});
	}
}

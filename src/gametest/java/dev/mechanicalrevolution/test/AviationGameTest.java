package dev.mechanicalrevolution.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import dev.mechanicalrevolution.aviation.AircraftPlan;
import dev.mechanicalrevolution.aviation.PilotKeys;
import dev.mechanicalrevolution.aviation.PreflightCheck;
import dev.mechanicalrevolution.block.aviation.DirectedPartBlock;
import dev.mechanicalrevolution.block.aviation.EngineBlock;
import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.blockentity.motion.BearingBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.entity.AircraftEntity;
import dev.mechanicalrevolution.entity.SeatEntity;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Builds aircraft from blocks in the real game, flies them and puts them back. */
public class AviationGameTest {
	private static final BlockPos COCKPIT = new BlockPos(3, 2, 4);

	private static BlockState towards(Block block, Direction front) {
		return block.defaultBlockState().setValue(DirectedPartBlock.FACING, front);
	}

	/** A small helicopter with two rotors on one mast, looking south. */
	private static void buildHelicopter(GameTestHelper helper, double fuel) {
		helper.setBlock(COCKPIT, towards(ModBlocks.COCKPIT, Direction.SOUTH));

		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(7, 0, 7))) {
			helper.setBlock(pos.immutable(), Blocks.STONE);
		}

		BlockPos middle = COCKPIT.north();

		for (int side = -1; side <= 1; side++) {
			helper.setBlock(middle.east(side), ModBlocks.AIRFRAME);
			helper.setBlock(middle.north().east(side), ModBlocks.AIRFRAME);
		}

		helper.setBlock(middle.north(), ModBlocks.AIRCRAFT_TANK);
		helper.getBlockEntity(middle.north(), TankBlockEntity.class).fill(FluidVariant.of(ModFluids.BIOFUEL.source()), fuel);
		helper.setBlock(middle.above(), ModBlocks.TURBINE_ENGINE.defaultBlockState().setValue(EngineBlock.FACING, Direction.UP));
		helper.setBlock(middle.above(2), ModBlocks.MAIN_ROTOR.defaultBlockState().setValue(EngineBlock.FACING, Direction.UP));
		helper.setBlock(middle.above(3), ModBlocks.MAIN_ROTOR.defaultBlockState().setValue(EngineBlock.FACING, Direction.UP));
		helper.setBlock(COCKPIT.below(), towards(ModBlocks.LANDING_SKID, Direction.SOUTH));
		helper.setBlock(middle.north().below().east(), towards(ModBlocks.LANDING_SKID, Direction.SOUTH));
		helper.setBlock(middle.north().below().west(), towards(ModBlocks.LANDING_SKID, Direction.SOUTH));
	}

	private static AircraftEntity assemble(GameTestHelper helper) {
		AircraftEntity aircraft = AircraftEntity.assemble(helper.getLevel(), helper.absolutePos(COCKPIT));
		helper.assertTrue(aircraft != null, "the blocks do not form an aircraft");
		return aircraft;
	}

	@GameTest(maxTicks = 600)
	public void helicopterFliesAndReturns(GameTestHelper helper) {
		buildHelicopter(helper, 1);
		AircraftEntity aircraft = assemble(helper);
		helper.assertBlockPresent(Blocks.AIR, COCKPIT);
		AircraftPlan plan = AircraftPlan.of(aircraft.structure());
		PreflightCheck check = PreflightCheck.of(plan.blueprint(), 1);
		helper.assertTrue(check.type() == PreflightCheck.Type.HELICOPTER && check.isReady(), "the check finds " + check.lines());
		Pig pilot = helper.spawnWithNoFreeWill(EntityType.PIG, COCKPIT);
		SeatEntity seat = aircraft.seat(BlockPos.ZERO);
		helper.assertTrue(seat != null && pilot.startRiding(seat), "nobody can sit in the cockpit");
		double start = aircraft.getY();
		double[] highest = {start};
		aircraft.setKeys(new PilotKeys(PilotKeys.Key.POWER.bit()));
		helper.onEachTick(() -> {
			highest[0] = Math.max(highest[0], aircraft.getY());

			// Not much higher, because a longer flight would lead away from this small place.
			if (aircraft.getY() > start + 4) {
				aircraft.setKeys(new PilotKeys(PilotKeys.Key.LESS_POWER.bit()));
			}
		});
		helper.runAfterDelay(500, () -> {
			helper.assertTrue(highest[0] > start + 4, "climbed only " + (highest[0] - start));
			helper.assertTrue(Math.abs(pilot.getY() - aircraft.getY()) < 2, "the pilot has fallen out");
			helper.assertTrue(aircraft.getY() < start + 0.5, "still " + (aircraft.getY() - start) + " blocks high");
			BlockPos down = aircraft.blockPosition();
			helper.assertTrue(aircraft.park(null), "cannot be parked: " + aircraft.describeSituation());
			helper.assertTrue(aircraft.isRemoved(), "the entity is still there");
			helper.assertTrue(BlockPos.betweenClosedStream(down.offset(-2, -2, -2), down.offset(2, 2, 2))
					.anyMatch(pos -> helper.getLevel().getBlockState(pos).is(ModBlocks.COCKPIT)), "there is no cockpit where it has landed");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void parkingGivesBackBlocksAndFuel(GameTestHelper helper) {
		buildHelicopter(helper, 0.5);
		AircraftEntity aircraft = assemble(helper);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(aircraft.park(null), "cannot be parked");
			helper.assertBlockPresent(ModBlocks.COCKPIT, COCKPIT);
			helper.assertBlockPresent(ModBlocks.MAIN_ROTOR, COCKPIT.north().above(3));
			double fuel = helper.getBlockEntity(COCKPIT.north(2), TankBlockEntity.class).fillLevel();
			helper.assertTrue(Math.abs(fuel - 0.5) < 0.01, "the tank holds " + fuel);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 300)
	public void seatsTravelWithTurningPlatforms(GameTestHelper helper) {
		BlockPos hinge = new BlockPos(3, 1, 3);
		helper.setBlock(hinge, ModBlocks.ROTARY_BEARING.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.UP));
		helper.getBlockEntity(hinge, BearingBlockEntity.class).switchMode();
		BlockPos post = hinge.above();
		helper.setBlock(post, ModBlocks.STEEL_TRUSS);
		helper.setBlock(post.south(), ModBlocks.STEEL_TRUSS);
		BlockPos seat = post.south(2);
		helper.setBlock(seat, towards(ModBlocks.PASSENGER_SEAT, Direction.SOUTH));
		Pig passenger = helper.spawnWithNoFreeWill(EntityType.PIG, seat);
		helper.assertTrue(SeatEntity.sit(helper.getLevel(), helper.absolutePos(seat), passenger), "the pig cannot sit down");
		helper.setBlock(hinge.below(), ModBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(FacingKineticBlock.FACING, Direction.UP));
		helper.getBlockEntity(hinge.below(), CreativeMotorBlockEntity.class).setValue(256);
		helper.runAfterDelay(20, () -> helper.setBlock(hinge.west(), Blocks.REDSTONE_BLOCK));
		helper.runAfterDelay(200, () -> {
			// The hinge turns from south to east and takes the seat and the pig along.
			helper.assertBlockPresent(ModBlocks.PASSENGER_SEAT, post.east(2));
			helper.assertTrue(passenger.isPassenger(), "the pig has lost its seat");
			helper.assertTrue(helper.absolutePos(post.east(2)).closerToCenterThan(passenger.position(), 1.2), "the pig is at " + passenger.position());
			helper.succeed();
		});
	}
}

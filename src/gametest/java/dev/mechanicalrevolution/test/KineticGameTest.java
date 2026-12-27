package dev.mechanicalrevolution.test;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.block.kinetic.AngleGearboxBlock;
import dev.mechanicalrevolution.block.kinetic.AxlePartBlock;
import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.block.kinetic.GearboxBlock;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.RotationSensorBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.SequencerBlockEntity;
import dev.mechanicalrevolution.blockentity.kinetic.SpeedControllerBlockEntity;
import dev.mechanicalrevolution.blockentity.power.AccumulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.power.CreativeMotorBlockEntity;
import dev.mechanicalrevolution.mechanics.TurnProgram;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Builds small machines in the real game and measures their speed. The creative motor turns at 64 RPM. */
public class KineticGameTest {
	private static final int MOTOR_RPM = 64;
	private static final BlockPos MOTOR = new BlockPos(1, 2, 1);

	private static BlockState facing(Block block, Direction front) {
		return block.defaultBlockState().setValue(FacingKineticBlock.FACING, front);
	}

	private static BlockState along(Block block, Direction.Axis axis) {
		return block.defaultBlockState().setValue(AxlePartBlock.AXIS, axis);
	}

	private static double rpm(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockEntity(pos, KineticBlockEntity.class).rpm();
	}

	private static void assertRpm(GameTestHelper helper, BlockPos pos, double expected) {
		double actual = rpm(helper, pos);
		helper.assertTrue(Math.abs(actual - expected) < 0.04 * Math.abs(expected) + 0.5,
				helper.getBlockState(pos) + " turns at " + actual + " instead of " + expected + " RPM");
	}

	private static void motor(GameTestHelper helper, Direction front) {
		helper.setBlock(MOTOR, facing(ModBlocks.CREATIVE_MOTOR, front));
	}

	@GameTest(maxTicks = 100)
	public void shaftsPassRotationOn(GameTestHelper helper) {
		motor(helper, Direction.EAST);
		helper.setBlock(MOTOR.east(), along(ModBlocks.WOODEN_SHAFT, Direction.Axis.X));
		helper.setBlock(MOTOR.east(2), along(ModBlocks.STEEL_SHAFT, Direction.Axis.X));
		// This one lies across and must stand still.
		helper.setBlock(MOTOR.east(3), along(ModBlocks.STEEL_SHAFT, Direction.Axis.Z));
		helper.succeedWhen(() -> {
			assertRpm(helper, MOTOR.east(2), MOTOR_RPM);
			assertRpm(helper, MOTOR.east(3), 0);
		});
	}

	@GameTest(maxTicks = 100)
	public void gearsChangeSpeedAndDirection(GameTestHelper helper) {
		motor(helper, Direction.UP);
		BlockPos small = MOTOR.above();
		helper.setBlock(small, along(ModBlocks.WOODEN_SMALL_COGWHEEL, Direction.Axis.Y));
		helper.setBlock(small.east(), along(ModBlocks.WOODEN_SMALL_COGWHEEL, Direction.Axis.Y));
		helper.setBlock(small.south().west(), along(ModBlocks.WOODEN_COGWHEEL, Direction.Axis.Y));
		helper.setBlock(small.north(2), along(ModBlocks.STEEL_LARGE_COGWHEEL, Direction.Axis.Y));
		helper.succeedWhen(() -> {
			assertRpm(helper, small.east(), -MOTOR_RPM);
			assertRpm(helper, small.south().west(), -MOTOR_RPM / 2.0);
			assertRpm(helper, small.north(2), -MOTOR_RPM / 3.0);
		});
	}

	@GameTest(maxTicks = 100)
	public void gearboxAndAngleGearbox(GameTestHelper helper) {
		motor(helper, Direction.EAST);
		BlockPos gearbox = MOTOR.east();
		helper.setBlock(gearbox, facing(ModBlocks.GEARBOX, Direction.EAST).setValue(GearboxBlock.GEAR, 3));
		helper.setBlock(gearbox.east(), along(ModBlocks.STEEL_SHAFT, Direction.Axis.X));
		BlockPos corner = gearbox.east(2);
		helper.setBlock(corner, ModBlocks.ANGLE_GEARBOX.defaultBlockState().setValue(AngleGearboxBlock.AXIS, Direction.Axis.Y));
		helper.setBlock(corner.south(), along(ModBlocks.STEEL_SHAFT, Direction.Axis.Z));
		helper.setBlock(corner.north(), along(ModBlocks.STEEL_SHAFT, Direction.Axis.Z));
		helper.succeedWhen(() -> {
			assertRpm(helper, gearbox.east(), 2 * MOTOR_RPM);
			double south = rpm(helper, corner.south());
			helper.assertTrue(Math.abs(Math.abs(south) - 2 * MOTOR_RPM) < 6, "corner changes the speed to " + south);
			assertRpm(helper, corner.north(), -south);
		});
	}

	@GameTest(maxTicks = 160)
	public void clutchSeparatesOnSignal(GameTestHelper helper) {
		motor(helper, Direction.EAST);
		BlockPos clutch = MOTOR.east();
		helper.setBlock(clutch, facing(ModBlocks.CLUTCH, Direction.EAST));
		helper.setBlock(clutch.east(), along(ModBlocks.WOODEN_SHAFT, Direction.Axis.X));
		helper.runAfterDelay(40, () -> {
			assertRpm(helper, clutch.east(), MOTOR_RPM);
			helper.setBlock(clutch.above(), Blocks.REDSTONE_BLOCK);
		});
		helper.runAfterDelay(150, () -> {
			assertRpm(helper, clutch, MOTOR_RPM);
			helper.assertTrue(rpm(helper, clutch.east()) < 0.7 * MOTOR_RPM, "the shaft behind the clutch keeps being driven");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void speedControllerHoldsItsSpeed(GameTestHelper helper) {
		motor(helper, Direction.EAST);
		BlockPos controller = MOTOR.east();
		helper.setBlock(controller, facing(ModBlocks.SPEED_CONTROLLER, Direction.EAST));
		helper.setBlock(controller.east(), along(ModBlocks.STEEL_SHAFT, Direction.Axis.X));
		helper.getBlockEntity(controller, SpeedControllerBlockEntity.class).setValue(200);
		helper.succeedWhen(() -> assertRpm(helper, controller.east(), 200));
	}

	@GameTest(maxTicks = 100)
	public void sensorMeasuresSpeed(GameTestHelper helper) {
		motor(helper, Direction.EAST);
		helper.setBlock(MOTOR.east(), facing(ModBlocks.ROTATION_SENSOR, Direction.EAST));
		RotationSensorBlockEntity sensor = helper.getBlockEntity(MOTOR.east(), RotationSensorBlockEntity.class);
		sensor.setValue(2 * MOTOR_RPM);
		helper.succeedWhen(() -> helper.assertTrue(sensor.signal() == 8, "half of the range gives signal " + sensor.signal()));
	}

	@GameTest(maxTicks = 300)
	public void generatorChargesAccumulatorAndMotorUsesIt(GameTestHelper helper) {
		helper.setBlock(MOTOR, facing(ModBlocks.CREATIVE_MOTOR, Direction.EAST));
		helper.getBlockEntity(MOTOR, CreativeMotorBlockEntity.class).setValue(512);
		BlockPos generator = MOTOR.east();
		helper.setBlock(generator, facing(ModBlocks.GENERATOR, Direction.WEST));
		helper.setBlock(generator.above(), ModBlocks.POWER_CABLE);
		helper.setBlock(generator.above().east(), ModBlocks.POWER_CABLE);
		BlockPos battery = generator.above().east(2);
		helper.setBlock(battery, ModBlocks.ACCUMULATOR);
		BlockPos motor = battery.south();
		helper.setBlock(motor, facing(ModBlocks.ELECTRIC_MOTOR, Direction.SOUTH));
		helper.setBlock(motor.south(), along(ModBlocks.STEEL_SHAFT, Direction.Axis.Z));
		helper.succeedWhen(() -> {
			helper.assertTrue(helper.getBlockEntity(battery, AccumulatorBlockEntity.class).energy() > 1000, "battery stays empty");
			helper.assertTrue(Math.abs(rpm(helper, motor.south())) > 100, "electric motor does not turn");
		});
	}

	@GameTest(maxTicks = 200)
	public void sequencerTurnsByExactAngles(GameTestHelper helper) {
		motor(helper, Direction.EAST);
		helper.setBlock(MOTOR.east(), facing(ModBlocks.SEQUENCER, Direction.EAST));
		helper.setBlock(MOTOR.east(2), facing(ModBlocks.ROTARY_BEARING, Direction.EAST));
		SequencerBlockEntity sequencer = helper.getBlockEntity(MOTOR.east(), SequencerBlockEntity.class);
		sequencer.setProgram(List.of(new TurnProgram.Step(TurnProgram.Action.FORWARD, 270), new TurnProgram.Step(TurnProgram.Action.PAUSE, 10),
				new TurnProgram.Step(TurnProgram.Action.BACKWARD, 90)));
		double[] angle = {0};
		boolean[] started = {false};
		helper.onEachTick(() -> angle[0] += 0.3 * rpm(helper, MOTOR.east(2)));
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(angle[0] == 0, "the output moves without a program");
			started[0] = true;
			sequencer.toggle();
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(started[0] && sequencer.step() < 0 && rpm(helper, MOTOR.east(2)) == 0, "still working");
			helper.assertTrue(Math.abs(angle[0] - 180) < 2, "the shaft stands at " + angle[0]);
		});
	}
}

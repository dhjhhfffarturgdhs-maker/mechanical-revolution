package dev.mechanicalrevolution.blockentity.power;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.block.kinetic.AxlePartBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.power.DroopSource;
import dev.mechanicalrevolution.power.WaterWheel;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Feels the water in the eight blocks around the wheel. */
public class WaterWheelBlockEntity extends KineticBlockEntity implements ServerTicking, Inspectable {
	private static final WaterWheel WHEEL = new WaterWheel(1.4, 0.14);
	private static final double WATER_SPEED = 2.2;
	private static final int INTERVAL = 20;

	private final DroopSource source = new DroopSource();
	private int wetPaddles;
	private int cooldown;

	public WaterWheelBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WATER_WHEEL, pos, state);
	}

	@Override
	public TorqueSource torqueSource() {
		return source;
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (--cooldown > 0) {
			return;
		}

		cooldown = INTERVAL;
		Direction.Axis axis = getBlockState().getValue(AxlePartBlock.AXIS);
		double stream = 0;
		double falling = 0;
		int wet = 0;

		for (int u = -1; u <= 1; u++) {
			for (int v = -1; v <= 1; v++) {
				if (u == 0 && v == 0) {
					continue;
				}

				BlockPos paddle = switch (axis) {
					case X -> worldPosition.offset(0, u, v);
					case Y -> worldPosition.offset(u, 0, v);
					case Z -> worldPosition.offset(u, v, 0);
				};
				FluidState fluid = level.getFluidState(paddle);

				if (!fluid.is(FluidTags.WATER)) {
					continue;
				}

				Vec3 flow = fluid.getFlow(level, paddle);
				Vec3 rim = rimDirection(axis, u, v);
				double along = flow.x * rim.x + flow.y * rim.y + flow.z * rim.z;

				if (Math.abs(along) > 0.1) {
					wet++;

					if (flow.y < -0.5) {
						falling += along;
					} else {
						stream += along;
					}
				}
			}
		}

		int flowing = wet;
		double speed = flowing == 0 ? 0 : WATER_SPEED * stream / flowing;
		WHEEL.update(source, speed, flowing, falling * ServerConfig.get().get(ServerConfig.Option.POWER_GENERATION));

		if (flowing != wetPaddles) {
			wetPaddles = flowing;
			sync();
		}
	}

	/** Direction in which a paddle moves when the wheel turns in the positive direction. */
	private static Vec3 rimDirection(Direction.Axis axis, int u, int v) {
		double scale = 1.0 / Math.sqrt(u * u + v * v);
		return switch (axis) {
			case X -> new Vec3(0, -v * scale, u * scale);
			case Y -> new Vec3(v * scale, 0, -u * scale);
			case Z -> new Vec3(-v * scale, u * scale, 0);
		};
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("wet_paddles", wetPaddles + " / 8");
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("WetPaddles", wetPaddles);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		wetPaddles = input.getIntOr("WetPaddles", 0);
	}
}

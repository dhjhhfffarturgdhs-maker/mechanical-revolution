package dev.mechanicalrevolution.blockentity.kinetic;

import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.block.kinetic.SequencerBlock;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.kinetic.KineticWorld;
import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.mechanics.Coupling;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.mechanics.MechanicalPort;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.mechanics.TurnProgram;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Turns its front by exact angles, one step of its program after the other, and holds it in between. A redstone signal starts
 * the program, a lasting signal repeats it. The block belongs to the shaft at its front and only joins the drive at its back
 * while it turns.
 */
public class SequencerBlockEntity extends KineticBlockEntity implements ServerTicking, RedstoneListener, Usable, Inspectable {
	private static final double HOLDING_TORQUE = 5000;

	private final TurnProgram program = new TurnProgram();
	/** Speed of the front compared with the back, 0 while they are separated. */
	private double ratio;
	private boolean powered;
	/** Whether a signal has begun since the last tick. */
	private boolean signalled;
	/** Angle of the drum players see. */
	private float drum;

	public SequencerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SEQUENCER, pos, state);
	}

	public TurnProgram program() {
		return program;
	}

	/** Number of the step that is being carried out, or -1. Known on both sides. */
	public int step() {
		return program.current();
	}

	public double ratio() {
		return ratio;
	}

	/** Lets the drum glide to the current step. Called once per frame. */
	public float glideDrum() {
		float goal = (program.current() + 1) / (float) (TurnProgram.MAX_STEPS + 1);
		drum += (goal - drum) * 0.15F;
		return drum;
	}

	private Direction back() {
		return getBlockState().getValue(FacingKineticBlock.FACING).getOpposite();
	}

	@Override
	public void addPorts(PortList ports) {
		ports.axle(back().getOpposite());

		if (ratio != 0) {
			ports.axle(back(), 1 / ratio);
		}
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return ratio == 0 ? speed -> HOLDING_TORQUE : null;
	}

	@Override
	public void onRedstone(boolean signal) {
		if (signal && !powered) {
			signalled = true;
		}

		powered = signal;
		setChanged();
	}

	/** Changes the program. It stops, whatever it was doing. */
	public void setProgram(List<TurnProgram.Step> steps) {
		program.setSteps(steps);
		sync();
	}

	/** Lets players try the program without redstone. */
	public void toggle() {
		if (program.isRunning()) {
			program.stop();
		} else {
			program.start();
		}

		sync();
	}

	@Override
	public void serverTick(ServerLevel level) {
		boolean begun = signalled;
		signalled = false;
		int before = program.current();

		if (program.isRunning()) {
			program.tick(Math.toDegrees(omega()) * RotationUnits.TICK_SECONDS, begun);
		} else if (powered || begun) {
			program.start();
		}

		couple(level);

		if (program.current() != before) {
			showStep(level);
		}
	}

	/** Connects front and back as the current step wants it. */
	private void couple(ServerLevel level) {
		double drive = driveOmega(level);
		double wanted = program.ratio(Math.toDegrees(drive) * RotationUnits.TICK_SECONDS);

		if (wanted != ratio) {
			ratio = wanted;
			refreshNetwork();
			KineticWorld.get(level).brake(worldPosition, worldPosition.relative(back()), ratio * drive);
			sync();
		}
	}

	/** Speed of the shaft at the back in rad/s, whether it is connected or not. */
	private double driveOmega(ServerLevel level) {
		if (!(level.getBlockEntity(worldPosition.relative(back())) instanceof KineticBlockEntity neighbour)) {
			return 0;
		}

		PortList ports = new PortList(neighbour.getBlockPos());
		neighbour.addPorts(ports);

		for (MechanicalPort port : ports.ports()) {
			if (port.target() == worldPosition.asLong() && port.coupling() == Coupling.SHAFT) {
				return neighbour.omega() * port.gain();
			}
		}

		return 0;
	}

	private void showStep(ServerLevel level) {
		BlockState state = getBlockState();

		if (state.getValue(SequencerBlock.LIT) != program.isRunning()) {
			level.setBlock(worldPosition, state.setValue(SequencerBlock.LIT, program.isRunning()), Block.UPDATE_ALL);
		}

		WorldEffects.sound(level, worldPosition, ModSounds.WRENCH_USE, 0.3, program.isRunning() ? 1.6 : 1.2);
		level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
		sync();
	}

	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (level != null && level.isClientSide()) {
			ClientBridge.openAdjustment(worldPosition);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		if (program.isRunning()) {
			lines.accept("sequencer_step", program.current() + 1 + " / " + program.steps().size());
		} else {
			lines.accept("sequencer_idle", "");
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putIntArray("Program", TurnProgram.write(program.steps()));
		output.putInt("Step", program.current());
		output.putDouble("Left", program.left());
		output.putDouble("Excess", program.excess());
		output.putDouble("Ratio", ratio);
		output.putBoolean("Powered", powered);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		List<TurnProgram.Step> steps = input.getIntArray("Program").map(TurnProgram::read).orElse(program.steps());
		program.restore(steps, input.getIntOr("Step", -1), input.getDoubleOr("Left", 0), input.getDoubleOr("Excess", 0));
		ratio = Math.clamp(input.getDoubleOr("Ratio", 0), -1.0, 1.0);
		powered = input.getBooleanOr("Powered", false);
	}
}

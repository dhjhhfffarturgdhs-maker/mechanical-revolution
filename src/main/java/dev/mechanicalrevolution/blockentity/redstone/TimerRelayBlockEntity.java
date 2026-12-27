package dev.mechanicalrevolution.blockentity.redstone;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.redstone.TimerRelayBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Counts the time of a timer relay. The setting is in tenths of a second, which are two game ticks. */
public class TimerRelayBlockEntity extends SyncedBlockEntity implements ServerTicking, Adjustable, Inspectable {
	private static final int PULSE = 4;

	private int tenths = 20;
	private int ticks;

	public TimerRelayBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TIMER_RELAY, pos, state);
	}

	/** Starts counting from the beginning. */
	public void restart() {
		ticks = 0;
		setChanged();
	}

	@Override
	public void serverTick(ServerLevel level) {
		BlockState state = getBlockState();
		boolean powered = state.getValue(TimerRelayBlock.POWERED);
		boolean lit = state.getValue(TimerRelayBlock.LIT);

		if (powered) {
			ticks = 0;
			return;
		}

		if (state.getValue(TimerRelayBlock.CLOCK)) {
			ticks = (ticks + 1) % Math.max(2 * tenths, 2 * PULSE);
			boolean on = ticks < PULSE;

			if (on != lit) {
				TimerRelayBlock.update(level, worldPosition, state.setValue(TimerRelayBlock.LIT, on));
			}
		} else if (lit && ++ticks >= 2 * tenths) {
			ticks = 0;
			TimerRelayBlock.update(level, worldPosition, state.setValue(TimerRelayBlock.LIT, false));
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept(getBlockState().getValue(TimerRelayBlock.CLOCK) ? "timer_clock" : "timer_delay", "");
		lines.accept("seconds", String.format(Locale.ROOT, "%.1f", tenths / 10.0));
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return 600;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return tenths;
	}

	@Override
	public void setValue(int value) {
		tenths = value;
		sync();
	}

	@Override
	public String valueName() {
		return "tenths";
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Tenths", tenths);
		output.putInt("Ticks", ticks);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		tenths = input.getIntOr("Tenths", 20);
		ticks = input.getIntOr("Ticks", 0);
	}
}

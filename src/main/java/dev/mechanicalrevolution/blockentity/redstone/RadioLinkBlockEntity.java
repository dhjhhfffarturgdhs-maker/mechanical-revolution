package dev.mechanicalrevolution.blockentity.redstone;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.redstone.RadioLinkBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.SyncedBlockEntity;
import dev.mechanicalrevolution.redstone.RadioChannels;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Sends or receives a redstone signal on one of many channels. */
public class RadioLinkBlockEntity extends SyncedBlockEntity implements ServerTicking, Adjustable, Inspectable {
	private static final double RANGE = 256;
	private static final Map<ServerLevel, RadioChannels<BlockPos>> AIR = new WeakHashMap<>();

	private int channel = 1;

	public RadioLinkBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.RADIO_LINK, pos, state);
	}

	private static RadioChannels<BlockPos> air(ServerLevel level) {
		return AIR.computeIfAbsent(level, key -> new RadioChannels<>(BlockPos::distSqr, RANGE));
	}

	/** Sends a signal for a moment from any place. */
	public static void transmit(ServerLevel level, BlockPos from, int channel, int strength) {
		air(level).send(channel, from, strength, level.getGameTime());
	}

	@Override
	public void serverTick(ServerLevel level) {
		RadioChannels<BlockPos> air = air(level);
		BlockState state = getBlockState();
		long time = level.getGameTime();

		if (state.getValue(RadioLinkBlock.RECEIVING)) {
			RadioLinkBlock.setPower(level, worldPosition, state, air.receive(channel, worldPosition, time));
		} else {
			int strength = level.getBestNeighborSignal(worldPosition);
			air.send(channel, worldPosition, strength, time);
			RadioLinkBlock.setPower(level, worldPosition, state, strength);
		}
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return 200;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return channel;
	}

	@Override
	public void setValue(int value) {
		channel = value;
		sync();
	}

	@Override
	public String valueName() {
		return "channel";
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept(getBlockState().getValue(RadioLinkBlock.RECEIVING) ? "receiver" : "transmitter", "");
		lines.accept("channel", Integer.toString(channel));
		lines.accept("signal", Integer.toString(getBlockState().getValue(RadioLinkBlock.POWER)));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Channel", channel);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		channel = input.getIntOr("Channel", 1);
	}
}

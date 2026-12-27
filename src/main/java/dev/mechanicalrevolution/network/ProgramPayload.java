package dev.mechanicalrevolution.network;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.kinetic.SequencerBlockEntity;
import dev.mechanicalrevolution.mechanics.TurnProgram;

/**
 * A player has changed the program of a sequencer or wants to try it.
 *
 * @param toggle whether the program has to start or to stop
 */
public record ProgramPayload(BlockPos pos, List<TurnProgram.Step> steps, boolean toggle) implements CustomPacketPayload {
	public static final Type<ProgramPayload> TYPE = new Type<>(MechanicalRevolution.id("program"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ProgramPayload> CODEC = StreamCodec.of((buffer, payload) -> {
		buffer.writeBlockPos(payload.pos);
		buffer.writeVarIntArray(TurnProgram.write(payload.steps));
		buffer.writeBoolean(payload.toggle);
	}, buffer -> new ProgramPayload(buffer.readBlockPos(), TurnProgram.read(buffer.readVarIntArray(2 * TurnProgram.MAX_STEPS)), buffer.readBoolean()));

	@Override
	public Type<ProgramPayload> type() {
		return TYPE;
	}

	/** Never trusts the client: checks distance and permission. Reading the steps has already kept them inside their limits. */
	void handle(ServerPlayer player) {
		if (!player.isWithinBlockInteractionRange(pos, 4.0) || !player.mayBuild() || !player.level().isLoaded(pos)) {
			return;
		}

		if (player.level().getBlockEntity(pos) instanceof SequencerBlockEntity sequencer) {
			if (!sequencer.program().steps().equals(steps)) {
				sequencer.setProgram(steps);
			}

			if (toggle) {
				sequencer.toggle();
			}
		}
	}
}

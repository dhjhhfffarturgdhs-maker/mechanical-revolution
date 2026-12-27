package dev.mechanicalrevolution.network;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.aviation.PilotKeys;
import dev.mechanicalrevolution.aviation.PreflightCheck;
import dev.mechanicalrevolution.entity.SeatEntity;
import dev.mechanicalrevolution.entity.VehicleEntity;
import dev.mechanicalrevolution.physics.FlightTelemetry;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;

/** Messages about aircraft in both directions. */
public final class AircraftPayloads {
	private AircraftPayloads() {
	}

	private static void write(RegistryFriendlyByteBuf buffer, Vector3 vector) {
		buffer.writeFloat((float) vector.x());
		buffer.writeFloat((float) vector.y());
		buffer.writeFloat((float) vector.z());
	}

	private static Vector3 readVector(RegistryFriendlyByteBuf buffer) {
		return new Vector3(buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
	}

	/**
	 * Where an aircraft is and what its instruments show.
	 *
	 * @param position    middle of the cockpit
	 * @param rotation    rotation of the structure
	 * @param velocity    speed in m/s
	 * @param rate        turning rate in rad/s in the axes of the structure
	 * @param rpm         speed of every engine; trains tell the angle of every bogie in radians instead
	 * @param deflections elevator, rudder and ailerons from -1 to 1
	 * @param assist      whether the stabilisation is on
	 * @param running     whether the engines run
	 */
	public record State(int entity, Vector3 position, Rotation rotation, Vector3 velocity, Vector3 rate, List<Float> rpm, Vector3 deflections,
			FlightTelemetry readings, boolean assist, boolean running) implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(MechanicalRevolution.id("aircraft_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(State::write, State::read);

		private static void write(RegistryFriendlyByteBuf buffer, State state) {
			buffer.writeVarInt(state.entity);
			// Far away from the middle of the world, single precision would make the aircraft tremble.
			buffer.writeDouble(state.position.x());
			buffer.writeDouble(state.position.y());
			buffer.writeDouble(state.position.z());
			buffer.writeFloat((float) state.rotation.w());
			buffer.writeFloat((float) state.rotation.x());
			buffer.writeFloat((float) state.rotation.y());
			buffer.writeFloat((float) state.rotation.z());
			AircraftPayloads.write(buffer, state.velocity);
			AircraftPayloads.write(buffer, state.rate);
			buffer.writeVarInt(state.rpm.size());
			state.rpm.forEach(buffer::writeFloat);
			AircraftPayloads.write(buffer, state.deflections);
			FlightTelemetry readings = state.readings;

			for (double value : new double[] {readings.airspeed(), readings.altitude(), readings.verticalSpeed(), readings.heading(), readings.pitch(),
					readings.roll(), readings.engineRpm(), readings.engineTemperature(), readings.throttle(), readings.fuel(), readings.condition(),
					readings.loadFactor()}) {
				buffer.writeFloat((float) value);
			}

			buffer.writeBoolean(readings.stalled());
			buffer.writeBoolean(readings.onGround());
			buffer.writeBoolean(state.assist);
			buffer.writeBoolean(state.running);
		}

		private static State read(RegistryFriendlyByteBuf buffer) {
			int entity = buffer.readVarInt();
			Vector3 position = new Vector3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
			Rotation rotation = new Rotation(buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
			Vector3 velocity = readVector(buffer);
			Vector3 rate = readVector(buffer);
			List<Float> rpm = new ArrayList<>();

			for (int left = buffer.readVarInt(); left > 0; left--) {
				rpm.add(buffer.readFloat());
			}

			Vector3 deflections = readVector(buffer);
			FlightTelemetry readings = new FlightTelemetry(buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
					buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
					buffer.readFloat(), buffer.readFloat(), buffer.readBoolean(), buffer.readBoolean());
			return new State(entity, position, rotation, velocity, rate, rpm, deflections, readings, buffer.readBoolean(), buffer.readBoolean());
		}

		@Override
		public Type<State> type() {
			return TYPE;
		}
	}

	/**
	 * Result of the pre-flight check.
	 *
	 * @param entity the aircraft, or -1 if it still consists of blocks in the world
	 */
	public record Report(BlockPos cockpit, int entity, PreflightCheck check) implements CustomPacketPayload {
		public static final Type<Report> TYPE = new Type<>(MechanicalRevolution.id("aircraft_report"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Report> CODEC = StreamCodec.of((buffer, report) -> {
			buffer.writeBlockPos(report.cockpit);
			buffer.writeInt(report.entity);
			buffer.writeByte(report.check.type().ordinal());
			buffer.writeVarInt(report.check.lines().size());

			for (PreflightCheck.Line line : report.check.lines()) {
				buffer.writeByte(line.level().ordinal());
				buffer.writeUtf(line.key());
				buffer.writeUtf(line.value());
			}
		}, buffer -> {
			BlockPos cockpit = buffer.readBlockPos();
			int entity = buffer.readInt();
			PreflightCheck.Type type = PreflightCheck.Type.values()[Math.floorMod(buffer.readByte(), PreflightCheck.Type.values().length)];
			List<PreflightCheck.Line> lines = new ArrayList<>();

			for (int left = buffer.readVarInt(); left > 0; left--) {
				lines.add(new PreflightCheck.Line(PreflightCheck.Level.values()[Math.floorMod(buffer.readByte(), PreflightCheck.Level.values().length)],
						buffer.readUtf(), buffer.readUtf()));
			}

			return new Report(cockpit, entity, new PreflightCheck(type, List.copyOf(lines)));
		});

		@Override
		public Type<Report> type() {
			return TYPE;
		}
	}

	/** Which keys the pilot holds down. */
	public record Keys(int pressed) implements CustomPacketPayload {
		public static final Type<Keys> TYPE = new Type<>(MechanicalRevolution.id("pilot_keys"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Keys> CODEC = StreamCodec.of(
				(buffer, keys) -> buffer.writeVarInt(keys.pressed), buffer -> new Keys(buffer.readVarInt()));

		@Override
		public Type<Keys> type() {
			return TYPE;
		}

		void handle(ServerPlayer player) {
			if (player.getVehicle() instanceof SeatEntity seat && seat.carrier() instanceof VehicleEntity vehicle && vehicle.isPilotSeat(seat)) {
				vehicle.setKeys(new PilotKeys(pressed));
			}
		}
	}

	/** Things a player can ask an aircraft to do. */
	public enum Action {
		/** Turns the blocks around a cockpit into an aircraft and takes a seat. */
		BOARD,
		ENGINES,
		ASSIST,
		/** Shows the pre-flight check again. */
		CHECK,
		/** Turns the aircraft back into blocks. */
		PARK
	}

	/** A button was pressed. The position is only used while the aircraft consists of blocks in the world. */
	public record Command(BlockPos cockpit, Action action) implements CustomPacketPayload {
		public static final Type<Command> TYPE = new Type<>(MechanicalRevolution.id("aircraft_command"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Command> CODEC = StreamCodec.of((buffer, command) -> {
			buffer.writeBlockPos(command.cockpit);
			buffer.writeByte(command.action.ordinal());
		}, buffer -> new Command(buffer.readBlockPos(), Action.values()[Math.floorMod(buffer.readByte(), Action.values().length)]));

		@Override
		public Type<Command> type() {
			return TYPE;
		}

		void handle(ServerPlayer player) {
			if (action == Action.BOARD) {
				if (player.isWithinBlockInteractionRange(cockpit, 4.0) && player.mayBuild() && player.level().isLoaded(cockpit)) {
					VehicleEntity.board(player, cockpit);
				}
			} else if (player.getVehicle() instanceof SeatEntity seat && seat.carrier() instanceof VehicleEntity vehicle
					&& vehicle.isPilotSeat(seat)) {
				vehicle.command(action, player);
			}
		}
	}
}

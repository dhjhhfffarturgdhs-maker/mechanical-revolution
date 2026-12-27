package dev.mechanicalrevolution.network;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.MonitorBlockEntity;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.Watch;

/** What players do at a monitor or at a camera. Nothing from a player is believed without a check. */
public final class CameraPayloads {
	private static final int LONGEST_NAME = 256;

	private CameraPayloads() {
	}

	/** The wall to which the monitor belongs that a player stands in front of, or null. */
	private static @Nullable MonitorBlockEntity monitor(ServerPlayer player, BlockPos pos) {
		Level level = player.level();
		MonitorBlockEntity monitor = !player.isSpectator() && player.isWithinBlockInteractionRange(pos, 4.0) && level.isLoaded(pos)
				? MonitorBlockEntity.first(level, pos) : null;
		return monitor != null && monitor.isRunning() ? monitor : null;
	}

	/** A player wants to see another camera, or to change how often the monitor shows the next one. */
	public record Choose(BlockPos monitor, BlockPos camera, int pause) implements CustomPacketPayload {
		public static final Type<Choose> TYPE = new Type<>(MechanicalRevolution.id("monitor_choose"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC = StreamCodec.of((buffer, choice) -> {
			buffer.writeBlockPos(choice.monitor);
			buffer.writeBlockPos(choice.camera);
			buffer.writeByte(choice.pause);
		}, buffer -> new Choose(buffer.readBlockPos(), buffer.readBlockPos(), buffer.readByte()));

		@Override
		public Type<Choose> type() {
			return TYPE;
		}

		void handle(ServerPlayer player) {
			MonitorBlockEntity screen = CameraPayloads.monitor(player, monitor);

			if (screen != null) {
				screen.choose(camera, pause);
			}
		}
	}

	/**
	 * A player has changed the settings of a camera.
	 *
	 * @param via the monitor in front of the player, or the camera itself
	 */
	public record SetUp(BlockPos via, BlockPos camera, String name, CameraPose pose, boolean swinging, Watch watch) implements CustomPacketPayload {
		public static final Type<SetUp> TYPE = new Type<>(MechanicalRevolution.id("camera_set_up"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SetUp> CODEC = StreamCodec.of((buffer, setting) -> {
			buffer.writeBlockPos(setting.via);
			buffer.writeBlockPos(setting.camera);
			buffer.writeUtf(setting.name, LONGEST_NAME);
			buffer.writeFloat((float) setting.pose.yaw());
			buffer.writeFloat((float) setting.pose.pitch());
			buffer.writeByte(setting.pose.zoom());
			buffer.writeBoolean(setting.swinging);
			buffer.writeByte(setting.watch.ordinal());
		}, buffer -> new SetUp(buffer.readBlockPos(), buffer.readBlockPos(), buffer.readUtf(LONGEST_NAME),
				new CameraPose(finite(buffer.readFloat()), finite(buffer.readFloat()), buffer.readByte()), buffer.readBoolean(), Watch.of(buffer.readByte())));

		private static float finite(float value) {
			return Float.isFinite(value) ? value : 0;
		}

		@Override
		public Type<SetUp> type() {
			return TYPE;
		}

		void handle(ServerPlayer player) {
			Level level = player.level();

			if (player.mayBuild() && mayReach(player) && level.isLoaded(camera) && level.getBlockEntity(camera) instanceof CameraBlockEntity changed) {
				changed.setUp(name, pose, swinging, watch);
			}
		}

		private boolean mayReach(ServerPlayer player) {
			if (via.equals(camera)) {
				return !player.isSpectator() && player.isWithinBlockInteractionRange(camera, 4.0);
			}

			MonitorBlockEntity screen = CameraPayloads.monitor(player, via);
			return screen != null && screen.feeds().stream().anyMatch(feed -> feed.pos().equals(camera));
		}
	}
}

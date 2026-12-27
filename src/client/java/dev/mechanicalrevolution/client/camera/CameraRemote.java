package dev.mechanicalrevolution.client.camera;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.Watch;
import dev.mechanicalrevolution.network.CameraPayloads;

/**
 * Turns and adjusts cameras. The player sees every change at once, while the server only gets the newest state and at most one
 * message per tick, however fast somebody moves the mouse.
 */
public final class CameraRemote {
	/** For so many ticks the own wishes count more than what the server says, because its answer is still on the way. */
	private static final int PATIENCE = 20;
	private static final double WIDEST = new CameraPose(0, 0, 0).width();

	private static @Nullable CameraPayloads.SetUp wanted;
	private static boolean unsent;
	private static int age;

	private CameraRemote() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			age++;

			if (unsent && wanted != null && minecraft.getConnection() != null) {
				ClientPlayNetworking.send(wanted);
			}

			unsent = false;
		});
	}

	/** The settings of a camera including changes the server has not confirmed yet. */
	private static CameraPayloads.SetUp present(BlockPos via, CameraBlockEntity camera) {
		return wanted != null && age < PATIENCE && wanted.via().equals(via) && wanted.camera().equals(camera.getBlockPos()) ? wanted
				: new CameraPayloads.SetUp(via, camera.getBlockPos(), camera.givenName(), camera.pose(), camera.isSwinging(), camera.watch());
	}

	private static void set(CameraBlockEntity camera, CameraPayloads.SetUp next) {
		wanted = next;
		unsent = true;
		age = 0;
		camera.setUp(next.name(), next.pose(), next.swinging(), next.watch());
	}

	/**
	 * Turns a camera. The more it zooms, the smaller the steps become.
	 *
	 * @param via the monitor in front of the player, or the camera itself
	 */
	public static void turn(BlockPos via, @Nullable CameraBlockEntity camera, double yaw, double pitch) {
		if (camera != null) {
			CameraPayloads.SetUp now = present(via, camera);
			double share = now.pose().width() / WIDEST;
			set(camera, with(now, now.pose().turned(share * yaw, share * pitch)));
		}
	}

	public static void zoom(BlockPos via, @Nullable CameraBlockEntity camera, int by) {
		if (camera != null) {
			CameraPayloads.SetUp now = present(via, camera);
			set(camera, with(now, now.pose().zoomed(now.pose().zoom() + by)));
		}
	}

	private static CameraPayloads.SetUp with(CameraPayloads.SetUp now, CameraPose pose) {
		return new CameraPayloads.SetUp(now.via(), now.camera(), now.name(), pose, now.swinging(), now.watch());
	}

	public static void rename(BlockPos via, CameraBlockEntity camera, String name) {
		CameraPayloads.SetUp now = present(via, camera);
		set(camera, new CameraPayloads.SetUp(via, now.camera(), name, now.pose(), now.swinging(), now.watch()));
	}

	/** Switches between looking around and looking in one direction. */
	public static void toggleSwinging(BlockPos via, CameraBlockEntity camera) {
		CameraPayloads.SetUp now = present(via, camera);
		set(camera, new CameraPayloads.SetUp(via, now.camera(), now.name(), now.pose(), !now.swinging(), now.watch()));
	}

	public static void watchForNext(BlockPos via, CameraBlockEntity camera) {
		CameraPayloads.SetUp now = present(via, camera);
		Watch next = now.watch().next();
		set(camera, new CameraPayloads.SetUp(via, now.camera(), now.name(), now.pose(), now.swinging(), next));
	}
}

package dev.mechanicalrevolution.client.motion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import dev.mechanicalrevolution.entity.Footing;

/**
 * Keeps the player on a platform that has just become blocks again. The news that the moving structure is gone arrive a moment
 * before its blocks do, and in between there is nothing to stand on.
 */
public final class Landing {
	/** The blocks usually arrive after one or two ticks. */
	private static final int PATIENCE = 8;

	private static int left;
	private static double height;

	private Landing() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(Landing::tick);
	}

	/** The moving structure below the player's feet is gone. */
	public static void begin() {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player != null) {
			left = PATIENCE;
			height = player.getY();
		}
	}

	private static void tick(Minecraft minecraft) {
		if (left <= 0) {
			return;
		}

		left--;
		LocalPlayer player = minecraft.player;

		if (player == null || player.isPassenger() || player.getAbilities().flying || player.getDeltaMovement().y > 0 || Footing.find(player)) {
			left = 0;
		} else if (player.getY() < height) {
			Vec3 speed = player.getDeltaMovement();
			player.setPos(player.getX(), height, player.getZ());
			player.setDeltaMovement(speed.x, 0, speed.z);
			player.resetFallDistance();
		}
	}
}

package dev.mechanicalrevolution.client.flight;

import com.mojang.blaze3d.platform.InputConstants;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.aviation.PilotKeys;
import dev.mechanicalrevolution.aviation.PilotKeys.Key;
import dev.mechanicalrevolution.entity.AircraftEntity;
import dev.mechanicalrevolution.entity.SeatEntity;
import dev.mechanicalrevolution.network.AircraftPayloads;

/** Reads the keys of a pilot and tells the server about them. */
public final class PilotInput {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MechanicalRevolution.id("aircraft"));
	public static final KeyMapping ENGINES = key("engines", InputConstants.KEY_R);
	public static final KeyMapping RUDDER_LEFT = key("rudder_left", InputConstants.KEY_Z);
	public static final KeyMapping RUDDER_RIGHT = key("rudder_right", InputConstants.KEY_V);
	public static final KeyMapping BRAKE = key("brake", InputConstants.KEY_B);
	public static final KeyMapping ASSIST = key("assist", InputConstants.KEY_H);
	public static final KeyMapping PANEL = key("panel", InputConstants.KEY_N);

	/** The server gets the keys again after this time even if nothing has changed. */
	private static final int REPEAT = 40;

	private static int sent;
	private static int age;

	private PilotInput() {
	}

	private static KeyMapping key(String name, int code) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping("key." + MechanicalRevolution.MOD_ID + "." + name, InputConstants.Type.KEYSYM, code,
				CATEGORY));
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(PilotInput::tick);
	}

	/** The aircraft the player sits in, no matter in which seat. */
	public static @Nullable AircraftEntity aircraft() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player != null && minecraft.player.getVehicle() instanceof SeatEntity seat
				&& seat.carrier() instanceof AircraftEntity aircraft ? aircraft : null;
	}

	/** Whether the player sits in the pilot's seat. */
	public static boolean isPilot() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player != null && minecraft.player.getVehicle() instanceof SeatEntity seat
				&& seat.carrier() instanceof AircraftEntity aircraft && aircraft.isPilotSeat(seat);
	}

	private static void tick(Minecraft minecraft) {
		if (!isPilot()) {
			sent = 0;
			return;
		}

		while (ENGINES.consumeClick()) {
			command(AircraftPayloads.Action.ENGINES);
		}

		while (ASSIST.consumeClick()) {
			command(AircraftPayloads.Action.ASSIST);
		}

		while (PANEL.consumeClick()) {
			command(AircraftPayloads.Action.CHECK);
		}

		int pressed = minecraft.screen == null ? read(minecraft.options) : 0;

		if (pressed != sent || ++age > REPEAT) {
			sent = pressed;
			age = 0;
			ClientPlayNetworking.send(new AircraftPayloads.Keys(pressed));
		}
	}

	private static int read(Options options) {
		return bit(options.keyUp, Key.FORWARD) | bit(options.keyDown, Key.BACK) | bit(options.keyLeft, Key.LEFT) | bit(options.keyRight, Key.RIGHT)
				| bit(options.keyJump, Key.POWER) | bit(options.keySprint, Key.LESS_POWER) | bit(RUDDER_LEFT, Key.RUDDER_LEFT)
				| bit(RUDDER_RIGHT, Key.RUDDER_RIGHT) | bit(BRAKE, Key.BRAKE);
	}

	private static int bit(KeyMapping mapping, PilotKeys.Key key) {
		return mapping.isDown() ? key.bit() : 0;
	}

	/** Asks the aircraft to do something. */
	public static void command(AircraftPayloads.Action action) {
		ClientPlayNetworking.send(new AircraftPayloads.Command(BlockPos.ZERO, action));
	}
}

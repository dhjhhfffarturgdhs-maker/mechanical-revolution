package dev.mechanicalrevolution.network;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;

import dev.mechanicalrevolution.blockentity.KineticBlockEntity;

/** Lets common code open client windows without touching client classes. Does nothing on a dedicated server. */
public final class ClientBridge {
	private static Consumer<BlockPos> adjustment = pos -> {
	};
	private static Consumer<String> guide = page -> {
	};

	private static ToDoubleFunction<KineticBlockEntity> speed = block -> 0.0;

	private static BooleanSupplier welding = () -> false;
	private static Consumer<InteractionHand> timetable = hand -> {
	};
	private static Consumer<BlockPos> monitor = pos -> {
	};

	/**
	 * How much a player wants to hear and see of machines, from 0 to 1.
	 */
	public record Effects(float volume, float particles) {
	}

	private static Supplier<Effects> effects = () -> new Effects(1, 1);
	private static Runnable landing = () -> {
	};

	private ClientBridge() {
	}

	public static void setHandlers(Consumer<BlockPos> openAdjustment, Consumer<String> openGuide) {
		adjustment = openAdjustment;
		guide = openGuide;
	}

	/** Tells common code where players get the speed of a shaft from. */
	public static void setSpeedSource(ToDoubleFunction<KineticBlockEntity> source) {
		speed = source;
	}

	/** Signed speed in rad/s as far as the player's computer knows. */
	public static double omega(KineticBlockEntity block) {
		return speed.applyAsDouble(block);
	}

	/** Tells common code how to find out whether the player holds a welder. */
	public static void setWeldingCheck(BooleanSupplier check) {
		welding = check;
	}

	/** Tells common code where the wishes of the player are kept. */
	public static void setEffects(Supplier<Effects> source) {
		effects = source;
	}

	public static Effects effects() {
		return effects.get();
	}

	/** Whether the outlines of welds have to be shown. */
	public static boolean isWelding() {
		return welding.getAsBoolean();
	}

	/** Tells common code what to do when a structure disappears from under the player's feet. */
	public static void setLandingHandler(Runnable begin) {
		landing = begin;
	}

	public static void structureIsGone() {
		landing.run();
	}

	/** Tells common code how to show the timetable in a hand. */
	public static void setTimetableHandler(Consumer<InteractionHand> open) {
		timetable = open;
	}

	/** Tells common code how to open the window of a monitor or a camera. */
	public static void setMonitorHandler(Consumer<BlockPos> open) {
		monitor = open;
	}

	/** Opens the window with the pictures of a monitor, or with the settings of a single camera. */
	public static void openMonitor(BlockPos pos) {
		monitor.accept(pos);
	}

	public static void openTimetable(InteractionHand hand) {
		timetable.accept(hand);
	}

	public static void openAdjustment(BlockPos pos) {
		adjustment.accept(pos);
	}

	/** Opens the encyclopedia at a page, or at the last one when the name is empty. */
	public static void openGuide(String page) {
		guide.accept(page);
	}
}

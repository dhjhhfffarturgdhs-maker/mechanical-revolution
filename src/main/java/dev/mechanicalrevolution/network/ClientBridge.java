package dev.mechanicalrevolution.network;

import java.util.function.Consumer;

import net.minecraft.core.BlockPos;

/** Lets common code open client windows without touching client classes. Does nothing on a dedicated server. */
public final class ClientBridge {
	private static Consumer<BlockPos> adjustment = pos -> {
	};
	private static Consumer<String> guide = page -> {
	};

	private ClientBridge() {
	}

	public static void setHandlers(Consumer<BlockPos> openAdjustment, Consumer<String> openGuide) {
		adjustment = openAdjustment;
		guide = openGuide;
	}

	public static void openAdjustment(BlockPos pos) {
		adjustment.accept(pos);
	}

	/** Opens the encyclopedia at a page, or at the last one when the name is empty. */
	public static void openGuide(String page) {
		guide.accept(page);
	}
}

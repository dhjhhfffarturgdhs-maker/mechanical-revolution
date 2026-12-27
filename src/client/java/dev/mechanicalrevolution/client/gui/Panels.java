package dev.mechanicalrevolution.client.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Colours and frames shared by all windows of the mod. */
public final class Panels {
	public static final int WHITE = 0xFFFFFFFF;
	public static final int GREY = 0xFFA8B0B8;
	public static final int DARK = 0xFF2A3038;
	public static final int BRASS = 0xFFC9A04A;
	public static final int GREEN = 0xFF7FC46B;
	public static final int YELLOW = 0xFFE8B83A;
	public static final int RED = 0xFFE0603C;
	private static final int BACKGROUND = 0xE0181C22;

	private Panels() {
	}

	/** Dark plate with brass strips at the top and the bottom. */
	public static void plate(GuiGraphics graphics, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, BACKGROUND);
		graphics.fill(x, y, x + width, y + 2, BRASS);
		graphics.fill(x, y + height - 2, x + width, y + height, BRASS);
	}

	/** Horizontal bar that fills up from the left. */
	public static void bar(GuiGraphics graphics, int x, int y, int width, int height, double share, int color) {
		graphics.fill(x, y, x + width, y + height, DARK);
		int filled = (int) Math.round(width * Math.clamp(share, 0.0, 1.0));

		if (filled > 0) {
			graphics.fill(x, y, x + filled, y + height, color);
		}
	}

	/** Green while there is reserve, yellow close to the limit and red above it. */
	public static int loadColor(double load) {
		return load > 1.0 ? RED : load > 0.8 ? YELLOW : GREEN;
	}
}

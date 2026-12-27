package dev.mechanicalrevolution.client.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.item.TimetableItem;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.TimetablePayload;
import dev.mechanicalrevolution.rail.Timetable;

/** The stations of a timetable in their order. They can be moved, repeated and crossed out. */
public final class TimetableScreen extends Screen {
	private static final String KEY = "screen." + MechanicalRevolution.MOD_ID + ".timetable.";
	private static final int WIDTH = 236;
	private static final int ROW = 17;
	private static final int ROWS_TOP = 26;
	private static final int HEIGHT = ROWS_TOP + Timetable.MOST_STOPS * ROW + 34;

	private final InteractionHand hand;
	private final List<String> stops;

	public TimetableScreen(InteractionHand hand) {
		super(Component.translatable("item." + MechanicalRevolution.MOD_ID + ".timetable"));
		this.hand = hand;
		var player = Minecraft.getInstance().player;
		stops = new ArrayList<>(player == null ? List.of() : TimetableItem.stops(player.getItemInHand(hand)));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT) / 2;
	}

	private int rowY(int row) {
		return top() + ROWS_TOP + row * ROW;
	}

	@Override
	protected void init() {
		for (int row = 0; row < stops.size(); row++) {
			int index = row;
			button("▲", 158, row, row > 0, () -> Collections.swap(stops, index, index - 1));
			button("▼", 175, row, row < stops.size() - 1, () -> Collections.swap(stops, index, index + 1));
			button("+", 192, row, stops.size() < Timetable.MOST_STOPS, () -> stops.add(index + 1, stops.get(index)));
			button("×", 209, row, true, () -> stops.remove(index));
		}

		int y = top() + HEIGHT - 26;
		addRenderableWidget(Button.builder(Component.literal("?"), button -> ClientBridge.openGuide("timetable")).bounds(left() + 12, y, 20, 20).build());
		addRenderableWidget(Button.builder(Component.translatable(SettingsScreen.KEY + ".done"), button -> onClose()).bounds(left() + WIDTH / 2 - 50, y, 100, 20).build());
	}

	private void button(String sign, int x, int row, boolean possible, Runnable change) {
		Button button = addRenderableWidget(Button.builder(Component.literal(sign), pressed -> {
			change.run();
			ClientPlayNetworking.send(new TimetablePayload(hand == InteractionHand.OFF_HAND, List.copyOf(stops)));
			rebuildWidgets();
		}).bounds(left() + x, rowY(row), 15, 15).build());
		button.active = possible;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Panels.plate(graphics, left(), top(), WIDTH, HEIGHT);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, top() + 10, Panels.WHITE);

		for (int row = 0; row < stops.size(); row++) {
			String line = row + 1 + ". " + stops.get(row);
			graphics.drawString(font, font.plainSubstrByWidth(line, 140), left() + 12, rowY(row) + 4, Panels.WHITE);
		}

		if (stops.isEmpty()) {
			int y = rowY(1);

			for (var line : font.split(Component.translatable(KEY + "hint"), WIDTH - 24)) {
				graphics.drawString(font, line, left() + 12, y, Panels.GREY);
				y += 10;
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

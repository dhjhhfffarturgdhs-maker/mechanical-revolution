package dev.mechanicalrevolution.client.gui;

import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.aviation.PreflightCheck;
import dev.mechanicalrevolution.client.flight.PilotInput;
import dev.mechanicalrevolution.network.AircraftPayloads;
import dev.mechanicalrevolution.network.ClientBridge;

/** The pre-flight check: says what kind of aircraft the blocks form, how it will fly and what is wrong with it. */
public final class AircraftScreen extends Screen {
	private static final String KEY = "aircraft." + MechanicalRevolution.MOD_ID + ".";
	private static final int WIDTH = 300;
	private static final int LINE = 10;
	private static final int TOP = 26;

	private final AircraftPayloads.Report report;
	private int scroll;
	private int contentHeight;

	public AircraftScreen(AircraftPayloads.Report report) {
		super(Component.translatable(KEY + "type_" + report.check().type().name().toLowerCase(Locale.ROOT)));
		this.report = report;
	}

	private int panelHeight() {
		return Math.min(220, height - 16);
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - panelHeight()) / 2;
	}

	private boolean isFlying() {
		return report.entity() >= 0;
	}

	@Override
	protected void init() {
		int y = top() + panelHeight() - 28;

		if (isFlying()) {
			button("engines", left() + 34, y, 74, AircraftPayloads.Action.ENGINES);
			button("assist", left() + 112, y, 84, AircraftPayloads.Action.ASSIST);
			button("park", left() + 200, y, 92, AircraftPayloads.Action.PARK);
		} else {
			Button board = Button.builder(Component.translatable(KEY + "board"), button -> {
				ClientPlayNetworking.send(new AircraftPayloads.Command(report.cockpit(), AircraftPayloads.Action.BOARD));
				onClose();
			}).bounds(left() + 34, y, 150, 20).build();
			board.active = report.check().type() != PreflightCheck.Type.UNFINISHED;
			addRenderableWidget(board);
			addRenderableWidget(Button.builder(Component.translatable(SettingsScreen.KEY + ".done"), button -> onClose())
					.bounds(left() + 188, y, 104, 20).build());
		}

		addRenderableWidget(Button.builder(Component.literal("?"), button -> ClientBridge.openGuide("cockpit")).bounds(left() + 10, y, 20, 20).build());
	}

	private void button(String name, int x, int y, int width, AircraftPayloads.Action action) {
		addRenderableWidget(Button.builder(Component.translatable(KEY + name), button -> {
			PilotInput.command(action);
			onClose();
		}).bounds(x, y, width, 20).build());
	}

	private static int color(PreflightCheck.Level level) {
		return switch (level) {
			case INFO -> Panels.GREY;
			case GOOD -> Panels.GREEN;
			case WARNING -> Panels.YELLOW;
			case PROBLEM -> Panels.RED;
		};
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
		int visible = panelHeight() - TOP - 34;
		scroll = Math.clamp((int) (scroll - amount * 2 * LINE), 0, Math.max(0, contentHeight - visible));
		return true;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Panels.plate(graphics, left(), top(), WIDTH, panelHeight());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, top() + 10, Panels.WHITE);
		int from = top() + TOP;
		int to = top() + panelHeight() - 34;
		int y = from - scroll;
		graphics.enableScissor(left(), from, left() + WIDTH, to);

		for (PreflightCheck.Line line : report.check().lines()) {
			List<FormattedCharSequence> rows = font.split(Component.translatable(KEY + "check_" + line.key(), line.value()), WIDTH - 36);
			graphics.fill(left() + 12, y + 2, left() + 17, y + 7, color(line.level()));

			for (FormattedCharSequence row : rows) {
				graphics.drawString(font, row, left() + 24, y, line.level() == PreflightCheck.Level.PROBLEM ? Panels.RED : Panels.WHITE);
				y += LINE;
			}

			y += 4;
		}

		graphics.disableScissor();
		contentHeight = y + scroll - from;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

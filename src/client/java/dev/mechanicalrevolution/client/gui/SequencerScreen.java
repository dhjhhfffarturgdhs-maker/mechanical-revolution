package dev.mechanicalrevolution.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.kinetic.SequencerBlockEntity;
import dev.mechanicalrevolution.mechanics.TurnProgram;
import dev.mechanicalrevolution.mechanics.TurnProgram.Action;
import dev.mechanicalrevolution.mechanics.TurnProgram.Step;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.ProgramPayload;

/** The program of a sequencer: one line for every step, with its action on the left and its amount on the right. */
public final class SequencerScreen extends Screen {
	private static final String KEY = "screen." + MechanicalRevolution.MOD_ID + ".sequencer.";
	private static final int WIDTH = 236;
	private static final int ROW = 21;
	private static final int ROWS_TOP = 26;
	private static final int HEIGHT = ROWS_TOP + TurnProgram.MAX_STEPS * ROW + 62;
	/** Amounts players need most, so that a few clicks are enough. */
	private static final int[] ANGLES = {15, 30, 45, 60, 90, 120, 180, 270, 360, 540, 720, 1080, 1440, 1800, 2160, 2880, 3600, 5400, 7200};
	private static final int[] TENTHS = {5, 10, 15, 20, 30, 40, 50, 80, 100, 150, 200, 300, 450, 600};

	private final SequencerBlockEntity sequencer;
	private final List<Step> steps;
	private boolean changed;

	public SequencerScreen(SequencerBlockEntity sequencer) {
		super(sequencer.getBlockState().getBlock().getName());
		this.sequencer = sequencer;
		steps = new ArrayList<>(sequencer.program().steps());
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
		for (int row = 0; row < steps.size(); row++) {
			int index = row;
			Step step = steps.get(row);
			addRenderableWidget(Button.builder(name(step.action()), button -> nextAction(index)).bounds(left() + 24, rowY(row), 104, 18).build());

			if (step.action() != Action.SIGNAL) {
				addRenderableWidget(Button.builder(Component.literal("−"), button -> changeAmount(index, false)).bounds(left() + 132, rowY(row), 18, 18).build());
				addRenderableWidget(Button.builder(Component.literal("+"), button -> changeAmount(index, true)).bounds(left() + 206, rowY(row), 18, 18).build());
			}
		}

		if (steps.size() < TurnProgram.MAX_STEPS) {
			addRenderableWidget(Button.builder(Component.translatable(KEY + "add"), button -> {
				steps.add(new Step(Action.FORWARD, 360));
				update();
			}).bounds(left() + 24, rowY(steps.size()), 104, 18).build());
		}

		int y = top() + HEIGHT - 28;
		addRenderableWidget(Button.builder(Component.literal("?"), button -> ClientBridge.openGuide("sequencer")).bounds(left() + 12, y, 20, 20).build());
		addRenderableWidget(Button.builder(Component.translatable(KEY + "try"), button -> send(true)).bounds(left() + 38, y, 88, 20).build());
		addRenderableWidget(Button.builder(Component.translatable(SettingsScreen.KEY + ".done"), button -> onClose())
				.bounds(left() + WIDTH - 100, y, 88, 20).build());
	}

	private static Component name(Action action) {
		return Component.translatable(KEY + action.name().toLowerCase(Locale.ROOT));
	}

	/** Goes through all actions and finally removes the step. */
	private void nextAction(int index) {
		Action action = steps.get(index).action();

		if (action == Action.SIGNAL) {
			steps.remove(index);
		} else {
			Action next = Action.values()[action.ordinal() + 1];
			boolean sameKind = action.isTurn() && next.isTurn();
			steps.set(index, new Step(next, sameKind ? steps.get(index).amount() : next == Action.PAUSE ? 10 : 0));
		}

		update();
	}

	private void changeAmount(int index, boolean up) {
		Step step = steps.get(index);
		int[] amounts = step.action().isTurn() ? ANGLES : TENTHS;
		int found = step.amount();

		for (int amount : up ? amounts : reversed(amounts)) {
			if (up ? amount > step.amount() : amount < step.amount()) {
				found = amount;
				break;
			}
		}

		steps.set(index, new Step(step.action(), found));
		changed = true;
	}

	private static int[] reversed(int[] numbers) {
		int[] result = new int[numbers.length];

		for (int index = 0; index < numbers.length; index++) {
			result[index] = numbers[numbers.length - 1 - index];
		}

		return result;
	}

	/** Shows the right buttons after a step has come or gone. */
	private void update() {
		changed = true;
		rebuildWidgets();
	}

	private void send(boolean toggle) {
		if (changed || toggle) {
			changed = false;
			ClientPlayNetworking.send(new ProgramPayload(sequencer.getBlockPos(), List.copyOf(steps), toggle));
		}
	}

	@Override
	public void onClose() {
		send(false);
		super.onClose();
	}

	@Override
	public void tick() {
		super.tick();
		send(false);

		if (minecraft.player == null || sequencer.isRemoved() || !minecraft.player.isWithinBlockInteractionRange(sequencer.getBlockPos(), 4.0)) {
			onClose();
		}
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Panels.plate(graphics, left(), top(), WIDTH, HEIGHT);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, top() + 10, Panels.WHITE);

		for (int row = 0; row < steps.size(); row++) {
			Step step = steps.get(row);
			boolean active = sequencer.step() == row;
			graphics.drawString(font, Integer.toString(row + 1), left() + 13, rowY(row) + 5, active ? Panels.GREEN : Panels.GREY);

			if (step.action() != Action.SIGNAL) {
				Component amount = step.action().isTurn() ? Component.translatable(KEY + "degrees", step.amount())
						: Component.translatable(KEY + "seconds", String.format(Locale.ROOT, "%.1f", step.amount() / 10.0));
				graphics.drawCenteredString(font, amount, left() + 178, rowY(row) + 5, active ? Panels.GREEN : Panels.WHITE);
			}
		}

		int y = rowY(TurnProgram.MAX_STEPS) + 6;

		for (var line : font.split(Component.translatable(KEY + "hint"), WIDTH - 24)) {
			graphics.drawString(font, line, left() + 12, y, Panels.GREY);
			y += 10;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

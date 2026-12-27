package dev.mechanicalrevolution.client.gui;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.client.MechanicalRevolutionClient;
import dev.mechanicalrevolution.client.localization.ModTranslations;
import dev.mechanicalrevolution.config.ClientConfig;
import dev.mechanicalrevolution.localization.LanguageChoice;

/** Personal settings of the mod. Every change takes effect immediately. */
public final class SettingsScreen extends Screen {
	static final String KEY = "screen." + MechanicalRevolution.MOD_ID + ".settings";

	private static final int WHITE = 0xFFFFFFFF;
	private static final int GREY = 0xFFA8B0B8;
	private static final int PANEL = 0xB0181C22;
	private static final int BRASS = 0xFFC9A04A;
	private static final int PANEL_WIDTH = 330;
	private static final int PANEL_HEIGHT = 168;

	private final @Nullable Screen parent;

	/**
	 * @param parent screen to return to, or null to return to the game
	 */
	public SettingsScreen(@Nullable Screen parent) {
		super(Component.translatable(KEY + ".title"));
		this.parent = parent;
	}

	private int left() {
		return (width - PANEL_WIDTH) / 2;
	}

	private int top() {
		return (height - PANEL_HEIGHT) / 2;
	}

	@Override
	protected void init() {
		ClientConfig config = MechanicalRevolutionClient.config();
		LanguageChoice[] choices = LanguageChoice.values();
		int buttonWidth = 98;
		int x = left() + 12;

		for (LanguageChoice choice : choices) {
			Button button = Button.builder(Component.translatable(KEY + ".language." + choice.id()), pressed -> {
				ModTranslations.choose(choice);
				rebuildWidgets();
			}).bounds(x, top() + 46, buttonWidth, 20).build();
			// The current language is the one that cannot be pressed.
			button.active = config.language() != choice;
			addRenderableWidget(button);
			x += buttonWidth + 6;
		}

		String state = config.itemExplanations() ? "on" : "off";
		addRenderableWidget(Button.builder(Component.translatable(KEY + ".explanations." + state), pressed -> {
			config.setItemExplanations(!config.itemExplanations());
			MechanicalRevolutionClient.saveConfig();
			rebuildWidgets();
		}).bounds(left() + 12, top() + 92, PANEL_WIDTH - 24, 20)
				.tooltip(Tooltip.create(Component.translatable(KEY + ".explanations.hint"))).build());

		addRenderableWidget(Button.builder(Component.translatable(KEY + ".done"), pressed -> onClose())
				.bounds((width - 120) / 2, top() + PANEL_HEIGHT - 32, 120, 20).build());
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.renderBackground(graphics, mouseX, mouseY, delta);
		int right = left() + PANEL_WIDTH;
		int bottom = top() + PANEL_HEIGHT;
		graphics.fill(left(), top(), right, bottom, PANEL);
		graphics.fill(left(), top(), right, top() + 2, BRASS);
		graphics.fill(left(), bottom - 2, right, bottom, BRASS);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, top() + 12, WHITE);
		graphics.drawString(font, Component.translatable(KEY + ".language"), left() + 12, top() + 33, WHITE);
		graphics.drawString(font, Component.translatable(KEY + ".language.hint"), left() + 12, top() + 71, GREY);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}

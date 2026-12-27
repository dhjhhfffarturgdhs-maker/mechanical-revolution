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

	private static final int PANEL_WIDTH = 330;
	private static final int PANEL_HEIGHT = 226;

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

		String tilt = config.tiltsCamera() ? "on" : "off";
		addRenderableWidget(Button.builder(Component.translatable(KEY + ".tilt." + tilt), pressed -> {
			config.setTiltCamera(!config.tiltsCamera());
			MechanicalRevolutionClient.saveConfig();
			rebuildWidgets();
		}).bounds(left() + 12, top() + 118, PANEL_WIDTH - 24, 20)
				.tooltip(Tooltip.create(Component.translatable(KEY + ".tilt.hint"))).build());

		int half = (PANEL_WIDTH - 30) / 2;
		addRenderableWidget(new PercentSlider(left() + 12, top() + 144, half, KEY + ".volume", config.machineVolume(), config::setMachineVolume));
		addRenderableWidget(new PercentSlider(left() + 18 + half, top() + 144, half, KEY + ".particles", config.particles(), config::setParticles));
		addRenderableWidget(new PercentSlider(left() + 12, top() + 170, PANEL_WIDTH - 24, KEY + ".cameras", config.cameraSmoothness(), config::setCameraSmoothness));
		addRenderableWidget(Button.builder(Component.translatable(KEY + ".done"), pressed -> onClose())
				.bounds((width - 120) / 2, top() + PANEL_HEIGHT - 28, 120, 20).build());
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.renderBackground(graphics, mouseX, mouseY, delta);
		Panels.plate(graphics, left(), top(), PANEL_WIDTH, PANEL_HEIGHT);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, top() + 12, Panels.WHITE);
		graphics.drawString(font, Component.translatable(KEY + ".language"), left() + 12, top() + 33, Panels.WHITE);
		graphics.drawString(font, Component.translatable(KEY + ".language.hint"), left() + 12, top() + 71, Panels.GREY);
	}

	@Override
	public void onClose() {
		// Sliders report every small step, so they are only written down once at the end.
		MechanicalRevolutionClient.saveConfig();
		minecraft.setScreen(parent);
	}
}

package dev.mechanicalrevolution.client.gui;

import java.util.function.IntConsumer;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** A slider from 0 to 100 percent in steps of five. */
final class PercentSlider extends AbstractSliderButton {
	private static final int STEP = 5;

	private final String key;
	private final IntConsumer consumer;

	/**
	 * @param key      text with a place for the number
	 * @param consumer receives every new number
	 */
	PercentSlider(int x, int y, int width, String key, int percent, IntConsumer consumer) {
		super(x, y, width, 20, Component.empty(), percent / 100.0);
		this.key = key;
		this.consumer = consumer;
		updateMessage();
		setTooltip(Tooltip.create(Component.translatable(key + ".hint")));
	}

	private int percent() {
		return (int) Math.round(value * 100 / STEP) * STEP;
	}

	@Override
	protected void updateMessage() {
		setMessage(Component.translatable(key, percent()));
	}

	@Override
	protected void applyValue() {
		consumer.accept(percent());
	}
}

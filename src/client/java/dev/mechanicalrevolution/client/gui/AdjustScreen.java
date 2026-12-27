package dev.mechanicalrevolution.client.gui;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Named;
import dev.mechanicalrevolution.client.hud.Readings;
import dev.mechanicalrevolution.network.AdjustPayload;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.NamePayload;
import dev.mechanicalrevolution.rail.Timetable;

/** Small window with one slider, for example the speed of a motor, and everything the instruments say about the block. */
public final class AdjustScreen extends Screen {
	private static final String KEY = "adjust." + MechanicalRevolution.MOD_ID + ".";
	private static final int WIDTH = 236;
	private static final int HEIGHT = 104;
	/** Room for the readings, which can change their number while the window is open. */
	private static final int READINGS_HEIGHT = 7 * Readings.LINE_HEIGHT + 8;

	private final BlockPos pos;
	private final Block block;
	private final Adjustable adjustable;
	/** The same block if players can give it a name, or null. */
	private final @Nullable Named named;
	private @Nullable EditBox nameBox;
	private int value;
	private int sentValue;

	/** Shows its value as text and tells the server when it is let go. */
	private final class Slider extends AbstractSliderButton {
		private Slider(int x, int y, int width) {
			super(x, y, width, 20, Component.empty(), 0.0);
			show();
		}

		private void show() {
			int range = adjustable.maxValue() - adjustable.minValue();
			value = (double) (AdjustScreen.this.value - adjustable.minValue()) / range;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.translatable(KEY + adjustable.valueName(), AdjustScreen.this.value));
		}

		@Override
		protected void applyValue() {
			int range = adjustable.maxValue() - adjustable.minValue();
			AdjustScreen.this.value = AdjustPayload.snap(adjustable.minValue() + (int) Math.round(value * range), adjustable);
		}
	}

	private AdjustScreen(BlockPos pos, Block block, Adjustable adjustable) {
		super(block.getName());
		this.pos = pos;
		this.block = block;
		this.adjustable = adjustable;
		named = adjustable instanceof Named candidate ? candidate : null;
		value = adjustable.value();
		sentValue = value;
	}

	/** Creates the window for a block, or returns null if there is nothing to adjust. */
	public static AdjustScreen create(net.minecraft.world.level.Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof Adjustable adjustable
				? new AdjustScreen(pos, level.getBlockState(pos).getBlock(), adjustable) : null;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT - READINGS_HEIGHT - nameHeight()) / 2;
	}

	/** Room for the name above the slider. */
	private int nameHeight() {
		return named == null ? 0 : 24;
	}

	/** Top of everything below the name. */
	private int body() {
		return top() + nameHeight();
	}

	@Override
	protected void init() {
		if (named != null) {
			String typed = nameBox == null ? named.givenName() : nameBox.getValue();
			nameBox = addRenderableWidget(new EditBox(font, left() + 12, top() + 26, WIDTH - 24, 18, Component.translatable(KEY + named.nameLabel())));
			nameBox.setHint(Component.translatable(KEY + named.nameLabel()));
			nameBox.setMaxLength(Timetable.LONGEST_NAME);
			nameBox.setValue(typed);
		}

		Slider slider = addRenderableWidget(new Slider(left() + 12, body() + 26, WIDTH - 24));
		int[] steps = {-10, -1, 1, 10};
		int x = left() + 12;

		for (int step : steps) {
			int change = step * adjustable.valueStep();
			addRenderableWidget(Button.builder(Component.literal((change > 0 ? "+" : "−") + Math.abs(change)), button -> {
				value = AdjustPayload.snap(value + change, adjustable);
				slider.show();
				send();
			}).bounds(x, body() + 50, 50, 20).build());
			x += 54;
		}

		addRenderableWidget(Button.builder(Component.literal("?"), button -> ClientBridge.openGuide(
				BuiltInRegistries.BLOCK.getKey(block).getPath())).bounds(left() + 12, body() + READINGS_HEIGHT + 76, 20, 20).build());
		addRenderableWidget(Button.builder(Component.translatable(SettingsScreen.KEY + ".done"), button -> onClose())
				.bounds(left() + WIDTH / 2 - 50, body() + READINGS_HEIGHT + 76, 100, 20).build());
	}

	private void send() {
		if (value != sentValue) {
			sentValue = value;
			ClientPlayNetworking.send(new AdjustPayload(pos, value));
		}
	}

	@Override
	public void onClose() {
		send();

		if (named != null && nameBox != null && (named.mayBeNameless() || !nameBox.getValue().isBlank())
				&& !nameBox.getValue().equals(named.givenName())) {
			ClientPlayNetworking.send(new NamePayload(pos, nameBox.getValue()));
		}

		super.onClose();
	}

	@Override
	public void tick() {
		super.tick();
		send();

		if (minecraft.player == null || !minecraft.player.isWithinBlockInteractionRange(pos, 4.0)
				|| !minecraft.level.getBlockState(pos).is(block)) {
			onClose();
		}
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Panels.plate(graphics, left(), top(), WIDTH, HEIGHT + READINGS_HEIGHT + nameHeight());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, top() + 10, Panels.WHITE);
		Readings readings = minecraft.level == null ? null : Readings.of(minecraft.level.getBlockEntity(pos));

		if (readings != null) {
			int y = body() + 76;
			graphics.fill(left() + 12, y - 3, left() + WIDTH - 12, y - 2, Panels.DARK);
			readings.draw(graphics, font, left() + 14, y + 2, WIDTH - 28);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

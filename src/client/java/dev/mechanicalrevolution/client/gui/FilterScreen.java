package dev.mechanicalrevolution.client.gui;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.logistics.ItemFilter;
import dev.mechanicalrevolution.logistics.FilterMenu;
import dev.mechanicalrevolution.network.ClientBridge;

/** Window with nine pictures of items and a switch between "only these" and "all but these". */
public final class FilterScreen extends AbstractContainerScreen<FilterMenu> {
	private static final Identifier TEXTURE = MechanicalRevolution.id("textures/gui/machine.png");
	private static final String KEY = "screen." + MechanicalRevolution.MOD_ID + ".filter.";
	private static final int PICTURE_SLOT_U = 54;
	private static final int PICTURE_SLOT_V = 200;

	private @Nullable Button modeButton;

	public FilterScreen(FilterMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 200;
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.literal("?"), button -> {
			if (minecraft.level != null) {
				ClientBridge.openGuide(BuiltInRegistries.BLOCK.getKey(minecraft.level.getBlockState(menu.pos()).getBlock()).getPath());
			}
		}).bounds(leftPos + imageWidth - 18, topPos + 4, 13, 13).build());
		modeButton = addRenderableWidget(Button.builder(modeName(), button -> minecraft.gameMode.handleInventoryButtonClick(
				menu.containerId, FilterMenu.TOGGLE)).bounds(leftPos + 8, topPos + 60, 160, 16).build());
	}

	private Component modeName() {
		return Component.translatable(KEY + (menu.isExcluding() ? "all_but" : "only"));
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);

		for (int slot = 0; slot < ItemFilter.SIZE; slot++) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + 7 + slot * 18, topPos + FilterMenu.SLOTS_Y - 1, PICTURE_SLOT_U,
					PICTURE_SLOT_V, 18, 18, 256, 256);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, 8, 7, Panels.WHITE);
		graphics.drawString(font, Component.translatable(KEY + "pictures"), 8, 25, Panels.GREY);
		int y = 85;

		for (var line : font.split(Component.translatable(KEY + "hint"), 152)) {
			graphics.drawString(font, line, 12, y, Panels.GREY);
			y += 9;
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (modeButton != null) {
			modeButton.setMessage(modeName());
		}

		super.render(graphics, mouseX, mouseY, delta);
		renderTooltip(graphics, mouseX, mouseY);
	}
}

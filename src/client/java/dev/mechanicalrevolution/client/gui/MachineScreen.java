package dev.mechanicalrevolution.client.gui;

import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.machine.FluidTank;
import dev.mechanicalrevolution.blockentity.machine.MachineBlockEntity;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.machine.MachineMenu;
import dev.mechanicalrevolution.network.ClientBridge;

/** Window of all machines. Besides the slots it always shows speed, torque and load of the shaft. */
public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
	private static final Identifier TEXTURE = MechanicalRevolution.id("textures/gui/machine.png");
	private static final String KEY = "screen." + MechanicalRevolution.MOD_ID + ".machine.";
	private static final int SHEET = 256;
	private static final int SLOT_V = 200;
	private static final int ARROW_WIDTH = 22;
	private static final int TANK_HEIGHT = 54;
	private static final int TANK_Y = 20;
	private static final int STATUS_Y = 82;
	private static final int GLOWING = 0xFFD4651A;

	private final Inventory inventory;
	private @Nullable Button modeButton;

	public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		this.inventory = inventory;
		imageWidth = 176;
		imageHeight = 200;
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.literal("?"), button -> ClientBridge.openGuide(menu.kind().id()))
				.bounds(leftPos + imageWidth - 18, topPos + 4, 13, 13).build());
		modeButton = null;

		if (menu.kind().hasModes()) {
			modeButton = addRenderableWidget(Button.builder(modeName(), button -> minecraft.gameMode.handleInventoryButtonClick(
					menu.containerId, MachineMenu.SWITCH_MODE)).bounds(leftPos + 122, topPos + 38, 48, 18).build());
		}
	}

	private Component modeName() {
		return Component.translatable(KEY + (menu.mode() == 0 ? "mode_use" : "mode_hit"));
	}

	private void sprite(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, u, v, width, height, SHEET, SHEET);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
		sprite(graphics, leftPos, topPos, 0, 0, imageWidth, imageHeight);

		for (MachineKind.Place place : menu.kind().places()) {
			sprite(graphics, leftPos + place.x() - 1, topPos + place.y() - 1, 18 * place.role().ordinal(), SLOT_V, 18, 18);
		}

		renderProgress(graphics);
		renderTanks(graphics);

		if (menu.kind().fuelSlot() >= 0) {
			int height = (int) Math.ceil(14 * menu.fuel());
			sprite(graphics, leftPos + 82, topPos + 40, 72, SLOT_V, 14, 14);
			sprite(graphics, leftPos + 82, topPos + 40 + 14 - height, 86, SLOT_V + 14 - height, 14, height);
		}
	}

	private void renderProgress(GuiGraphics graphics) {
		MachineKind kind = menu.kind();

		if (kind == MachineKind.FAN || kind == MachineKind.PUMP) {
			return;
		}

		int x = leftPos + (kind == MachineKind.CRAFTER ? 123 : kind.recipeType() != null ? 84 : 26);
		int y = topPos + (kind.fuelSlot() >= 0 ? 22 : kind.recipeType() != null || kind == MachineKind.CRAFTER ? 39 : 60);
		sprite(graphics, x, y, 104, SLOT_V, ARROW_WIDTH, 16);
		sprite(graphics, x, y, 128, SLOT_V, (int) Math.round(ARROW_WIDTH * menu.progress()), 16);
	}

	private int tankX(FluidTank tank) {
		return leftPos + (tank.isInput() ? 8 : 152);
	}

	private List<FluidTank> tanks() {
		MachineBlockEntity machine = menu.machine(inventory.player);
		return machine == null ? List.of() : machine.tanks();
	}

	private void renderTanks(GuiGraphics graphics) {
		for (FluidTank tank : tanks()) {
			int x = tankX(tank);
			int y = topPos + TANK_Y;
			int filled = (int) Math.round((TANK_HEIGHT - 2) * tank.level());

			if (filled > 0) {
				int tint = FluidVariantRendering.getColor(tank.variant);
				// Liquids without a tint, such as lava, bring their colour in their picture.
				int color = (tint & 0xFFFFFF) == 0xFFFFFF ? GLOWING : 0xFF000000 | tint;
				graphics.fill(x + 1, y + TANK_HEIGHT - 1 - filled, x + 15, y + TANK_HEIGHT - 1, color);
				graphics.fill(x + 1, y + TANK_HEIGHT - 1 - filled, x + 15, y + TANK_HEIGHT - filled, 0x60FFFFFF);
			}

			// The frame has a see-through window, so glass marks appear in front of the liquid.
			sprite(graphics, x, y, 176, 0, 16, TANK_HEIGHT);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, 8, 7, Panels.WHITE);
		MachineBlockEntity machine = menu.machine(inventory.player);

		if (machine == null) {
			return;
		}

		double rpm = Math.abs(ClientKinetics.rpm(machine));
		double stress = ClientKinetics.stress(machine);
		graphics.drawString(font, Component.translatable(KEY + "speed", String.format(Locale.ROOT, "%.0f", rpm)), 12, STATUS_Y + 4,
				rpm < 8 ? Panels.YELLOW : Panels.WHITE);
		Component torque = Component.translatable(KEY + "torque", String.format(Locale.ROOT, "%.0f", menu.kind().torque()));
		graphics.drawString(font, torque, 164 - font.width(torque), STATUS_Y + 4, Panels.WHITE);
		String state = rpm < 8 ? "too_slow" : menu.isBusy() ? "busy" : "idle";
		graphics.drawString(font, Component.translatable(KEY + state), 12, STATUS_Y + 15, Panels.GREY);
		Panels.bar(graphics, 12, STATUS_Y + 27, 152, 3, stress, Panels.loadColor(stress));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (modeButton != null) {
			modeButton.setMessage(modeName());
		}

		super.render(graphics, mouseX, mouseY, delta);
		renderTooltip(graphics, mouseX, mouseY);

		for (FluidTank tank : tanks()) {
			int x = tankX(tank);

			if (mouseX >= x && mouseX < x + 16 && mouseY >= topPos + TANK_Y && mouseY < topPos + TANK_Y + TANK_HEIGHT) {
				Component name = tank.amount == 0 ? Component.translatable(KEY + "empty") : FluidVariantAttributes.getName(tank.variant);
				Component amount = Component.translatable(KEY + "buckets",
						String.format(Locale.ROOT, "%.2f", (double) tank.amount / FluidConstants.BUCKET));
				graphics.setComponentTooltipForNextFrame(font, List.of(name, amount), mouseX, mouseY);
			}
		}

		if (mouseY >= topPos + STATUS_Y + 25 && mouseY < topPos + STATUS_Y + 32 && mouseX >= leftPos + 12 && mouseX < leftPos + 164) {
			graphics.setComponentTooltipForNextFrame(font, List.of(Component.translatable(KEY + "load_hint")), mouseX, mouseY);
		}
	}
}

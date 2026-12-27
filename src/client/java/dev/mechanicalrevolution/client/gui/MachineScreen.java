package dev.mechanicalrevolution.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.machine.BuilderBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.FanBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.FluidTank;
import dev.mechanicalrevolution.blockentity.machine.MachineBlockEntity;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.machine.MachineMenu;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.power.Appliance;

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
	/** The building machine has room for its readings on the right. */
	private static final int BUILDER_X = 102;
	private static final int BUILDER_WIDTH = 66;
	private static final int LACKING_Y = 38;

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
			boolean builder = menu.kind() == MachineKind.BUILDER;
			modeButton = addRenderableWidget(Button.builder(modeName(), button -> minecraft.gameMode.handleInventoryButtonClick(
					menu.containerId, MachineMenu.SWITCH_MODE)).bounds(leftPos + (builder ? BUILDER_X : 122), topPos + (builder ? 58 : 38), builder ? BUILDER_WIDTH : 48,
					builder ? 16 : 18).build());
		}
	}

	private Component modeName() {
		boolean first = menu.mode() == 0;
		return Component.translatable(KEY + (menu.kind() == MachineKind.BUILDER ? first ? "mode_shown" : "mode_hidden" : first ? "mode_use" : "mode_hit"));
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
			gauge(graphics, 40, 72);
		} else if (menu.kind().isElectric()) {
			gauge(graphics, 48, 152);
		}
	}

	/** A flame or a battery that fills from below. Its full picture is to the right of the empty one. */
	private void gauge(GuiGraphics graphics, int y, int u) {
		int height = (int) Math.ceil(14 * menu.fuel());
		sprite(graphics, leftPos + 82, topPos + y, u, SLOT_V, 14, 14);
		sprite(graphics, leftPos + 82, topPos + y + 14 - height, u + 14, SLOT_V + 14 - height, 14, height);
	}

	private void renderProgress(GuiGraphics graphics) {
		MachineKind kind = menu.kind();

		if (kind == MachineKind.BUILDER) {
			Panels.bar(graphics, leftPos + BUILDER_X, topPos + 31, BUILDER_WIDTH, 3, menu.progress(), Panels.BRASS);
			return;
		}

		if (kind == MachineKind.FAN || kind == MachineKind.PUMP) {
			return;
		}

		int x = leftPos + (kind == MachineKind.CRAFTER ? 123 : kind.hasPath() ? 84 : 26);
		int y = topPos + (kind.fuelSlot() >= 0 ? 22 : kind.isElectric() ? 30 : kind.hasPath() ? 39 : 60);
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

		if (menu.kind().isElectric()) {
			renderSupply(graphics);
			return;
		}

		double rpm = Math.abs(ClientKinetics.rpm(machine));
		double stress = ClientKinetics.stress(machine);
		graphics.drawString(font, Component.translatable(KEY + "speed", String.format(Locale.ROOT, "%.0f", rpm)), 12, STATUS_Y + 4,
				rpm < 8 ? Panels.YELLOW : Panels.WHITE);
		Component torque = Component.translatable(KEY + "torque", String.format(Locale.ROOT, "%.0f", menu.kind().torque()));
		graphics.drawString(font, torque, 164 - font.width(torque), STATUS_Y + 4, Panels.WHITE);
		String state = rpm < 8 ? "too_slow" : menu.isBusy() ? "busy" : "idle";
		Component text = Component.translatable(KEY + state);

		if (machine instanceof BuilderBlockEntity builder) {
			graphics.drawString(font, builder.built() + " / " + builder.total(), BUILDER_X, 20, Panels.WHITE);
			text = rpm < 8 ? text : Component.translatable("reading." + MechanicalRevolution.MOD_ID + "." + builder.status().key());
			int x = BUILDER_X;

			for (BuilderBlockEntity.Lack lack : builder.lacking()) {
				ItemStack stack = new ItemStack(lack.item());
				graphics.renderItem(stack, x, LACKING_Y);
				graphics.renderItemDecorations(font, stack, x, LACKING_Y, Integer.toString(lack.amount()));
				x += 20;
			}
		}

		if (machine instanceof FanBlockEntity fan && rpm >= 8) {
			renderWind(graphics, fan);
		}

		graphics.drawString(font, text, 12, STATUS_Y + 15, Panels.GREY);
		Panels.bar(graphics, 12, STATUS_Y + 27, 152, 3, stress, Panels.loadColor(stress));
	}

	/** A fan has no slots, so there is room to tell what its wind does. */
	private void renderWind(GuiGraphics graphics, FanBlockEntity fan) {
		boolean ahead = fan.rpm() > 0;
		List<Component> lines = new ArrayList<>(List.of(Component.translatable(KEY + (ahead ? "wind_ahead" : "wind_back"), fan.reach())));

		if (ahead) {
			lines.add(Component.translatable(KEY + "air_" + fan.treatment()));
		}

		int y = 24;

		for (Component line : lines) {
			for (FormattedCharSequence row : font.split(line, imageWidth - 24)) {
				graphics.drawString(font, row, 12, y, lines.getFirst() == line ? Panels.WHITE : Panels.GREY);
				y += 10;
			}

			y += 4;
		}
	}

	/** What an electric machine shows instead of speed and torque. */
	private void renderSupply(GuiGraphics graphics) {
		boolean powered = menu.fuel() > 0;
		double kilowatts = Appliance.FURNACE.watts() / 1000;
		graphics.drawString(font, Component.translatable(KEY + "power", String.format(Locale.ROOT, "%.0f", kilowatts)), 12, STATUS_Y + 4, Panels.WHITE);
		Component charge = Component.translatable(KEY + "charge", String.format(Locale.ROOT, "%.0f", 100 * menu.fuel()));
		graphics.drawString(font, charge, 164 - font.width(charge), STATUS_Y + 4, powered ? Panels.WHITE : Panels.YELLOW);
		graphics.drawString(font, Component.translatable(KEY + (!powered ? "no_power" : menu.isBusy() ? "busy" : "idle")), 12, STATUS_Y + 15,
				powered ? Panels.GREY : Panels.YELLOW);
		Panels.bar(graphics, 12, STATUS_Y + 27, 152, 3, menu.fuel(), Panels.BRASS);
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

		if (menu.machine(inventory.player) instanceof BuilderBlockEntity builder && mouseY >= topPos + LACKING_Y && mouseY < topPos + LACKING_Y + 16) {
			int index = Math.floorDiv(mouseX - leftPos - BUILDER_X, 20);

			if (index >= 0 && index < builder.lacking().size()) {
				BuilderBlockEntity.Lack lack = builder.lacking().get(index);
				graphics.setComponentTooltipForNextFrame(font, List.of(Component.translatable(KEY + "lacking", new ItemStack(lack.item()).getHoverName(),
						lack.amount())), mouseX, mouseY);
			}
		}

		if (mouseY >= topPos + STATUS_Y + 25 && mouseY < topPos + STATUS_Y + 32 && mouseX >= leftPos + 12 && mouseX < leftPos + 164) {
			graphics.setComponentTooltipForNextFrame(font, List.of(Component.translatable(KEY + (menu.kind().isElectric() ? "charge_hint" : "load_hint"))), mouseX, mouseY);
		}
	}
}

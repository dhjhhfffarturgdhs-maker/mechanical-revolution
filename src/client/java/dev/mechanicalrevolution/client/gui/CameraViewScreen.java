package dev.mechanicalrevolution.client.gui;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.client.camera.CameraRemote;
import dev.mechanicalrevolution.entity.SeatEntity;
import dev.mechanicalrevolution.registry.ModEntities;

/**
 * Shows the world through a camera on the whole screen, drawn by the game itself. The eyes of the player move to an entity
 * that only exists on this computer; the player stays where he is.
 */
public final class CameraViewScreen extends Screen {
	private static final int BAR = 24;

	private final Screen parent;
	private final BlockPos via;
	private final BlockPos place;
	private final Entity eye;
	private final boolean hadHiddenGui;

	CameraViewScreen(Screen parent, BlockPos via, CameraBlockEntity camera) {
		super(Component.literal(camera.givenName()));
		this.parent = parent;
		this.via = via;
		place = camera.getBlockPos();
		eye = new SeatEntity(ModEntities.SEAT, camera.getLevel());
		hadHiddenGui = Minecraft.getInstance().options.hideGui;
	}

	/** Whether the player looks through a certain camera, whose own housing would be in the way. */
	public static boolean isLookingThrough(BlockPos camera) {
		return Minecraft.getInstance().screen instanceof CameraViewScreen view && view.place.equals(camera);
	}

	private @Nullable CameraBlockEntity camera() {
		return minecraft.level != null && minecraft.level.getBlockEntity(place) instanceof CameraBlockEntity camera && camera.isRunning() ? camera : null;
	}

	@Override
	protected void init() {
		look(0);
		// Without this the hand of the player would be in the picture.
		minecraft.options.hideGui = true;
		minecraft.setCameraEntity(eye);
		int middle = width / 2;
		int y = height - 21;
		String[] signs = {"←", "↑", "↓", "→", "−", "+"};
		Runnable[] actions = {() -> CameraRemote.turn(via, camera(), -MonitorScreen.STEP, 0), () -> CameraRemote.turn(via, camera(), 0, -MonitorScreen.STEP),
				() -> CameraRemote.turn(via, camera(), 0, MonitorScreen.STEP), () -> CameraRemote.turn(via, camera(), MonitorScreen.STEP, 0),
				() -> CameraRemote.zoom(via, camera(), -1), () -> CameraRemote.zoom(via, camera(), 1)};

		for (int index = 0; index < signs.length; index++) {
			Runnable action = actions[index];
			addRenderableWidget(Button.builder(Component.literal(signs[index]), button -> action.run())
					.bounds(middle - 66 + 20 * index + (index > 3 ? 8 : 0), y, 18, 18).build());
		}

		addRenderableWidget(Button.builder(Component.translatable(SettingsScreen.KEY + ".done"), button -> onClose()).bounds(width - 86, y, 80, 18).build());
	}

	/** Puts the eyes of the player to the glass of the camera. */
	private void look(float partialTick) {
		CameraBlockEntity camera = camera();

		if (camera != null) {
			CameraPose pose = camera.pose(partialTick);
			Vec3 from = camera.eye(pose);
			eye.snapTo(from.x, from.y - eye.getEyeHeight(), from.z, (float) pose.yaw(), (float) pose.pitch());
			eye.setOldPosAndRot(eye.position(), (float) pose.yaw(), (float) pose.pitch());
		}
	}

	@Override
	public void tick() {
		if (camera() == null) {
			onClose();
		}
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		CameraBlockEntity camera = camera();
		double degrees = new CameraPose(0, 0, 0).width() / width;
		CameraRemote.turn(via, camera, -dragX * degrees, -dragY * degrees);
		return camera != null;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
		CameraRemote.zoom(via, camera(), (int) Math.signum(amount));
		return true;
	}

	/** The world stays visible. Only the bars above and below belong to the window. */
	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		look(delta);
		graphics.fill(0, 0, width, BAR, 0xB0101317);
		graphics.fill(0, height - BAR, width, height, 0xB0101317);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		CameraBlockEntity camera = camera();

		if (camera == null || minecraft.level == null) {
			return;
		}

		if (minecraft.level.getGameTime() % 20 < 12) {
			graphics.fill(10, 9, 16, 15, Panels.RED);
		}

		String name = camera.givenName().isEmpty() ? camera.getBlockState().getBlock().getName().getString() : camera.givenName();
		graphics.drawString(font, name, 22, 8, Panels.WHITE);
		long minutes = (minecraft.level.getDayTime() + 6000) % 24_000 * 60 / 1000;
		String time = String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
		graphics.drawString(font, time, width - 10 - font.width(time), 8, Panels.WHITE);
	}

	/** Whatever closes the window, the player gets his eyes back. */
	@Override
	public void removed() {
		minecraft.options.hideGui = hadHiddenGui;

		if (minecraft.player != null) {
			minecraft.setCameraEntity(minecraft.player);
		}

		super.removed();
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

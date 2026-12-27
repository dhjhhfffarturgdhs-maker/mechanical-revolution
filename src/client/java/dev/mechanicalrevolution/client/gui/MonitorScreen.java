package dev.mechanicalrevolution.client.gui;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.MonitorBlockEntity;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.Watch;
import dev.mechanicalrevolution.client.camera.CameraStudio;
import dev.mechanicalrevolution.network.CameraPayloads;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.rail.Timetable;

/** The window of a monitor: all cameras on the left, the picture of the chosen one with its controls on the right. */
public final class MonitorScreen extends Screen {
	static final String KEY = "screen." + MechanicalRevolution.MOD_ID + ".monitor.";
	/** Turning step of one click in degrees, for a camera that does not zoom. */
	static final double STEP = 6;
	private static final int WIDTH = 312;
	private static final int HEIGHT = 222;
	private static final int LIST_WIDTH = 90;
	private static final int LIST_Y = 46;
	private static final int ROW = 15;
	private static final int ROWS = 8;
	private static final int PICTURE_X = 108;
	private static final int PICTURE_Y = 26;
	private static final int PICTURE_WIDTH = 192;
	private static final int PICTURE_HEIGHT = 144;
	private static final int CONTROLS_Y = 174;
	private static final int MOUSE_LEFT = 0;
	private static final int BLACK = 0xFF0C0E11;

	/** The block that was clicked: a monitor or a camera. */
	private final BlockPos via;
	private final boolean single;
	private @Nullable BlockPos shown;
	private int scroll;
	private boolean dragging;
	private @Nullable EditBox name;
	private @Nullable Button swing;
	private @Nullable Button watch;
	private @Nullable Button pause;

	private MonitorScreen(BlockPos via, boolean single, Component title) {
		super(title);
		this.via = via;
		this.single = single;
		shown = single ? via : null;
	}

	/** Opens the window for a monitor or for a single camera. */
	public static void open(BlockPos pos) {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.level != null) {
			boolean single = minecraft.level.getBlockEntity(pos) instanceof CameraBlockEntity;
			minecraft.setScreen(new MonitorScreen(pos, single, minecraft.level.getBlockState(pos).getBlock().getName()));
		}
	}

	private @Nullable MonitorBlockEntity monitor() {
		return single || minecraft.level == null ? null : MonitorBlockEntity.first(minecraft.level, via);
	}

	private List<MonitorBlockEntity.Feed> feeds() {
		MonitorBlockEntity monitor = monitor();
		return monitor == null ? List.of() : monitor.feeds();
	}

	/** The camera whose picture is shown, if the player's computer knows its part of the world. */
	private @Nullable CameraBlockEntity camera() {
		return shown != null && minecraft.level != null && minecraft.level.getBlockEntity(shown) instanceof CameraBlockEntity camera ? camera : null;
	}

	/** Changes a camera here at once and tells the server. */
	static void send(BlockPos via, CameraBlockEntity camera, String name, CameraPose pose, boolean swinging, Watch watch) {
		camera.setUp(name, pose, swinging, watch);
		ClientPlayNetworking.send(new CameraPayloads.SetUp(via, camera.getBlockPos(), name, pose, swinging, watch));
	}

	static void turn(BlockPos via, @Nullable CameraBlockEntity camera, double yaw, double pitch) {
		if (camera != null) {
			double share = camera.pose().width() / new CameraPose(0, 0, 0).width();
			send(via, camera, camera.givenName(), camera.pose().turned(share * yaw, share * pitch), camera.isSwinging(), camera.watch());
		}
	}

	static void zoom(BlockPos via, @Nullable CameraBlockEntity camera, int by) {
		if (camera != null) {
			send(via, camera, camera.givenName(), camera.pose().zoomed(camera.pose().zoom() + by), camera.isSwinging(), camera.watch());
		}
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT) / 2;
	}

	// ------------------------------------------------------------------------------------------ buttons

	private void button(String text, int x, int y, int buttonWidth, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(text), button -> action.run()).bounds(left() + x, top() + y, buttonWidth, 18).build());
	}

	@Override
	protected void init() {
		name = addRenderableWidget(new EditBox(font, left() + 12, top() + PICTURE_Y, LIST_WIDTH, 16, Component.translatable(KEY + "name")));
		name.setMaxLength(Timetable.LONGEST_NAME);
		name.setHint(Component.translatable(KEY + "name"));
		shown = single ? via : null;
		follow();
		name.setResponder(this::rename);

		int x = PICTURE_X;
		button("←", x, CONTROLS_Y, 18, () -> turn(via, camera(), -STEP, 0));
		button("↑", x + 20, CONTROLS_Y, 18, () -> turn(via, camera(), 0, -STEP));
		button("↓", x + 40, CONTROLS_Y, 18, () -> turn(via, camera(), 0, STEP));
		button("→", x + 60, CONTROLS_Y, 18, () -> turn(via, camera(), STEP, 0));
		button("−", x + 86, CONTROLS_Y, 18, () -> zoom(via, camera(), -1));
		button("+", x + 106, CONTROLS_Y, 18, () -> zoom(via, camera(), 1));
		addRenderableWidget(Button.builder(Component.translatable(KEY + "large"), button -> enlarge())
				.bounds(left() + x + 130, top() + CONTROLS_Y, PICTURE_WIDTH - 130, 18).build());
		swing = addRenderableWidget(Button.builder(Component.empty(), button -> change(true)).bounds(left() + x, top() + CONTROLS_Y + 21, 94, 18).build());
		watch = addRenderableWidget(Button.builder(Component.empty(), button -> change(false)).bounds(left() + x + 98, top() + CONTROLS_Y + 21, 94, 18).build());

		if (!single) {
			pause = addRenderableWidget(Button.builder(Component.empty(), button -> changePause()).bounds(left() + 12, top() + CONTROLS_Y, LIST_WIDTH, 18).build());
		}

		addRenderableWidget(Button.builder(Component.literal("?"), button -> ClientBridge.openGuide(single ? "camera" : "monitor"))
				.bounds(left() + 12, top() + CONTROLS_Y + 21, 18, 18).build());
		addRenderableWidget(Button.builder(Component.translatable(SettingsScreen.KEY + ".done"), button -> onClose())
				.bounds(left() + 33, top() + CONTROLS_Y + 21, LIST_WIDTH - 21, 18).build());
		describe();
	}

	private void rename(String text) {
		CameraBlockEntity camera = camera();

		if (camera != null && !Timetable.cleanName(text).equals(camera.givenName())) {
			send(via, camera, text, camera.pose(), camera.isSwinging(), camera.watch());
		}
	}

	private void change(boolean swings) {
		CameraBlockEntity camera = camera();

		if (camera != null) {
			send(via, camera, camera.givenName(), camera.pose(), swings != camera.isSwinging(), swings ? camera.watch() : camera.watch().next());
			describe();
		}
	}

	private void changePause() {
		MonitorBlockEntity monitor = monitor();

		if (monitor != null) {
			choose(monitor, shown == null ? monitor.getBlockPos() : shown, MonitorBlockEntity.nextPause(monitor.pause()));
			describe();
		}
	}

	private void choose(MonitorBlockEntity monitor, BlockPos camera, int newPause) {
		monitor.choose(camera, newPause);
		ClientPlayNetworking.send(new CameraPayloads.Choose(via, camera, newPause));
	}

	private void enlarge() {
		CameraBlockEntity camera = camera();

		if (camera != null && camera.isRunning()) {
			minecraft.setScreen(new CameraViewScreen(this, via, camera));
		}
	}

	/** Shows the camera that the monitor shows. */
	private void follow() {
		MonitorBlockEntity monitor = monitor();
		BlockPos chosen = monitor == null ? shown : monitor.chosen();
		boolean changed = chosen == null ? shown != null : !chosen.equals(shown);
		shown = chosen;

		if (name != null && (changed || !name.isFocused())) {
			CameraBlockEntity camera = camera();
			String present = camera == null ? "" : camera.givenName();

			if (!Timetable.cleanName(name.getValue()).equals(present)) {
				name.setValue(present);
			}
		}
	}

	/** Writes the present settings onto the buttons. */
	private void describe() {
		CameraBlockEntity camera = camera();

		if (swing != null && watch != null && name != null) {
			swing.active = camera != null;
			watch.active = camera != null;
			name.active = camera != null;
			swing.setMessage(Component.translatable(KEY + (camera != null && camera.isSwinging() ? "swing_on" : "swing_off")));
			watch.setMessage(Component.translatable(KEY + "watch_" + (camera == null ? "nobody" : camera.watch().key())));
		}

		MonitorBlockEntity monitor = monitor();

		if (pause != null) {
			int seconds = monitor == null ? 0 : MonitorBlockEntity.seconds(monitor.pause());
			pause.setMessage(seconds == 0 ? Component.translatable(KEY + "pause_never") : Component.translatable(KEY + "pause", seconds));
		}
	}

	@Override
	public void tick() {
		follow();
		describe();
		scroll = Math.clamp(scroll, 0, Math.max(0, feeds().size() - ROWS));

		// The window closes when somebody takes the block away.
		if (minecraft.level != null && minecraft.level.getBlockEntity(via) == null) {
			onClose();
		}
	}

	// ------------------------------------------------------------------------------------------ mouse

	private boolean isOnPicture(double x, double y) {
		return x >= left() + PICTURE_X && x < left() + PICTURE_X + PICTURE_WIDTH && y >= top() + PICTURE_Y && y < top() + PICTURE_Y + PICTURE_HEIGHT;
	}

	private int rowAt(double x, double y) {
		int row = (int) Math.floor((y - top() - LIST_Y) / ROW);
		return x >= left() + 12 && x < left() + 12 + LIST_WIDTH && row >= 0 && row < ROWS && row + scroll < feeds().size() ? row + scroll : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		setFocused(null);
		int row = rowAt(event.x(), event.y());
		MonitorBlockEntity monitor = monitor();

		if (event.button() != MOUSE_LEFT) {
			return false;
		} else if (row >= 0 && monitor != null) {
			choose(monitor, monitor.feeds().get(row).pos(), monitor.pause());
			follow();
			return true;
		}

		dragging = isOnPicture(event.x(), event.y());

		if (dragging && doubleClick) {
			enlarge();
		}

		return dragging;
	}

	/** Pulling at the picture turns the camera. */
	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (!dragging) {
			return super.mouseDragged(event, dragX, dragY);
		}

		double degrees = new CameraPose(0, 0, 0).width() / PICTURE_WIDTH;
		turn(via, camera(), -dragX * degrees, -dragY * degrees);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
		if (isOnPicture(mouseX, mouseY)) {
			zoom(via, camera(), (int) Math.signum(amount));
		} else {
			scroll = Math.clamp(scroll - (int) Math.signum(amount), 0, Math.max(0, feeds().size() - ROWS));
		}

		return true;
	}

	// ------------------------------------------------------------------------------------------ drawing

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Panels.plate(graphics, left(), top(), WIDTH, HEIGHT);
	}

	/** What stands instead of a picture, or null if there is one. */
	static @Nullable Component problem(@Nullable BlockPos shown, @Nullable CameraBlockEntity camera) {
		return shown == null ? Component.translatable(KEY + "no_cameras") : camera == null ? Component.translatable(KEY + "too_far")
				: !camera.isRunning() ? Component.translatable(KEY + "no_signal") : null;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawString(font, title, left() + 12, top() + 10, Panels.WHITE);
		CameraBlockEntity camera = camera();

		if (camera != null) {
			Component zoom = Component.translatable(KEY + "zoom", 1 << camera.pose().zoom());
			graphics.drawString(font, zoom, left() + WIDTH - 12 - font.width(zoom), top() + 10, Panels.BRASS);
		}

		list(graphics, mouseX, mouseY);
		picture(graphics, camera);

		if (isOnPicture(mouseX, mouseY) && camera != null && camera.isRunning() && !dragging) {
			graphics.setComponentTooltipForNextFrame(font, List.of(Component.translatable(KEY + "turn_hint")), mouseX, mouseY);
		}
	}

	private void picture(GuiGraphics graphics, @Nullable CameraBlockEntity camera) {
		int x = left() + PICTURE_X;
		int y = top() + PICTURE_Y;
		graphics.fill(x - 1, y - 1, x + PICTURE_WIDTH + 1, y + PICTURE_HEIGHT + 1, BLACK);
		Component problem = problem(shown, camera);
		Identifier texture = problem != null || camera == null ? CameraStudio.noise() : CameraStudio.picture(camera.getBlockPos(), CameraStudio.LARGE);

		if (texture != null) {
			// The numbers say that the whole picture is as large as the field, however many dots it has.
			graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, PICTURE_WIDTH, PICTURE_HEIGHT, PICTURE_WIDTH, PICTURE_HEIGHT);
		}

		if (problem != null) {
			int line = y + PICTURE_HEIGHT / 2 - 4;

			for (var text : font.split(problem, PICTURE_WIDTH - 20)) {
				int half = font.width(text) / 2;
				graphics.fill(x + PICTURE_WIDTH / 2 - half - 3, line - 2, x + PICTURE_WIDTH / 2 + half + 3, line + 10, 0xC0000000);
				graphics.drawString(font, text, x + PICTURE_WIDTH / 2 - half, line, Panels.WHITE);
				line += 12;
			}
		}
	}

	private void list(GuiGraphics graphics, int mouseX, int mouseY) {
		List<MonitorBlockEntity.Feed> feeds = feeds();
		int x = left() + 12;

		for (int field = 0; !single && field < ROWS; field++) {
			int index = field + scroll;
			int y = top() + LIST_Y + field * ROW;
			boolean used = index < feeds.size();
			boolean chosen = used && feeds.get(index).pos().equals(shown);
			graphics.fill(x, y, x + LIST_WIDTH, y + ROW - 1, chosen ? 0x80C9A04A : used && rowAt(mouseX, mouseY) == index ? 0xFF38404A : Panels.DARK);

			if (used) {
				MonitorBlockEntity.Feed feed = feeds.get(index);
				Component text = feed.name().isEmpty() ? Component.translatable(KEY + "camera", index + 1) : Component.literal(feed.name());
				graphics.fill(x + 3, y + 5, x + 6, y + 8, feed.running() ? Panels.GREEN : Panels.RED);
				graphics.drawString(font, font.plainSubstrByWidth(text.getString(), LIST_WIDTH - 14), x + 10, y + 3, Panels.WHITE);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

package dev.mechanicalrevolution.client.guide;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.client.gui.SettingsAccess;

/** The encyclopedia: search, subjects and pages on the left, the open page on the right. */
public final class GuideScreen extends Screen {
	private static final int ROW = 18;
	private static final int NARROWEST_TAB = 22;
	private static final int TABS_PER_ROW = 5;
	private static final int TABS_TOP = 27;
	private static final int HEADER = 30;
	private static final int MARGIN = 8;
	private static final int SELECTED = 0x60C9A04A;
	private static final int HOVERED = 0x30FFFFFF;
	private static final int MOUSE_LEFT = 0;
	private static final int MOUSE_BACK = 3;

	private static String lastPage = "";

	private final @Nullable Screen parent;
	private final GuideLibrary library = GuideLibrary.get();
	private final Deque<GuidePage> history = new ArrayDeque<>();
	private GuidePage page;
	private String category;
	private String query = "";
	private List<GuidePage> listed = List.of();
	private int listScroll;
	private int pageScroll;
	private @Nullable PageView view;
	private @Nullable EditBox search;
	private @Nullable Button back;
	private PageView.@Nullable Picture turning;

	private GuideScreen(@Nullable Screen parent, GuidePage page) {
		super(Component.translatable(GuidePage.KEY + "title"));
		this.parent = parent;
		this.page = page;
		category = page.category();
	}

	/** Has to be called while the game starts. */
	public static void initialize() {
		SceneRenderer.register();
	}

	/** Opens the page about a block, an item or a lesson. Without a name it goes on where the player has stopped reading. */
	public static void open(String name) {
		Minecraft minecraft = Minecraft.getInstance();
		GuidePage page = GuideLibrary.get().find(name.isEmpty() ? lastPage : name);

		if (page == null) {
			page = GuideLibrary.get().first();
		}

		if (page != null && minecraft.screen instanceof GuideScreen guide) {
			guide.open(page);
		} else if (page != null) {
			minecraft.setScreen(new GuideScreen(minecraft.screen, page));
		}
	}

	/** Names of all pages, in the order of their subjects. */
	public static List<String> pageNames() {
		return GuideLibrary.get().pageNames();
	}

	// ------------------------------------------------------------------------------------------ places

	private int panelWidth() {
		return Math.min(width - 12, 470);
	}

	private int panelHeight() {
		return Math.min(height - 12, 300);
	}

	private int left() {
		return (width - panelWidth()) / 2;
	}

	private int top() {
		return (height - panelHeight()) / 2;
	}

	/** Width of the left column. */
	private int side() {
		return Math.clamp(panelWidth() / 3, TABS_PER_ROW * NARROWEST_TAB + 2 * MARGIN, 152);
	}

	private int tab() {
		return (side() - 2 * MARGIN) / TABS_PER_ROW;
	}

	private int tabsBottom() {
		int rows = (library.categories().size() + TABS_PER_ROW - 1) / TABS_PER_ROW;
		return top() + TABS_TOP + rows * (ROW + 1);
	}

	private ScreenRectangle listWindow() {
		int from = tabsBottom() + 17;
		return new ScreenRectangle(left() + MARGIN, from, side() - 2 * MARGIN, top() + panelHeight() - MARGIN - from);
	}

	private ScreenRectangle pageWindow() {
		int from = left() + side() + MARGIN;
		return new ScreenRectangle(from, top() + HEADER, left() + panelWidth() - 2 * MARGIN - from, panelHeight() - HEADER - MARGIN);
	}

	private int greatestListScroll() {
		return Math.max(0, listed.size() * ROW - listWindow().height());
	}

	private int greatestPageScroll() {
		return view == null ? 0 : Math.max(0, view.height() - pageWindow().height());
	}

	// ------------------------------------------------------------------------------------------ contents

	@Override
	protected void init() {
		search = new EditBox(font, left() + MARGIN, top() + MARGIN, side() - 2 * MARGIN, 14, Component.translatable(GuidePage.KEY + "search"));
		search.setHint(Component.translatable(GuidePage.KEY + "search"));
		search.setMaxLength(40);
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			listScroll = 0;
			refreshList();
		});
		addRenderableWidget(search);
		back = addRenderableWidget(Button.builder(Component.literal("<"), button -> goBack())
				.bounds(left() + side() + MARGIN, top() + 7, 16, 16)
				.tooltip(Tooltip.create(Component.translatable(GuidePage.KEY + "back"))).build());
		addRenderableWidget(Button.builder(Component.literal("x"), button -> onClose())
				.bounds(left() + panelWidth() - MARGIN - 16, top() + 7, 16, 16).build());
		refreshList();
		showPage(pageScroll);
	}

	private void refreshList() {
		listed = query.isBlank() ? library.pagesOf(category) : library.search(query);
		listScroll = Math.clamp(listScroll, 0, greatestListScroll());
	}

	private void showPage(int scroll) {
		view = new PageView(page, font, pageWindow().width());
		pageScroll = Math.clamp(scroll, 0, greatestPageScroll());
		lastPage = page.id();

		if (back != null) {
			back.active = !history.isEmpty();
		}
	}

	private void open(GuidePage next) {
		if (next == page) {
			return;
		}

		history.push(page);
		page = next;
		showPage(0);

		if (query.isBlank() && !next.category().equals(category)) {
			category = next.category();
			listScroll = 0;
			refreshList();
		}
	}

	private void goBack() {
		if (!history.isEmpty()) {
			page = history.pop();
			category = page.category();
			refreshList();
			showPage(0);
		}
	}

	private void choose(String newCategory) {
		category = newCategory;
		listScroll = 0;
		query = "";

		if (search != null) {
			search.setValue("");
		}

		refreshList();
	}

	// ------------------------------------------------------------------------------------------ drawing

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.renderBackground(graphics, mouseX, mouseY, delta);
		Panels.plate(graphics, left(), top(), panelWidth(), panelHeight());
		graphics.fill(left() + side(), top() + MARGIN, left() + side() + 1, top() + panelHeight() - MARGIN, Panels.DARK);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		renderTabs(graphics, mouseX, mouseY);
		renderList(graphics, mouseX, mouseY);
		int x = left() + side() + MARGIN + 22;
		graphics.renderItem(page.iconStack(), x, top() + 7);
		graphics.drawString(font, font.plainSubstrByWidth(page.title().getString(), left() + panelWidth() - 30 - x - 20), x + 20, top() + 11, Panels.WHITE);

		if (view != null) {
			ScreenRectangle window = pageWindow();
			view.draw(graphics, window, pageScroll, mouseX, mouseY);
			scrollBar(graphics, window, pageScroll, view.height());
		}
	}

	private int categoryAt(double mouseX, double mouseY) {
		int column = (int) Math.floor((mouseX - left() - MARGIN) / tab());
		int row = (int) Math.floor((mouseY - top() - TABS_TOP) / (ROW + 1));
		int index = row * TABS_PER_ROW + column;
		return column >= 0 && column < TABS_PER_ROW && row >= 0 && index < library.categories().size() ? index : -1;
	}

	private void renderTabs(GuiGraphics graphics, int mouseX, int mouseY) {
		int hovered = categoryAt(mouseX, mouseY);

		for (int index = 0; index < library.categories().size(); index++) {
			GuideLibrary.Category tab = library.categories().get(index);
			int x = left() + MARGIN + index % TABS_PER_ROW * tab();
			int y = top() + TABS_TOP + index / TABS_PER_ROW * (ROW + 1);
			boolean selected = query.isBlank() && tab.id().equals(category);
			graphics.fill(x, y, x + tab() - 2, y + ROW, selected ? SELECTED : index == hovered ? HOVERED : Panels.DARK);
			graphics.renderItem(tab.iconStack(), x + (tab() - 18) / 2, y + 1);
		}

		if (hovered >= 0) {
			graphics.setComponentTooltipForNextFrame(font, List.of(name(library.categories().get(hovered).id())), mouseX, mouseY);
		}
	}

	private static Component name(String category) {
		return Component.translatable(GuidePage.KEY + "category." + category);
	}

	private @Nullable GuidePage listedAt(double mouseX, double mouseY) {
		ScreenRectangle window = listWindow();

		if (!window.containsPoint((int) mouseX, (int) mouseY)) {
			return null;
		}

		int index = ((int) mouseY - window.top() + listScroll) / ROW;
		return index < listed.size() ? listed.get(index) : null;
	}

	private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
		ScreenRectangle window = listWindow();
		graphics.drawString(font, query.isBlank() ? name(category) : Component.translatable(GuidePage.KEY + "search"), window.left(), window.top() - 12,
				Panels.BRASS);

		if (listed.isEmpty()) {
			int y = window.top();

			for (var line : font.split(Component.translatable(GuidePage.KEY + "nothing_found"), window.width())) {
				graphics.drawString(font, line, window.left(), y, Panels.GREY);
				y += 10;
			}

			return;
		}

		GuidePage hovered = listedAt(mouseX, mouseY);
		graphics.enableScissor(window.left(), window.top(), window.right(), window.bottom());
		int y = window.top() - listScroll;

		for (GuidePage entry : listed) {
			if (y + ROW > window.top() && y < window.bottom()) {
				if (entry == page || entry == hovered) {
					graphics.fill(window.left(), y, window.right() - 5, y + ROW - 1, entry == page ? SELECTED : HOVERED);
				}

				graphics.renderItem(entry.iconStack(), window.left(), y);
				String title = entry.title().getString();
				int room = window.width() - 26;
				boolean fits = font.width(title) <= room;
				graphics.drawString(font, fits ? title : font.plainSubstrByWidth(title, room - 6) + "...", window.left() + 19, y + 5, Panels.WHITE);

				if (entry == hovered && !fits) {
					graphics.setComponentTooltipForNextFrame(font, List.of(entry.title()), mouseX, mouseY);
				}
			}

			y += ROW;
		}

		graphics.disableScissor();
		scrollBar(graphics, new ScreenRectangle(window.left(), window.top(), window.width() - 6, window.height()), listScroll, listed.size() * ROW);
	}

	private static void scrollBar(GuiGraphics graphics, ScreenRectangle window, int scroll, int content) {
		if (content <= window.height()) {
			return;
		}

		int length = Math.max(12, window.height() * window.height() / content);
		int y = window.top() + (window.height() - length) * scroll / (content - window.height());
		graphics.fill(window.right() + 3, window.top(), window.right() + 6, window.bottom(), Panels.DARK);
		graphics.fill(window.right() + 3, y, window.right() + 6, y + length, Panels.GREY);
	}

	// ------------------------------------------------------------------------------------------ mouse and keyboard

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		setFocused(null);

		if (event.button() == MOUSE_BACK) {
			goBack();
			return true;
		} else if (event.button() != MOUSE_LEFT) {
			return false;
		}

		int tab = categoryAt(event.x(), event.y());
		GuidePage entry = listedAt(event.x(), event.y());

		if (tab >= 0) {
			choose(library.categories().get(tab).id());
		} else if (entry != null) {
			open(entry);
		} else if (view != null && view.hoveredPicture() != null) {
			turning = view.hoveredPicture();
		} else if (view != null && view.hoveredPage() != null) {
			open(view.hoveredPage());
		} else {
			return false;
		}

		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double sideways, double upwards) {
		if (turning != null) {
			turning.turn(sideways);
			return true;
		}

		return super.mouseDragged(event, sideways, upwards);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		turning = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
		if (mouseX < left() + side()) {
			listScroll = Math.clamp((int) (listScroll - amount * 2 * ROW), 0, greatestListScroll());
		} else {
			scrollPage((int) (-amount * 30));
		}

		return true;
	}

	private void scrollPage(int way) {
		pageScroll = Math.clamp(pageScroll + way, 0, greatestPageScroll());
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (search != null && search.isFocused()) {
			return super.keyPressed(event);
		}

		if (SettingsAccess.isGuideKey(event)) {
			onClose();
			return true;
		}

		int screenful = pageWindow().height() - 20;

		switch (event.key()) {
			case GLFW.GLFW_KEY_BACKSPACE -> goBack();
			case GLFW.GLFW_KEY_UP -> scrollPage(-20);
			case GLFW.GLFW_KEY_DOWN -> scrollPage(20);
			case GLFW.GLFW_KEY_PAGE_UP -> scrollPage(-screenful);
			case GLFW.GLFW_KEY_PAGE_DOWN -> scrollPage(screenful);
			default -> {
				return super.keyPressed(event);
			}
		}

		return true;
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}

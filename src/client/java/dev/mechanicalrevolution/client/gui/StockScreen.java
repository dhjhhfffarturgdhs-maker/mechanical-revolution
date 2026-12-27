package dev.mechanicalrevolution.client.gui;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.warehouse.StockTerminalBlockEntity;
import dev.mechanicalrevolution.network.AdjustPayload;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.WarehousePayloads;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.warehouse.Amounts;
import dev.mechanicalrevolution.warehouse.Cart;
import dev.mechanicalrevolution.warehouse.Order;

/** The window of a stock terminal: everything in the warehouse on the left, the order on the right. */
public final class StockScreen extends Screen {
	private static final String KEY = "screen." + MechanicalRevolution.MOD_ID + ".warehouse.";
	private static final int WIDTH = 304;
	private static final int HEIGHT = 202;
	private static final int BODY = 44;
	private static final int CELL_WIDTH = 24;
	private static final int CELL_HEIGHT = 20;
	private static final int COLUMNS = 7;
	private static final int ROWS = 6;
	private static final int CART_COLUMNS = 3;
	private static final int CART_CELL_WIDTH = 30;
	private static final int CART_X = 202;
	private static final int MOUSE_LEFT = 0;
	private static final int MOUSE_RIGHT = 1;
	/** Ticks between two looks at the shelves. */
	private static final int REFRESH = 20;

	/** An item with its name in the language of the player. */
	private record Ware(ItemVariant item, ItemStack stack, String name, long amount) {
	}

	private final StockTerminalBlockEntity terminal;
	private final BlockPos pos;
	private final Cart<ItemVariant> cart = new Cart<>(Order.MOST_LINES, Order.MOST_ITEMS);
	private final Map<ItemVariant, Long> amounts = new HashMap<>();
	private WarehousePayloads.Shelf shelf;
	private List<Ware> wares = List.of();
	private List<Ware> found = List.of();
	private int number;
	private int scroll;
	private int age;
	private @Nullable EditBox search;
	private @Nullable EditBox address;
	private @Nullable Button send;
	private @Nullable Button cancel;

	private StockScreen(StockTerminalBlockEntity terminal, WarehousePayloads.Shelf shelf) {
		super(terminal.getBlockState().getBlock().getName());
		this.terminal = terminal;
		this.shelf = shelf;
		pos = terminal.getBlockPos();
		number = terminal.value();
		show(shelf);
	}

	/** Opens the window or shows the news in the one that is already open. */
	public static void receive(Minecraft minecraft, WarehousePayloads.Shelf shelf) {
		if (minecraft.screen instanceof StockScreen screen && screen.pos.equals(shelf.pos())) {
			screen.show(shelf);
		} else if (shelf.open() && minecraft.level != null && minecraft.level.getBlockEntity(shelf.pos()) instanceof StockTerminalBlockEntity terminal) {
			minecraft.setScreen(new StockScreen(terminal, shelf));
		}
	}

	private void show(WarehousePayloads.Shelf news) {
		shelf = news;
		amounts.clear();
		news.entries().forEach(entry -> amounts.put(entry.item(), entry.amount()));
		cart.limit(this::available);
		// Ukrainian rules put the special letters of both languages where readers look for them.
		Collator order = Collator.getInstance(Locale.forLanguageTag("uk"));
		wares = news.entries().stream().map(entry -> {
			ItemStack stack = entry.item().toStack();
			return new Ware(entry.item(), stack, stack.getHoverName().getString(), entry.amount());
		}).sorted(Comparator.comparing(Ware::name, order)).toList();
		search();
	}

	private long available(ItemVariant item) {
		return amounts.getOrDefault(item, 0L);
	}

	private void search() {
		String query = search == null ? "" : search.getValue().strip().toLowerCase(Locale.ROOT);
		found = wares.stream().filter(ware -> ware.name.toLowerCase(Locale.ROOT).contains(query)).toList();
		scroll = Math.clamp(scroll, 0, greatestScroll());
	}

	private int greatestScroll() {
		return Math.max(0, (found.size() + COLUMNS - 1) / COLUMNS - ROWS);
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT) / 2;
	}

	// ------------------------------------------------------------------------------------------ buttons

	@Override
	protected void init() {
		String query = search == null ? "" : search.getValue();
		search = addRenderableWidget(new EditBox(font, left() + 12, top() + 24, COLUMNS * CELL_WIDTH, 16, Component.translatable(KEY + "search")));
		search.setHint(Component.translatable(KEY + "search"));
		search.setValue(query);
		search.setResponder(text -> search());

		String typed = address == null ? terminal.givenName() : address.getValue();
		int cartWidth = CART_COLUMNS * CART_CELL_WIDTH;
		address = addRenderableWidget(new EditBox(font, left() + CART_X, top() + 110, cartWidth, 16, Component.translatable(KEY + "address")));
		address.setMaxLength(Timetable.LONGEST_NAME);
		address.setHint(Component.translatable(KEY + "address"));
		address.setValue(typed);

		send = addRenderableWidget(Button.builder(Component.translatable(KEY + "send"), button -> send()).bounds(left() + CART_X, top() + 130, cartWidth, 20).build());
		cancel = addRenderableWidget(Button.builder(Component.translatable(KEY + "cancel"),
				button -> ClientPlayNetworking.send(new WarehousePayloads.Look(pos, true))).bounds(left() + CART_X, top() + 152, cartWidth, 20).build());

		addRenderableWidget(Button.builder(Component.literal("−"), button -> setNumber(number - 1)).bounds(left() + WIDTH - 44, top() + 5, 16, 16).build());
		addRenderableWidget(Button.builder(Component.literal("+"), button -> setNumber(number + 1)).bounds(left() + WIDTH - 26, top() + 5, 16, 16).build());
		addRenderableWidget(Button.builder(Component.literal("?"), button -> ClientBridge.openGuide("stock_terminal"))
				.bounds(left() + 12, top() + HEIGHT - 28, 20, 20).build());
		addRenderableWidget(Button.builder(Component.translatable(SettingsScreen.KEY + ".done"), button -> onClose())
				.bounds(left() + CART_X, top() + HEIGHT - 28, cartWidth, 20).build());
		updateButtons();
	}

	private void updateButtons() {
		if (send != null && cancel != null) {
			send.active = !cart.isEmpty() && shelf.orders() < StockTerminalBlockEntity.MOST_ORDERS;
			cancel.active = shelf.orders() > 0;
		}
	}

	private void setNumber(int wanted) {
		int change = minecraft.hasShiftDown() ? 10 * (wanted - number) : wanted - number;
		number = AdjustPayload.snap(number + change, terminal);
		ClientPlayNetworking.send(new AdjustPayload(pos, number));
		ClientPlayNetworking.send(new WarehousePayloads.Look(pos, false));
	}

	private void send() {
		List<WarehousePayloads.Entry> wanted = new ArrayList<>();
		cart.amounts().forEach((item, amount) -> wanted.add(new WarehousePayloads.Entry(item, amount)));

		if (!wanted.isEmpty() && address != null) {
			ClientPlayNetworking.send(new WarehousePayloads.Purchase(pos, address.getValue(), wanted));
			cart.clear();
		}
	}

	@Override
	public void tick() {
		super.tick();
		updateButtons();

		if (minecraft.player == null || !minecraft.player.isWithinBlockInteractionRange(pos, 4.0)
				|| !(minecraft.level.getBlockEntity(pos) instanceof StockTerminalBlockEntity)) {
			onClose();
		} else if (++age % REFRESH == 0) {
			ClientPlayNetworking.send(new WarehousePayloads.Look(pos, false));
		}
	}

	// -------------------------------------------------------------------------------------------- mouse

	/** Number of the field at a point, or -1. */
	private static int field(double x, double y, int columns, int rows, int cellWidth) {
		if (x < 0 || y < 0 || x >= columns * cellWidth || y >= rows * CELL_HEIGHT) {
			return -1;
		}

		return (int) (y / CELL_HEIGHT) * columns + (int) (x / cellWidth);
	}

	private @Nullable Ware wareAt(double x, double y) {
		int field = field(x - left() - 12, y - top() - BODY, COLUMNS, ROWS, CELL_WIDTH);
		int index = field + scroll * COLUMNS;
		return field >= 0 && index < found.size() ? found.get(index) : null;
	}

	private @Nullable ItemVariant lineAt(double x, double y) {
		int field = field(x - left() - CART_X, y - top() - BODY, CART_COLUMNS, Order.MOST_LINES / CART_COLUMNS, CART_CELL_WIDTH);
		return field >= 0 && field < cart.amounts().size() ? List.copyOf(cart.amounts().keySet()).get(field) : null;
	}

	private @Nullable ItemVariant itemAt(double x, double y) {
		Ware ware = wareAt(x, y);
		return ware == null ? lineAt(x, y) : ware.item;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		setFocused(null);
		ItemVariant item = itemAt(event.x(), event.y());

		if (item == null || event.button() != MOUSE_LEFT && event.button() != MOUSE_RIGHT) {
			return false;
		}

		boolean more = event.button() == MOUSE_LEFT;
		int step = !event.hasShiftDown() ? 1 : more ? item.toStack().getMaxStackSize() : Order.MOST_ITEMS;
		cart.add(item, more ? step : -step, available(item));
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
		ItemVariant line = lineAt(mouseX, mouseY);

		if (line != null) {
			int step = minecraft.hasShiftDown() ? line.toStack().getMaxStackSize() : 1;
			cart.add(line, amount > 0 ? step : -step, available(line));
		} else {
			scroll = Math.clamp(scroll - (int) Math.signum(amount), 0, greatestScroll());
		}

		return true;
	}

	// ------------------------------------------------------------------------------------------ drawing

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		Panels.plate(graphics, left(), top(), WIDTH, HEIGHT);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawString(font, title, left() + 12, top() + 9, Panels.WHITE);
		Component warehouse = Component.translatable(KEY + "number", number);
		graphics.drawString(font, warehouse, left() + WIDTH - 50 - font.width(warehouse), top() + 9, Panels.BRASS);
		graphics.drawString(font, Component.translatable(KEY + "order"), left() + CART_X, top() + 29, Panels.GREY);

		for (int field = 0; field < COLUMNS * ROWS; field++) {
			int index = field + scroll * COLUMNS;
			Ware ware = index < found.size() ? found.get(index) : null;
			cell(graphics, left() + 12 + field % COLUMNS * CELL_WIDTH, top() + BODY + field / COLUMNS * CELL_HEIGHT, CELL_WIDTH,
					ware == null ? ItemStack.EMPTY : ware.stack, ware == null ? 0 : ware.amount, ware != null && cart.amount(ware.item) > 0);
		}

		List<Map.Entry<ItemVariant, Integer>> lines = List.copyOf(cart.amounts().entrySet());

		for (int field = 0; field < Order.MOST_LINES; field++) {
			boolean used = field < lines.size();
			cell(graphics, left() + CART_X + field % CART_COLUMNS * CART_CELL_WIDTH, top() + BODY + field / CART_COLUMNS * CELL_HEIGHT, CART_CELL_WIDTH,
					used ? lines.get(field).getKey().toStack() : ItemStack.EMPTY, used ? lines.get(field).getValue() : 0, false);
		}

		scrollBar(graphics);
		status(graphics);
		tooltip(graphics, mouseX, mouseY);
	}

	private void cell(GuiGraphics graphics, int x, int y, int cellWidth, ItemStack stack, long amount, boolean chosen) {
		graphics.fill(x, y, x + cellWidth - 1, y + CELL_HEIGHT - 1, chosen ? 0x80C9A04A : Panels.DARK);

		if (!stack.isEmpty()) {
			int itemX = x + cellWidth - 19;
			graphics.renderItem(stack, itemX, y + 1);
			graphics.renderItemDecorations(font, stack, itemX, y + 1, Amounts.brief(amount));
		}
	}

	private void scrollBar(GuiGraphics graphics) {
		int greatest = greatestScroll();

		if (greatest > 0) {
			int x = left() + 13 + COLUMNS * CELL_WIDTH;
			int track = ROWS * CELL_HEIGHT;
			int length = Math.max(12, track * ROWS / (greatest + ROWS));
			int y = top() + BODY + (track - length) * scroll / greatest;
			graphics.fill(x, top() + BODY, x + 3, top() + BODY + track, Panels.DARK);
			graphics.fill(x, y, x + 3, y + length, Panels.GREY);
		}
	}

	/** One line about the warehouse, or what is wrong with it. */
	private void status(GuiGraphics graphics) {
		Component text = shelf.packers() == 0 ? Component.translatable(KEY + "no_packers", number)
				: wares.isEmpty() ? Component.translatable(KEY + "empty")
				: !shelf.complete() ? Component.translatable(KEY + "incomplete", wares.size())
				: Component.translatable(KEY + "status", shelf.packers(), shelf.orders());
		int color = shelf.packers() == 0 || wares.isEmpty() ? Panels.YELLOW : Panels.GREY;
		int y = top() + HEIGHT - 28;

		for (var line : font.split(text, COLUMNS * CELL_WIDTH - 24)) {
			graphics.drawString(font, line, left() + 38, y, color);
			y += 10;
		}
	}

	private void tooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		ItemVariant item = itemAt(mouseX, mouseY);

		if (item == null) {
			return;
		}

		List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, item.toStack()));
		lines.add(Component.translatable(KEY + "available", available(item)).withStyle(ChatFormatting.GRAY));
		Component shift = Component.translatable("key.keyboard.left.shift");
		lines.add(Component.translatable(KEY + "add_hint", shift).withStyle(ChatFormatting.DARK_GRAY));
		lines.add(Component.translatable(KEY + "remove_hint", shift).withStyle(ChatFormatting.DARK_GRAY));
		graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

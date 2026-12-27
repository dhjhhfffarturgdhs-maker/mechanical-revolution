package dev.mechanicalrevolution.client.guide;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;

import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.recipe.FluidPortion;

/** The contents of one page, arranged from top to bottom for a certain width. */
final class PageView {
	private static final int LINE = 10;
	private static final int SLOT = 18;
	private static final int GAP = 6;
	private static final int ARROW = 24;
	private static final int BADGE = 16;
	private static final int FRAME = 0xFF101418;
	private static final int TEXT = 0xFFE4E7EA;
	private static final int CHOICE_MILLIS = 1200;
	private static final float DRAG = 0.012F;
	/** Whoever has turned a picture once does not need the hint any more, and it would cover the picture. */
	private static boolean knowsHowToTurn;

	/** One paragraph, picture or row of the page. */
	private interface Piece {
		int height();

		void draw(GuiGraphics graphics, int x, int y);
	}

	private final GuideLibrary library = GuideLibrary.get();
	private final Font font;
	private final int width;
	private final List<Piece> pieces = new ArrayList<>();

	private ScreenRectangle window = new ScreenRectangle(0, 0, 0, 0);
	private int mouseX;
	private int mouseY;
	private @Nullable GuidePage hoveredPage;
	private @Nullable Picture hoveredPicture;
	private List<Component> tooltip = List.of();

	PageView(GuidePage page, Font font, int width) {
		this.font = font;
		this.width = width;
		lesson(page);
		explanations(page);
		numbers(page);
		recipes(page);

		if (!page.related().isEmpty()) {
			heading("related");
			page.related().stream().map(library::find).forEach(related -> pieces.add(new Link(related)));
		}

		pieces.add(space(GAP));
	}

	// ------------------------------------------------------------------------------------------ what is on a page

	private void lesson(GuidePage page) {
		for (int step = 1; step <= page.steps().size(); step++) {
			pieces.add(new Step(step, font.split(page.text("step" + step), width - BADGE - GAP)));
			picture(page.steps().get(step - 1));
			pieces.add(space(GAP));
		}
	}

	private void explanations(GuidePage page) {
		boolean first = true;

		for (String section : page.sections()) {
			heading(section);
			text(page.text(section), TEXT, 0);
			pieces.add(space(GAP));

			if (first) {
				examples(page);
				first = false;
			}
		}
	}

	private void examples(GuidePage page) {
		if (!page.scenes().isEmpty()) {
			heading("examples");
			page.scenes().forEach(this::picture);
		} else if (!page.items().isEmpty() && GuidePage.stack(page.items().getFirst()).getItem() instanceof BlockItem item) {
			pieces.add(new Picture(GuideScene.of(item.getBlock()), 84));
		} else {
			return;
		}

		pieces.add(space(GAP));
	}

	private void picture(String name) {
		GuideScene scene = library.scene(name);

		if (scene != null) {
			pieces.add(new Picture(scene, Math.min(190, width * 11 / 20)));
			text(Component.translatable(GuidePage.KEY + "scene." + name), Panels.GREY, 0);
			pieces.add(space(4));
		}
	}

	private void numbers(GuidePage page) {
		Map<List<Component>, ItemStack> found = new LinkedHashMap<>();

		for (Identifier id : page.items()) {
			ItemStack stack = GuidePage.stack(id);
			List<Component> lines = stack.getItem() instanceof BlockItem item ? GuideNumbers.of(item.getBlock()) : List.of();

			// Blocks that only differ in their colour are only mentioned once.
			if (!lines.isEmpty()) {
				found.putIfAbsent(lines, stack);
			}
		}

		if (!found.isEmpty()) {
			heading("numbers");
		}

		found.forEach((lines, stack) -> {
			if (found.size() == 1) {
				lines.forEach(line -> text(line, TEXT, 0));
			} else {
				pieces.add(new Name(stack));
				MutableComponent joined = Component.empty();
				lines.forEach(line -> joined.append(joined.getSiblings().isEmpty() ? "" : " · ").append(line));
				text(joined, Panels.GREY, SLOT + 2);
			}

			pieces.add(space(4));
		});
	}

	private void recipes(GuidePage page) {
		if (page.items().isEmpty()) {
			return;
		}

		Set<Item> items = new HashSet<>();
		page.items().forEach(id -> items.add(BuiltInRegistries.ITEM.getValue(id)));
		List<GuideRecipes.Card> cards = GuideRecipes.making(items);
		heading("recipes");

		if (cards.isEmpty()) {
			text(Component.translatable(GuidePage.KEY + "section.no_recipes"), TEXT, 0);
		}

		cards(cards, true);
		pieces.add(space(GAP));
		List<GuideRecipes.Card> processes = GuideRecipes.doneBy(items);

		if (!processes.isEmpty()) {
			heading("processes");
			cards(processes, false);
			pieces.add(space(GAP));
		}

		List<ItemStack> products = GuideRecipes.using(items);

		if (!products.isEmpty()) {
			heading("used_in");
			pieces.add(new ItemGrid(products));
			pieces.add(space(GAP));
		}
	}

	/**
	 * Puts as many recipes side by side as fit.
	 *
	 * @param named whether the name of the workbench or machine is written above every recipe
	 */
	private void cards(List<GuideRecipes.Card> cards, boolean named) {
		List<RecipeCard> row = new ArrayList<>();
		int used = 0;

		for (GuideRecipes.Card card : cards) {
			RecipeCard next = new RecipeCard(card, named);

			if (used > 0 && used + GAP + next.width > width) {
				pieces.add(new RecipeRow(row));
				row = new ArrayList<>();
				used = 0;
			}

			row.add(next);
			used += (used > 0 ? GAP : 0) + next.width;
		}

		if (!row.isEmpty()) {
			pieces.add(new RecipeRow(row));
		}
	}

	// ------------------------------------------------------------------------------------------ kinds of pieces

	private void heading(String section) {
		Component title = Component.translatable(GuidePage.KEY + "section." + section);
		pieces.add(new Piece() {
			@Override
			public int height() {
				return 15;
			}

			@Override
			public void draw(GuiGraphics graphics, int x, int y) {
				graphics.drawString(font, title, x, y + 2, Panels.BRASS);
				graphics.fill(x + font.width(title) + 6, y + 6, x + width, y + 7, 0x60000000 | Panels.BRASS & 0xFFFFFF);
			}
		});
	}

	private void text(Component text, int color, int indent) {
		List<FormattedCharSequence> lines = font.split(text, width - indent);
		pieces.add(new Piece() {
			@Override
			public int height() {
				return lines.size() * LINE;
			}

			@Override
			public void draw(GuiGraphics graphics, int x, int y) {
				lines(graphics, lines, x + indent, y, color);
			}
		});
	}

	private void lines(GuiGraphics graphics, List<FormattedCharSequence> lines, int x, int y, int color) {
		for (FormattedCharSequence line : lines) {
			graphics.drawString(font, line, x, y, color);
			y += LINE;
		}
	}

	private static Piece space(int height) {
		return new Piece() {
			@Override
			public int height() {
				return height;
			}

			@Override
			public void draw(GuiGraphics graphics, int x, int y) {
				// Nothing to see here.
			}
		};
	}

	/** One step of a lesson with its number in front. */
	private final class Step implements Piece {
		private final Component number;
		private final List<FormattedCharSequence> lines;

		private Step(int number, List<FormattedCharSequence> lines) {
			this.number = Component.literal(Integer.toString(number));
			this.lines = lines;
		}

		@Override
		public int height() {
			return Math.max(BADGE, lines.size() * LINE) + 4;
		}

		@Override
		public void draw(GuiGraphics graphics, int x, int y) {
			graphics.fill(x, y, x + BADGE, y + BADGE, Panels.BRASS);
			graphics.fill(x + 1, y + 1, x + BADGE - 1, y + BADGE - 1, FRAME);
			graphics.drawCenteredString(font, number, x + BADGE / 2, y + 4, Panels.WHITE);
			lines(graphics, lines, x + BADGE + GAP, y + 1, TEXT);
		}
	}

	/** A 3D scene that can be turned with the mouse. */
	final class Picture implements Piece {
		private final GuideScene scene;
		private final int height;
		private float yaw;

		private Picture(GuideScene scene, int height) {
			this.scene = scene;
			this.height = height;
			yaw = (float) Math.toRadians(45 + scene.turn());
		}

		@Override
		public int height() {
			return height + 4;
		}

		@Override
		public void draw(GuiGraphics graphics, int x, int y) {
			graphics.fill(x, y, x + width, y + height, FRAME);
			graphics.guiRenderState.submitPicturesInPictureState(new SceneState(scene, yaw, x, y, width, height, window));

			if (isInside(x, y, width, height)) {
				hoveredPicture = this;
			}
		}

		/** Turns the scene by a movement of the mouse in pixels. */
		void turn(double way) {
			yaw += (float) way * DRAG;
			knowsHowToTurn = true;
		}
	}

	/** An item with its name. */
	private final class Name implements Piece {
		private final ItemStack stack;

		private Name(ItemStack stack) {
			this.stack = stack;
		}

		@Override
		public int height() {
			return SLOT;
		}

		@Override
		public void draw(GuiGraphics graphics, int x, int y) {
			graphics.renderItem(stack, x, y);
			graphics.drawString(font, stack.getHoverName(), x + SLOT + 2, y + 4, Panels.WHITE);
		}
	}

	/** A line that leads to another page. */
	private final class Link implements Piece {
		private final GuidePage page;

		private Link(GuidePage page) {
			this.page = page;
		}

		@Override
		public int height() {
			return SLOT;
		}

		@Override
		public void draw(GuiGraphics graphics, int x, int y) {
			Component title = page.title();
			boolean hovered = isInside(x, y, SLOT + 4 + font.width(title), SLOT - 1);
			graphics.renderItem(page.iconStack(), x, y);
			graphics.drawString(font, title, x + SLOT + 2, y + 4, hovered ? Panels.YELLOW : TEXT);

			if (hovered) {
				hoveredPage = page;
			}
		}
	}

	/** Items side by side, as many as fit. */
	private final class ItemGrid implements Piece {
		private final List<ItemStack> stacks;
		private final int columns = Math.max(1, width / SLOT);

		private ItemGrid(List<ItemStack> stacks) {
			this.stacks = stacks;
		}

		@Override
		public int height() {
			return (stacks.size() + columns - 1) / columns * SLOT;
		}

		@Override
		public void draw(GuiGraphics graphics, int x, int y) {
			for (int index = 0; index < stacks.size(); index++) {
				slot(graphics, x + index % columns * SLOT, y + index / columns * SLOT, stacks.get(index), null, null);
			}
		}
	}

	/** Recipes side by side. */
	private final class RecipeRow implements Piece {
		private final List<RecipeCard> cards;

		private RecipeRow(List<RecipeCard> cards) {
			this.cards = cards;
		}

		@Override
		public int height() {
			return cards.stream().mapToInt(card -> card.height).max().orElse(0) + 4;
		}

		@Override
		public void draw(GuiGraphics graphics, int x, int y) {
			for (RecipeCard card : cards) {
				card.draw(graphics, x, y, height() - 4);
				x += card.width + GAP;
			}
		}
	}

	/** Ingredients on the left, the workbench or machine in the middle and results on the right. */
	private final class RecipeCard {
		private static final int RESULT_COLUMNS = 2;
		private static final int PADDING = 4;

		private final GuideRecipes.Card card;
		private final @Nullable Component label;
		private final int columns;
		private final int inputs;
		private final int results;
		private final int width;
		private final int height;

		private RecipeCard(GuideRecipes.Card card, boolean named) {
			this.card = card;
			label = !named ? null : card.label() == null ? card.station().getHoverName()
					: Component.translatable(GuidePage.KEY + "recipe." + card.label());
			inputs = card.inputs().size() + (card.fluidIn() == null ? 0 : 1);
			results = card.results().size() + (card.fluidOut() == null ? 0 : 1);
			columns = Math.clamp(inputs, 1, card.columns());
			int content = columns * SLOT + ARROW + Math.min(results, RESULT_COLUMNS) * SLOT;
			width = Math.max(content, label == null ? 0 : font.width(label)) + 2 * PADDING;
			int rows = Math.max((inputs + columns - 1) / columns, (results + RESULT_COLUMNS - 1) / RESULT_COLUMNS);
			height = 2 * PADDING + labelHeight() + Math.max(rows * SLOT, 30);
		}

		private int labelHeight() {
			return label == null ? 0 : LINE + 2;
		}

		private void draw(GuiGraphics graphics, int x, int y, int rowHeight) {
			graphics.fill(x, y, x + width, y + rowHeight, FRAME);

			if (label != null) {
				graphics.drawString(font, label, x + PADDING, y + PADDING, Panels.GREY);
			}

			int top = y + PADDING + labelHeight();
			int left = x + PADDING;

			for (int index = 0; index < inputs; index++) {
				int slotX = left + index % columns * SLOT;
				int slotY = top + index / columns * SLOT;

				if (index < card.inputs().size()) {
					List<ItemStack> choices = card.inputs().get(index);
					slot(graphics, slotX, slotY, current(choices), null, null);
				} else {
					fluid(graphics, slotX, slotY, card.fluidIn());
				}
			}

			left += columns * SLOT;
			graphics.renderItem(card.station(), left + 4, top);
			arrow(graphics, left + 4, top + 19);
			hover(left + 4, top, card.station(), null);
			left += ARROW;

			for (int index = 0; index < results; index++) {
				int slotX = left + index % RESULT_COLUMNS * SLOT;
				int slotY = top + index / RESULT_COLUMNS * SLOT;

				if (index < card.results().size()) {
					int percent = Math.round(card.chances().get(index) * 100);
					boolean sure = percent >= 100;
					slot(graphics, slotX, slotY, current(card.results().get(index)), sure ? null : percent + "%",
							sure ? null : Component.translatable(GuidePage.KEY + "recipe.chance", percent));
				} else {
					fluid(graphics, slotX, slotY, card.fluidOut());
				}
			}
		}

		private void arrow(GuiGraphics graphics, int x, int y) {
			graphics.fill(x, y + 3, x + 11, y + 6, Panels.GREY);

			for (int column = 0; column < 5; column++) {
				graphics.fill(x + 11 + column, y + column, x + 12 + column, y + 9 - column, Panels.GREY);
			}
		}

		private void fluid(GuiGraphics graphics, int x, int y, FluidPortion portion) {
			Component name = FluidVariantAttributes.getName(FluidVariant.of(portion.fluid()));
			slot(graphics, x, y, new ItemStack(portion.fluid().getBucket()), Integer.toString(portion.millibuckets()),
					Component.translatable(GuidePage.KEY + "recipe.fluid", name, portion.millibuckets()));
		}
	}

	/** The choice whose turn it is. Lists of the same length change together. */
	private static ItemStack current(List<ItemStack> choices) {
		return choices.isEmpty() ? ItemStack.EMPTY : choices.get((int) (Util.getMillis() / CHOICE_MILLIS % choices.size()));
	}

	/**
	 * Draws an item in a slot.
	 *
	 * @param badge text in the corner instead of the number of items
	 * @param extra further line for the tooltip
	 */
	private void slot(GuiGraphics graphics, int x, int y, ItemStack stack, @Nullable String badge, @Nullable Component extra) {
		graphics.fill(x, y, x + SLOT - 1, y + SLOT - 1, Panels.DARK);

		if (!stack.isEmpty()) {
			graphics.renderItem(stack, x, y);
			graphics.renderItemDecorations(font, stack, x, y, badge);
			hover(x, y, stack, extra);
		}
	}

	private void hover(int x, int y, ItemStack stack, @Nullable Component extra) {
		if (isInside(x, y, SLOT - 1, SLOT - 1)) {
			tooltip = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));

			if (extra != null) {
				tooltip.add(extra);
			}

			hoveredPage = library.explaining(BuiltInRegistries.ITEM.getKey(stack.getItem()));
		}
	}

	private boolean isInside(int x, int y, int width, int height) {
		return window.containsPoint(mouseX, mouseY) && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	// ------------------------------------------------------------------------------------------ use by the window

	int height() {
		return pieces.stream().mapToInt(Piece::height).sum();
	}

	/** Draws the visible part of the page and finds out what the mouse points at. */
	void draw(GuiGraphics graphics, ScreenRectangle window, int scroll, int mouseX, int mouseY) {
		this.window = window;
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		hoveredPage = null;
		hoveredPicture = null;
		tooltip = List.of();
		graphics.enableScissor(window.left(), window.top(), window.right(), window.bottom());
		int y = window.top() - scroll;

		for (Piece piece : pieces) {
			int height = piece.height();

			if (y + height > window.top() && y < window.bottom()) {
				piece.draw(graphics, window.left(), y);
			}

			y += height;
		}

		graphics.disableScissor();

		if (hoveredPicture != null && !knowsHowToTurn) {
			tooltip = List.of(Component.translatable(GuidePage.KEY + "turn_hint"));
		}

		if (!tooltip.isEmpty()) {
			graphics.setComponentTooltipForNextFrame(font, tooltip, mouseX, mouseY);
		}
	}

	/** The page a click would open. */
	@Nullable GuidePage hoveredPage() {
		return hoveredPage;
	}

	/** The scene below the mouse. */
	@Nullable Picture hoveredPicture() {
		return hoveredPicture;
	}
}

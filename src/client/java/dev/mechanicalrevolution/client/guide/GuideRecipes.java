package dev.mechanicalrevolution.client.guide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.item.UnfinishedItem;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.recipe.FluidPortion;
import dev.mechanicalrevolution.recipe.MachineRecipe;
import dev.mechanicalrevolution.registry.ModComponents;

/** Finds the recipes for and with an item among those the server has sent. */
public final class GuideRecipes {
	/**
	 * A recipe ready to be drawn.
	 *
	 * @param station  workbench, furnace or machine
	 * @param label    text key of the station, or null when the name of the machine is enough
	 * @param columns  width of the grid
	 * @param inputs   what fits into every cell; several choices take turns
	 * @param results  what comes out; several choices belong to the choices of the inputs
	 * @param chances  how likely each result is
	 * @param fluidIn  liquid that is used up
	 * @param fluidOut liquid that comes out
	 */
	record Card(ItemStack station, @Nullable String label, int columns, List<List<ItemStack>> inputs, List<List<ItemStack>> results, List<Float> chances,
			@Nullable FluidPortion fluidIn, @Nullable FluidPortion fluidOut) {
		int rows() {
			return Math.max(1, (inputs.size() + columns - 1) / columns);
		}

		/** Recipes with the same key only differ in their materials. */
		private Object shape() {
			return List.of(station.getItem(), columns, inputs.stream().map(List::isEmpty).toList(), results.stream().map(choices -> choices.getFirst().getCount()).toList());
		}
	}

	private static final String NEXT = "message." + MechanicalRevolution.MOD_ID + ".unfinished.next";
	private static final String NEXT_WITH = NEXT + "_with";

	/** From this number on, similar recipes share a card. */
	private static final int MANY = 9;

	private GuideRecipes() {
	}

	private static List<Recipe<?>> all() {
		if (Minecraft.getInstance().level == null) {
			return List.of();
		}

		List<Recipe<?>> result = new ArrayList<>();

		for (RecipeHolder<?> holder : Minecraft.getInstance().level.recipeAccess().getSynchronizedRecipes().recipes()) {
			result.add(holder.value());
		}

		return result;
	}

	/** All ways to make one of the items. For things on an assembly line this includes the last step, which makes something else of them. */
	static List<Card> making(Set<Item> items) {
		List<Card> cards = new ArrayList<>();

		for (Recipe<?> recipe : all()) {
			Card card = card(recipe);

			if (card != null && (card.results.stream().anyMatch(choices -> items.contains(choices.getFirst().getItem())) || items.contains(unfinished(card).getItem())
					|| card.fluidOut != null && items.contains(card.fluidOut.fluid().getBucket()))) {
				cards.add(card);
			}
		}

		// Machines come last, because players meet them later. Steps of an assembly line follow each other.
		cards.sort(Comparator.comparing((Card card) -> card.label == null).thenComparing(GuideRecipes::line).thenComparing(GuideRecipes::step));
		return cards.size() > MANY ? merged(cards) : cards;
	}

	/** What travels along the assembly line to which a recipe belongs. Nothing for all ordinary recipes. */
	private static ItemStack unfinished(Card card) {
		return Stream.concat(card.results.stream(), card.inputs.stream()).filter(choices -> !choices.isEmpty()).map(List::getFirst)
				.filter(stack -> UnfinishedItem.step(stack) > 0).findFirst().orElse(ItemStack.EMPTY);
	}

	private static String line(Card card) {
		ItemStack unfinished = unfinished(card);
		return unfinished.isEmpty() ? "" : unfinished.getItem().getDescriptionId();
	}

	/** Number of the step within its line, counted from 1, or 0. */
	private static int step(Card card) {
		int before = card.inputs.isEmpty() || card.inputs.getFirst().isEmpty() ? 0 : UnfinishedItem.step(card.inputs.getFirst().getFirst());
		return unfinished(card).isEmpty() ? 0 : before + 1;
	}

	/** What has to be done next with an unfinished item, or null if no machine can do anything with it. */
	public static @Nullable Component nextStep(ItemStack stack) {
		for (Recipe<?> recipe : all()) {
			if (recipe instanceof MachineRecipe machine && !machine.inputs().isEmpty() && machine.inputs().getFirst().fits(stack)) {
				Card card = machineCard(machine);
				Component station = card.station.getHoverName();

				if (card.inputs.size() > 1 && !card.inputs.get(1).isEmpty()) {
					return Component.translatable(NEXT_WITH, station, card.inputs.get(1).getFirst().getHoverName());
				} else if (card.fluidIn != null) {
					return Component.translatable(NEXT_WITH, station, FluidVariantAttributes.getName(FluidVariant.of(card.fluidIn.fluid())));
				}

				return Component.translatable(NEXT, station);
			}
		}

		return null;
	}

	/** Shows recipes that only differ in their materials as one, whose cells change together. */
	private static List<Card> merged(List<Card> cards) {
		Map<Object, List<Card>> families = new LinkedHashMap<>();

		for (Card card : cards) {
			// Everything a machine makes is worth a card of its own.
			families.computeIfAbsent(card.label == null ? card : card.shape(), key -> new ArrayList<>()).add(card);
		}

		return families.values().stream().map(family -> family.size() == 1 ? family.getFirst() : merge(family)).toList();
	}

	private static Card merge(List<Card> family) {
		Card first = family.getFirst();
		List<List<ItemStack>> inputs = new ArrayList<>();

		for (int cell = 0; cell < first.inputs.size(); cell++) {
			int index = cell;
			List<List<ItemStack>> choices = family.stream().map(card -> card.inputs.get(index)).toList();
			boolean same = choices.stream().allMatch(stacks -> stacks.size() == choices.getFirst().size()
					&& (stacks.isEmpty() || ItemStack.isSameItemSameComponents(stacks.getFirst(), choices.getFirst().getFirst())));
			inputs.add(same ? choices.getFirst() : choices.stream().map(List::getFirst).toList());
		}

		return new Card(first.station, first.label, first.columns, inputs, List.of(family.stream().map(card -> card.results.getFirst().getFirst()).toList()),
				first.chances, null, null);
	}

	/** Everything one of the items can process, if it is a machine. */
	static List<Card> doneBy(Set<Item> items) {
		return all().stream().filter(recipe -> recipe instanceof MachineRecipe).map(GuideRecipes::card)
				.filter(card -> card != null && items.contains(card.station.getItem())).toList();
	}

	/** Results of all recipes that need one of the items, each only once. */
	static List<ItemStack> using(Set<Item> items) {
		Map<Item, ItemStack> found = new LinkedHashMap<>();

		for (Recipe<?> recipe : all()) {
			Card card = card(recipe);

			if (card == null || card.results.isEmpty() && card.fluidOut == null) {
				continue;
			}

			boolean needed = card.inputs.stream().anyMatch(choices -> choices.stream().anyMatch(stack -> items.contains(stack.getItem())))
					|| card.fluidIn != null && items.contains(card.fluidIn.fluid().getBucket());
			ItemStack result = card.results.isEmpty() ? new ItemStack(card.fluidOut.fluid().getBucket()) : card.results.getFirst().getFirst();

			if (needed && !items.contains(result.getItem()) && !result.isEmpty()) {
				found.putIfAbsent(result.getItem(), result.copyWithCount(1));
			}
		}

		return List.copyOf(found.values());
	}

	private static @Nullable Card card(Recipe<?> recipe) {
		if (recipe instanceof MachineRecipe machine) {
			return machineCard(machine);
		}

		ContextMap context = SlotDisplayContext.fromLevel(Minecraft.getInstance().level);

		for (RecipeDisplay display : recipe.display()) {
			if (display instanceof ShapedCraftingRecipeDisplay shaped) {
				return craftingCard(shaped.width(), shaped.ingredients(), shaped.result(), context);
			} else if (display instanceof ShapelessCraftingRecipeDisplay shapeless) {
				return craftingCard(3, shapeless.ingredients(), shapeless.result(), context);
			} else if (display instanceof FurnaceRecipeDisplay furnace) {
				boolean blasting = recipe instanceof BlastingRecipe;
				return new Card(new ItemStack(blasting ? Items.BLAST_FURNACE : Items.FURNACE), blasting ? "blast_furnace" : "furnace", 1,
						List.of(furnace.ingredient().resolveForStacks(context)), List.of(List.of(furnace.result().resolveForFirstStack(context))), List.of(1.0F),
						null, null);
			} else if (recipe.getType() == RecipeType.STONECUTTING) {
				List<List<ItemStack>> stones = recipe.placementInfo().ingredients().stream().map(GuideRecipes::choices).toList();
				return new Card(new ItemStack(Items.STONECUTTER), "stonecutter", 1, stones, List.of(List.of(display.result().resolveForFirstStack(context))),
						List.of(1.0F), null, null);
			}
		}

		return null;
	}

	private static Card craftingCard(int columns, List<SlotDisplay> ingredients, SlotDisplay result, ContextMap context) {
		return new Card(new ItemStack(Items.CRAFTING_TABLE), "bench", columns, ingredients.stream().map(slot -> slot.resolveForStacks(context)).toList(),
				List.of(List.of(result.resolveForFirstStack(context))), List.of(1.0F), null, null);
	}

	private static List<ItemStack> choices(Ingredient ingredient) {
		return ingredient.items().map((Holder<Item> item) -> new ItemStack(item, 1)).toList();
	}

	private static Card machineCard(MachineRecipe recipe) {
		List<List<ItemStack>> inputs = new ArrayList<>();

		for (MachineRecipe.Input input : recipe.inputs()) {
			inputs.add(input.item().items().map((Holder<Item> item) -> {
				ItemStack stack = new ItemStack(item, input.count());

				if (input.step() > 0) {
					stack.set(ModComponents.ASSEMBLY_STEP, input.step());
				}

				return stack;
			}).toList());
		}

		return new Card(new ItemStack(BuiltInRegistries.ITEM.getValue(station(recipe.kind()))), null, 3, Collections.unmodifiableList(inputs),
				recipe.results().stream().map(result -> List.of(result.item())).toList(), recipe.results().stream().map(MachineRecipe.Result::chance).toList(),
				recipe.fluid().orElse(null), recipe.fluidResult().orElse(null));
	}

	private static Identifier station(MachineKind kind) {
		return MechanicalRevolution.id(kind.id());
	}
}

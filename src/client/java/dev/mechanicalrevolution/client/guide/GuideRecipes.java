package dev.mechanicalrevolution.client.guide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.recipe.FluidPortion;
import dev.mechanicalrevolution.recipe.MachineRecipe;

/** Finds the recipes for and with an item among those the server has sent. */
final class GuideRecipes {
	/**
	 * A recipe ready to be drawn.
	 *
	 * @param station  workbench, furnace or machine
	 * @param label    text key of the station, or null when the name of the machine is enough
	 * @param columns  width of the grid
	 * @param inputs   what fits into every cell; several choices take turns
	 * @param results  what comes out
	 * @param chances  how likely each result is
	 * @param fluidIn  liquid that is used up
	 * @param fluidOut liquid that comes out
	 */
	record Card(ItemStack station, @Nullable String label, int columns, List<List<ItemStack>> inputs, List<ItemStack> results, List<Float> chances,
			@Nullable FluidPortion fluidIn, @Nullable FluidPortion fluidOut) {
		int rows() {
			return Math.max(1, (inputs.size() + columns - 1) / columns);
		}
	}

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

	/** All ways to make one of the items. */
	static List<Card> making(Set<Item> items) {
		List<Card> cards = new ArrayList<>();

		for (Recipe<?> recipe : all()) {
			Card card = card(recipe);

			if (card != null && (card.results.stream().anyMatch(stack -> items.contains(stack.getItem()))
					|| card.fluidOut != null && items.contains(card.fluidOut.fluid().getBucket()))) {
				cards.add(card);
			}
		}

		// Machines come last, because players meet them later.
		cards.sort((first, second) -> Boolean.compare(first.label == null, second.label == null));
		return cards;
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
			ItemStack result = card.results.isEmpty() ? new ItemStack(card.fluidOut.fluid().getBucket()) : card.results.getFirst();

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
						List.of(furnace.ingredient().resolveForStacks(context)), List.of(furnace.result().resolveForFirstStack(context)), List.of(1.0F),
						null, null);
			}
		}

		return null;
	}

	private static Card craftingCard(int columns, List<SlotDisplay> ingredients, SlotDisplay result, ContextMap context) {
		return new Card(new ItemStack(Items.CRAFTING_TABLE), "bench", columns, ingredients.stream().map(slot -> slot.resolveForStacks(context)).toList(),
				List.of(result.resolveForFirstStack(context)), List.of(1.0F), null, null);
	}

	private static Card machineCard(MachineRecipe recipe) {
		List<List<ItemStack>> inputs = new ArrayList<>();

		for (MachineRecipe.Input input : recipe.inputs()) {
			inputs.add(input.item().items().map((Holder<Item> item) -> new ItemStack(item, input.count())).toList());
		}

		return new Card(new ItemStack(BuiltInRegistries.ITEM.getValue(station(recipe.kind()))), null, 3, Collections.unmodifiableList(inputs),
				recipe.results().stream().map(MachineRecipe.Result::item).toList(), recipe.results().stream().map(MachineRecipe.Result::chance).toList(),
				recipe.fluid().orElse(null), recipe.fluidResult().orElse(null));
	}

	private static Identifier station(MachineKind kind) {
		return MechanicalRevolution.id(kind.id());
	}
}

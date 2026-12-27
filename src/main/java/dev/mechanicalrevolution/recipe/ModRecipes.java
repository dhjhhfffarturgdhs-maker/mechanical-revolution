package dev.mechanicalrevolution.recipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.machine.MachineKind;

/** One recipe type for every processing machine. */
public final class ModRecipes {
	private static final Map<MachineKind, RecipeType<MachineRecipe>> TYPES = new EnumMap<>(MachineKind.class);
	private static final Map<MachineKind, RecipeSerializer<MachineRecipe>> SERIALIZERS = new EnumMap<>(MachineKind.class);

	private static RecipeManager sortedManager;
	private static final Map<MachineKind, List<MachineRecipe>> SORTED = new EnumMap<>(MachineKind.class);

	private ModRecipes() {
	}

	public static void initialize() {
		for (MachineKind kind : MachineKind.values()) {
			String name = kind.recipeType();

			if (name == null) {
				continue;
			}

			TYPES.put(kind, Registry.register(BuiltInRegistries.RECIPE_TYPE, MechanicalRevolution.id(name), new RecipeType<>() {
				@Override
				public String toString() {
					return name;
				}
			}));
			RecipeSerializer<MachineRecipe> serializer = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
					MechanicalRevolution.id(name), new MachineRecipe.Serializer(kind));
			SERIALIZERS.put(kind, serializer);
			RecipeSynchronization.synchronizeRecipeSerializer(serializer);
		}

		// The encyclopedia shows how things are crafted, including changes made by data packs.
		RecipeSynchronization.synchronizeRecipeSerializer(RecipeSerializer.SHAPED_RECIPE);
		RecipeSynchronization.synchronizeRecipeSerializer(RecipeSerializer.SHAPELESS_RECIPE);
		RecipeSynchronization.synchronizeRecipeSerializer(RecipeSerializer.SMELTING_RECIPE);
		RecipeSynchronization.synchronizeRecipeSerializer(RecipeSerializer.BLASTING_RECIPE);
		RecipeSynchronization.synchronizeRecipeSerializer(BuiltInRegistries.RECIPE_SERIALIZER.getValue(Identifier.withDefaultNamespace("stonecutting")));
	}

	public static RecipeType<MachineRecipe> type(MachineKind kind) {
		return TYPES.get(kind);
	}

	static RecipeSerializer<MachineRecipe> serializer(MachineKind kind) {
		return SERIALIZERS.get(kind);
	}

	/** All recipes of a machine that the server knows. Sorted out once after every data pack reload. */
	public static List<MachineRecipe> all(ServerLevel level, MachineKind kind) {
		RecipeManager manager = level.recipeAccess();

		if (manager != sortedManager) {
			sortedManager = manager;
			SORTED.clear();

			for (RecipeHolder<?> holder : manager.getRecipes()) {
				if (holder.value() instanceof MachineRecipe recipe) {
					SORTED.computeIfAbsent(recipe.kind(), any -> new ArrayList<>()).add(recipe);
				}
			}

			// Demanding recipes first, so that a simple one with the same metal does not get in the way.
			SORTED.values().forEach(list -> list.sort(Comparator.comparingInt(ModRecipes::demand).reversed()));
		}

		return SORTED.getOrDefault(kind.cookbook(), List.of());
	}

	private static int demand(MachineRecipe recipe) {
		return 100 * recipe.inputs().size() + (recipe.fluid().isPresent() ? 50 : 0)
				+ recipe.inputs().stream().mapToInt(MachineRecipe.Input::count).sum();
	}
}

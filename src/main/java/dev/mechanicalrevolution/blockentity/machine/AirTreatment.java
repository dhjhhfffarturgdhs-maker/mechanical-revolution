package dev.mechanicalrevolution.blockentity.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.recipe.MachineRecipe;
import dev.mechanicalrevolution.recipe.ModRecipes;

/** What the wind of a fan does to items after it has blown through water, fire or lava. */
enum AirTreatment {
	/** Ordinary wind. */
	NONE(ParticleTypes.CLOUD),
	WASHING(ParticleTypes.SPLASH),
	SMOKING(ParticleTypes.SMOKE),
	SMELTING(ParticleTypes.FLAME);

	/** What can be seen in the wind. */
	final ParticleOptions particle;

	AirTreatment(ParticleOptions particle) {
		this.particle = particle;
	}

	/** Name for texts. */
	String key() {
		return this == NONE ? "plain" : name().toLowerCase(Locale.ROOT);
	}

	/** What wind picks up inside a block. */
	static AirTreatment of(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		if (state.getFluidState().is(FluidTags.LAVA)) {
			return SMELTING;
		}

		if (state.getFluidState().is(FluidTags.WATER)) {
			return WASHING;
		}

		return state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state) ? SMOKING : NONE;
	}

	/** What becomes of a whole stack, or nothing at all when this wind does not change it. */
	List<ItemStack> apply(ServerLevel level, ItemStack stack) {
		return switch (this) {
			case NONE -> List.of();
			case WASHING -> wash(level, stack);
			case SMOKING -> cook(level, stack, RecipeType.SMOKING);
			case SMELTING -> {
				List<ItemStack> metal = cook(level, stack, RecipeType.BLASTING);
				yield metal.isEmpty() ? cook(level, stack, RecipeType.SMELTING) : metal;
			}
		};
	}

	private static List<ItemStack> cook(ServerLevel level, ItemStack stack, RecipeType<? extends AbstractCookingRecipe> type) {
		SingleRecipeInput input = new SingleRecipeInput(stack);
		return level.recipeAccess().getRecipeFor(type, input, level).map(RecipeHolder::value).map(recipe -> {
			ItemStack result = recipe.assemble(input, level.registryAccess());
			return stacks(result, result.getCount() * stack.getCount());
		}).orElse(List.of());
	}

	/** Uses the simple recipes of the washing machine, those with a single item. */
	private static List<ItemStack> wash(ServerLevel level, ItemStack stack) {
		for (MachineRecipe recipe : ModRecipes.all(level, MachineKind.WASHER)) {
			if (recipe.inputs().size() != 1 || recipe.inputs().getFirst().count() != 1 || !recipe.uses(stack)) {
				continue;
			}

			List<ItemStack> results = new ArrayList<>();

			for (MachineRecipe.Result result : recipe.results()) {
				int count = 0;

				for (int item = 0; item < stack.getCount(); item++) {
					count += level.getRandom().nextFloat() < result.chance() ? result.item().getCount() : 0;
				}

				results.addAll(stacks(result.item(), count));
			}

			return results;
		}

		return List.of();
	}

	private static List<ItemStack> stacks(ItemStack kind, int count) {
		List<ItemStack> result = new ArrayList<>();

		for (int left = count; left > 0; left -= kind.getMaxStackSize()) {
			result.add(kind.copyWithCount(Math.min(left, kind.getMaxStackSize())));
		}

		return result;
	}
}

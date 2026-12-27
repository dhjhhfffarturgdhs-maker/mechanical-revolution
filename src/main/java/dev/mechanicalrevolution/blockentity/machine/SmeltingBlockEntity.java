package dev.mechanicalrevolution.blockentity.machine;

import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.recipe.MachineRecipe;

/** Melts alloys and smelts up to eight items at once. Where the heat comes from is up to the subclass. */
public abstract class SmeltingBlockEntity extends ProcessingBlockEntity {
	private static final int BATCH = 8;
	private static final int BATCH_TICKS = 160;

	protected SmeltingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, MachineKind kind) {
		super(type, pos, state, kind);
	}

	@Override
	protected @Nullable MachineRecipe findRecipe(ServerLevel level) {
		MachineRecipe alloy = super.findRecipe(level);

		if (alloy != null) {
			return alloy;
		}

		for (int slot = 0; slot < kind().inputs(); slot++) {
			ItemStack stack = getItem(slot);
			AbstractCookingRecipe cooking = stack.isEmpty() ? null : cooking(level, stack);

			if (cooking != null) {
				return batch(level, stack, cooking);
			}
		}

		return null;
	}

	private static @Nullable AbstractCookingRecipe cooking(ServerLevel level, ItemStack stack) {
		SingleRecipeInput input = new SingleRecipeInput(stack);
		var blasting = level.recipeAccess().getRecipeFor(RecipeType.BLASTING, input, level).map(RecipeHolder::value);

		if (blasting.isPresent()) {
			return blasting.get();
		}

		return level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level).map(RecipeHolder::value).orElse(null);
	}

	/** Turns a recipe for one item in an ordinary furnace into one for a whole batch. */
	private static MachineRecipe batch(ServerLevel level, ItemStack stack, AbstractCookingRecipe cooking) {
		ItemStack result = cooking.assemble(new SingleRecipeInput(stack), level.registryAccess());
		int count = Math.min(BATCH, Math.min(stack.getCount(), result.getMaxStackSize() / Math.max(1, result.getCount())));
		return new MachineRecipe(MachineKind.FURNACE, List.of(new MachineRecipe.Input(Ingredient.of(stack.getItem()), count)),
				Optional.empty(), List.of(new MachineRecipe.Result(result.copyWithCount(result.getCount() * count), 1.0F)),
				Optional.empty(), BATCH_TICKS);
	}

	@Override
	protected boolean knowsItem(ServerLevel server, ItemStack stack) {
		return super.knowsItem(server, stack) || cooking(server, stack) != null;
	}
}

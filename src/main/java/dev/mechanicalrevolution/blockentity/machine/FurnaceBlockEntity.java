package dev.mechanicalrevolution.blockentity.machine;

import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.blockentity.FuelBurner;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.recipe.MachineRecipe;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/**
 * Melts alloys and smelts up to eight items at once. A blower on the shaft makes the fire hot enough, so it needs both fuel
 * and rotation.
 */
public class FurnaceBlockEntity extends ProcessingBlockEntity {
	private static final int BATCH = 8;

	private final FuelBurner burner = new FuelBurner(this, kind().fuelSlot());

	public FurnaceBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.INDUSTRIAL_FURNACE, pos, state, MachineKind.FURNACE);
	}

	@Override
	protected boolean isReady(ServerLevel level, double rate) {
		return burner.tick(level, rate > 0) && rate > 0;
	}

	@Override
	protected double fuelLeft() {
		return burner.remaining();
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
				Optional.empty(), 160);
	}

	@Override
	protected boolean knowsItem(ServerLevel server, ItemStack stack) {
		return super.knowsItem(server, stack) || cooking(server, stack) != null;
	}

	@Override
	protected void showWork(ServerLevel level) {
		super.showWork(level);

		if (burner.isBurning()) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
					worldPosition.getZ() + 0.5, 2, 0.1, 0.05, 0.1, 0.01);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		burner.save(output);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		burner.load(input);
	}
}

package dev.mechanicalrevolution.blockentity.machine;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/** Crafts a pattern again and again. Every input slot only takes the item that the pattern shows at the same place. */
public class CrafterBlockEntity extends MachineBlockEntity {
	private static final int GRID = 3;
	private static final double TICKS = 40;

	private @Nullable CraftingRecipe recipe;
	private boolean changed = true;

	public CrafterBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MECHANICAL_CRAFTER, pos, state, MachineKind.CRAFTER);
	}

	@Override
	public void setChanged() {
		super.setChanged();
		changed = true;
	}

	private ItemStack template(int cell) {
		return getItem(kind().templateSlot() + cell);
	}

	@Override
	protected boolean accepts(int slot, ItemStack stack) {
		return ItemStack.isSameItem(template(slot), stack);
	}

	/** What the pattern makes, shown in the machine. */
	@Override
	public ItemStack shownItem() {
		return items().get(kind().firstOutput());
	}

	private @Nullable CraftingRecipe findRecipe(ServerLevel level) {
		List<ItemStack> grid = new ArrayList<>();

		for (int cell = 0; cell < GRID * GRID; cell++) {
			ItemStack wanted = template(cell);
			ItemStack present = getItem(cell);

			if (!wanted.isEmpty() && !ItemStack.isSameItem(wanted, present)) {
				return null; // Something is still missing.
			}

			grid.add(wanted.isEmpty() ? ItemStack.EMPTY : present.copyWithCount(1));
		}

		CraftingInput input = CraftingInput.of(GRID, GRID, grid);
		CraftingRecipe found = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(RecipeHolder::value)
				.orElse(null);
		return found != null && fits(found.assemble(input, level.registryAccess()), kind().firstOutput(),
				kind().firstOutput() + kind().outputs()) ? found : null;
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		if (changed) {
			changed = false;
			recipe = findRecipe(level);
		}

		if (recipe == null) {
			progress = 0;
			return false;
		}

		progress += rate / TICKS;

		if (progress >= 1.0) {
			progress = 0;
			craft(level, recipe);
			changed = true;
		}

		return true;
	}

	private void craft(ServerLevel level, CraftingRecipe crafted) {
		List<ItemStack> grid = new ArrayList<>();

		for (int cell = 0; cell < GRID * GRID; cell++) {
			grid.add(template(cell).isEmpty() ? ItemStack.EMPTY : getItem(cell).split(1));
		}

		CraftingInput input = CraftingInput.of(GRID, GRID, grid);
		outputOrDrop(level, crafted.assemble(input, level.registryAccess()));

		for (ItemStack remainder : crafted.getRemainingItems(input)) {
			if (!remainder.isEmpty()) {
				outputOrDrop(level, remainder);
			}
		}

		level.playSound(null, worldPosition, ModSounds.CLUNK, SoundSource.BLOCKS, 0.4F, 1.2F);
	}
}

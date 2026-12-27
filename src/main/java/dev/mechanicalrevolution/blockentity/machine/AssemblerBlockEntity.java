package dev.mechanicalrevolution.blockentity.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.recipe.MachineRecipe;
import dev.mechanicalrevolution.recipe.ModRecipes;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/**
 * Joins two things. The upper slot takes what travels along the line, the lower one what is added to it, so that belts and
 * hoppers can never mix them up.
 */
public class AssemblerBlockEntity extends ProcessingBlockEntity {
	public AssemblerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ASSEMBLER, pos, state, MachineKind.ASSEMBLER);
	}

	@Override
	protected boolean accepts(int slot, ItemStack stack) {
		return !(level instanceof ServerLevel server) || ModRecipes.all(server, kind()).stream().anyMatch(recipe -> suits(recipe, slot, stack));
	}

	/** Whether something belongs into a slot, considering what already lies in the other one. */
	private boolean suits(MachineRecipe recipe, int slot, ItemStack stack) {
		ItemStack other = getItem(1 - slot);
		return recipe.inputs().size() == 2 && recipe.inputs().get(slot).fits(stack) && (other.isEmpty() || recipe.inputs().get(1 - slot).fits(other));
	}
}

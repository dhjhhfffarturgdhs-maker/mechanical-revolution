package dev.mechanicalrevolution.test;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.registry.DecorBlocks;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;

/** Checks that the data files of the mod are accepted by the real game. */
public class ContentGameTest {
	@GameTest
	public void everyBlockHasAnItemAndDrops(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);

		List<Block> blocks = new ArrayList<>(ModBlocks.all());
		blocks.addAll(DecorBlocks.all());

		for (Block block : blocks) {
			helper.assertTrue(block.asItem() != Items.AIR, block + " has no item");
			List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), level, helper.absolutePos(BlockPos.ZERO),
					null, null, pickaxe);
			helper.assertFalse(drops.isEmpty(), block + " drops nothing");
		}

		helper.succeed();
	}

	/** The game skips recipes it cannot read and only mentions it in the log. This makes such mistakes visible. */
	@GameTest
	public void everyRecipeFileIsAccepted(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		List<String> missing = new ArrayList<>();
		int found = 0;

		for (Identifier file : level.getServer().getResourceManager()
				.listResources("recipe", id -> id.getNamespace().equals(MechanicalRevolution.MOD_ID)).keySet()) {
			String name = file.getPath().substring("recipe/".length(), file.getPath().length() - ".json".length());
			found++;

			if (level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, MechanicalRevolution.id(name))).isEmpty()) {
				missing.add(name);
			}
		}

		helper.assertTrue(found > 50, "only " + found + " recipe files found");
		helper.assertTrue(missing.isEmpty(), "rejected recipes: " + missing);
		helper.succeed();
	}

	/** The same for the tree of achievements. */
	@GameTest
	public void everyAchievementFileIsAccepted(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<String> missing = new ArrayList<>();
		int found = 0;

		for (Identifier file : server.getResourceManager().listResources("advancement", id -> id.getNamespace().equals(MechanicalRevolution.MOD_ID)).keySet()) {
			String name = file.getPath().substring("advancement/".length(), file.getPath().length() - ".json".length());
			found++;

			if (server.getAdvancements().get(MechanicalRevolution.id(name)) == null) {
				missing.add(name);
			}
		}

		helper.assertTrue(found > 100, "only " + found + " achievement files found");
		helper.assertTrue(missing.isEmpty(), "rejected achievements: " + missing);
		helper.succeed();
	}

	@GameTest
	public void hammerForgesPlatesAndStaysInTheGrid(GameTestHelper helper) {
		ItemStack hammer = new ItemStack(ModItems.FORGE_HAMMER);
		CraftingInput grid = CraftingInput.of(2, 2, List.of(hammer, new ItemStack(Items.IRON_INGOT),
				new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_INGOT)));
		ServerLevel level = helper.getLevel();
		var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow().value();
		ItemStack plates = recipe.assemble(grid, level.registryAccess());
		helper.assertTrue(plates.is(ModItems.IRON_PLATE), "expected iron plates, got " + plates);
		helper.assertValueEqual(plates.getCount(), 2, "number of plates");

		List<ItemStack> left = recipe.getRemainingItems(grid).stream().filter(stack -> !stack.isEmpty()).toList();
		helper.assertValueEqual(left.size(), 1, "items left in the grid");
		helper.assertTrue(left.getFirst().is(ModItems.FORGE_HAMMER), "the hammer stays");
		helper.assertValueEqual(left.getFirst().getDamageValue(), 1, "wear of the hammer");
		helper.succeed();
	}

	@GameTest
	public void wornOutHammerBreaks(GameTestHelper helper) {
		ItemStack hammer = new ItemStack(ModItems.FORGE_HAMMER);
		hammer.setDamageValue(hammer.getMaxDamage() - 1);
		helper.assertTrue(hammer.getRecipeRemainder().isEmpty(), "the last strike uses up the hammer");
		helper.succeed();
	}
}

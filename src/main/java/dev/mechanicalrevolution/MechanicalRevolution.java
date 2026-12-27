package dev.mechanicalrevolution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import net.fabricmc.api.ModInitializer;

import dev.mechanicalrevolution.electric.PowerNetwork;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.item.ToolClicks;
import dev.mechanicalrevolution.kinetic.KineticWorld;
import dev.mechanicalrevolution.network.ModNetworking;
import dev.mechanicalrevolution.recipe.ModRecipes;
import dev.mechanicalrevolution.registry.DecorBlocks;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModCreativeTabs;
import dev.mechanicalrevolution.registry.ModEntities;
import dev.mechanicalrevolution.registry.ModItems;
import dev.mechanicalrevolution.registry.ModMenus;
import dev.mechanicalrevolution.registry.ModSounds;
import dev.mechanicalrevolution.worldgen.ModOreGeneration;

/** Entry point for both the client and the dedicated server. */
public final class MechanicalRevolution implements ModInitializer {
	public static final String MOD_ID = "mechanical_revolution";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Creates an identifier in the namespace of this mod. */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModSounds.initialize();
		ModComponents.initialize();
		ModBlocks.initialize();
		DecorBlocks.initialize();
		ModFluids.initialize();
		ModItems.initialize();
		ModBlockEntities.initialize();
		ModEntities.initialize();
		ModMenus.initialize();
		ModRecipes.initialize();
		ModCreativeTabs.initialize();
		ModOreGeneration.initialize();
		ModNetworking.initialize();
		KineticWorld.initialize();
		PowerNetwork.initialize();
		ToolClicks.initialize();
	}
}

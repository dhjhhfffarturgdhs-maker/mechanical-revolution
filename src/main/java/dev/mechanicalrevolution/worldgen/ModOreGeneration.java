package dev.mechanicalrevolution.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;

import dev.mechanicalrevolution.MechanicalRevolution;

/**
 * Adds our ores to the Overworld. How large and how frequent the veins are is defined in the data files below
 * {@code worldgen}, so data packs can change it.
 */
public final class ModOreGeneration {
	private ModOreGeneration() {
	}

	public static void initialize() {
		addOre("zinc_ore");
		addOre("bauxite_ore");
	}

	private static void addOre(String name) {
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES,
				ResourceKey.create(Registries.PLACED_FEATURE, MechanicalRevolution.id(name)));
	}
}

package dev.mechanicalrevolution.client.render;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;

import dev.mechanicalrevolution.registry.ModBlocks;

/** Tells the renderer which block textures have see-through pixels. */
public final class BlockLayers {
	private BlockLayers() {
	}

	public static void initialize() {
		// Ores draw their minerals over the vanilla stone texture, so they match every resource pack.
		BlockRenderLayerMap.putBlocks(ChunkSectionLayer.CUTOUT, ModBlocks.ZINC_ORE, ModBlocks.DEEPSLATE_ZINC_ORE,
				ModBlocks.BAUXITE_ORE, ModBlocks.FLUID_TANK);
	}
}

package dev.mechanicalrevolution.client.render;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;

import dev.mechanicalrevolution.fluid.IndustrialFluid;
import dev.mechanicalrevolution.fluid.ModFluids;

/** Gives the liquids of the mod their colour. They use the moving picture of water, so they match every resource pack. */
public final class FluidRendering {
	private FluidRendering() {
	}

	public static void initialize() {
		register(ModFluids.BIOFUEL, 0x7FB53A);
		register(ModFluids.LUBRICANT, 0xE3B23C);
	}

	private static void register(IndustrialFluid.Family fluid, int color) {
		FluidRenderHandlerRegistry.INSTANCE.register(fluid.source(), fluid.flowing(), SimpleFluidRenderHandler.coloredWater(color));
		BlockRenderLayerMap.putFluids(ChunkSectionLayer.TRANSLUCENT, fluid.source(), fluid.flowing());
	}
}

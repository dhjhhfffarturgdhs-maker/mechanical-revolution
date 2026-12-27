package dev.mechanicalrevolution.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;

import dev.mechanicalrevolution.MechanicalRevolution;

/** The mod's own page in the creative inventory. */
public final class ModCreativeTabs {
	public static final ResourceKey<CreativeModeTab> MAIN = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
			MechanicalRevolution.id("main"));

	private ModCreativeTabs() {
	}

	public static void initialize() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MAIN, FabricItemGroup.builder()
				.title(Component.translatable("itemGroup." + MechanicalRevolution.MOD_ID + ".main"))
				.icon(() -> new ItemStack(ModItems.BRASS_GEAR))
				.displayItems((parameters, output) -> {
					ModItems.all().forEach(output::accept);
					ModBlocks.all().forEach(output::accept);
				})
				.build());
	}
}

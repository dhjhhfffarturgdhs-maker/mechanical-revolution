package dev.mechanicalrevolution.fluid;

import java.util.List;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

import dev.mechanicalrevolution.MechanicalRevolution;

/** Liquids of the mod with their blocks and buckets. */
public final class ModFluids {
	/** Fuel for combustion engines, brewed from plants. */
	public static final IndustrialFluid.Family BIOFUEL = register("biofuel");
	/** Oil for precision parts. */
	public static final IndustrialFluid.Family LUBRICANT = register("lubricant");

	private ModFluids() {
	}

	private static IndustrialFluid.Family register(String name) {
		IndustrialFluid.Family family = new IndustrialFluid.Family();
		family.source = Registry.register(BuiltInRegistries.FLUID, MechanicalRevolution.id(name), new IndustrialFluid.Source(family));
		family.flowing = Registry.register(BuiltInRegistries.FLUID, MechanicalRevolution.id("flowing_" + name),
				new IndustrialFluid.Flowing(family));

		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, MechanicalRevolution.id(name));
		family.block = Registry.register(BuiltInRegistries.BLOCK, blockKey,
				new LiquidBlock(family.source, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).setId(blockKey)));

		ResourceKey<Item> bucketKey = ResourceKey.create(Registries.ITEM, MechanicalRevolution.id(name + "_bucket"));
		family.bucket = Registry.register(BuiltInRegistries.ITEM, bucketKey, new BucketItem(family.source,
				new Item.Properties().setId(bucketKey).craftRemainder(Items.BUCKET).stacksTo(1)));
		return family;
	}

	public static List<IndustrialFluid.Family> all() {
		return List.of(BIOFUEL, LUBRICANT);
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}

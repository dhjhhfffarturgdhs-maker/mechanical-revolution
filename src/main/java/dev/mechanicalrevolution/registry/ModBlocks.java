package dev.mechanicalrevolution.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.IndustrialLampBlock;
import dev.mechanicalrevolution.block.SteelGrateBlock;
import dev.mechanicalrevolution.block.SteelTrussBlock;

/** All blocks together with their items. The order below is the order in the creative inventory. */
public final class ModBlocks {
	private static final List<Block> ALL = new ArrayList<>();

	public static final Block ZINC_ORE = register("zinc_ore", ore(MapColor.STONE, SoundType.STONE, 3.0F));
	public static final Block DEEPSLATE_ZINC_ORE = register("deepslate_zinc_ore",
			ore(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 4.5F));
	public static final Block BAUXITE_ORE = register("bauxite_ore", ore(MapColor.STONE, SoundType.STONE, 3.0F));
	public static final Block RAW_ZINC_BLOCK = register("raw_zinc_block", ore(MapColor.CLAY, SoundType.STONE, 5.0F));
	public static final Block RAW_BAUXITE_BLOCK = register("raw_bauxite_block",
			ore(MapColor.TERRACOTTA_ORANGE, SoundType.STONE, 5.0F));

	public static final Block ZINC_BLOCK = register("zinc_block", metal(MapColor.CLAY));
	public static final Block BRASS_BLOCK = register("brass_block", metal(MapColor.GOLD));
	public static final Block STEEL_BLOCK = register("steel_block", metal(MapColor.COLOR_GRAY));
	public static final Block DURALUMIN_BLOCK = register("duralumin_block", metal(MapColor.COLOR_LIGHT_BLUE));

	public static final Block TIMBER_CASING = register("timber_casing", BlockBehaviour.Properties.of()
			.mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD));
	public static final Block COPPER_CASING = register("copper_casing", casing(MapColor.COLOR_ORANGE));
	public static final Block STEEL_CASING = register("steel_casing", casing(MapColor.COLOR_GRAY));
	public static final Block BRASS_CASING = register("brass_casing", casing(MapColor.GOLD));

	public static final Block RIVETED_STEEL = register("riveted_steel", BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_GRAY).strength(4.0F, 14.0F).sound(SoundType.METAL));
	public static final Block CORRUGATED_STEEL = register("corrugated_steel", RotatedPillarBlock::new,
			sheet(MapColor.METAL));
	public static final Block HAZARD_BLOCK = register("hazard_block", sheet(MapColor.COLOR_YELLOW));
	public static final Block DURALUMIN_PANEL = register("duralumin_panel", sheet(MapColor.COLOR_LIGHT_BLUE));
	public static final Block STEEL_GRATE = register("steel_grate", SteelGrateBlock::new,
			sheet(MapColor.METAL).noOcclusion());
	public static final Block STEEL_TRUSS = register("steel_truss", SteelTrussBlock::new,
			sheet(MapColor.METAL).noOcclusion());
	public static final Block INDUSTRIAL_LAMP = register("industrial_lamp", IndustrialLampBlock::new,
			sheet(MapColor.METAL).strength(1.0F, 3.0F).noOcclusion().lightLevel(IndustrialLampBlock::lightLevel));

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties ore(MapColor colour, SoundType sound, float hardness) {
		return BlockBehaviour.Properties.of().mapColor(colour).requiresCorrectToolForDrops().strength(hardness, 3.0F)
				.sound(sound);
	}

	private static BlockBehaviour.Properties metal(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).requiresCorrectToolForDrops().strength(5.0F, 6.0F)
				.sound(SoundType.METAL);
	}

	private static BlockBehaviour.Properties casing(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(3.0F, 6.0F).sound(SoundType.METAL);
	}

	private static BlockBehaviour.Properties sheet(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(2.0F, 6.0F).sound(SoundType.METAL);
	}

	private static Block register(String name, BlockBehaviour.Properties properties) {
		return register(name, Block::new, properties);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		Identifier id = MechanicalRevolution.id(name);
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
		Block block = Registry.register(BuiltInRegistries.BLOCK, blockKey, factory.apply(properties.setId(blockKey)));

		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Item.Properties itemProperties = new Item.Properties().setId(itemKey).useBlockDescriptionPrefix();
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, itemProperties));

		ALL.add(block);
		return block;
	}

	/** All blocks of the mod. */
	public static List<Block> all() {
		return Collections.unmodifiableList(ALL);
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}

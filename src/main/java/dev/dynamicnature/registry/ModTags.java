package dev.dynamicnature.registry;

import dev.dynamicnature.DynamicNature;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Names of lists ("tags") that data packs can extend. The lists are files in {@code data/dynamicnature/tags}. This is
 * how clothing from another mod can protect against the cold without changing any code.
 */
public final class ModTags {
    /** Thick winter clothes: very good against cold, bad in summer. */
    public static final TagKey<Item> WARM_CLOTHING = item("warm_clothing");
    /** Clothes that help a little against cold, such as leather. */
    public static final TagKey<Item> LIGHT_WARM_CLOTHING = item("light_warm_clothing");
    /** Clothes that help against heat. */
    public static final TagKey<Item> COOL_CLOTHING = item("cool_clothing");
    /** Drinks and fruits that cool the body. */
    public static final TagKey<Item> REFRESHING = item("refreshing");
    /** Soups and stews that warm the body. */
    public static final TagKey<Item> WARMING = item("warming");

    /** Blocks that warm the air around them. */
    public static final TagKey<Block> HEAT_SOURCES = block("heat_sources");
    /** Blocks that cool the air around them. */
    public static final TagKey<Block> COLD_SOURCES = block("cold_sources");
    /** Blocks that no tornado can break, whatever the settings say. */
    public static final TagKey<Block> TORNADO_PROOF = block("tornado_proof");
    /** Plants and loose things that tornadoes and storms tear away first. */
    public static final TagKey<Block> TORN_BY_WIND = block("torn_by_wind");

    /** Plants that wait for better weather before they grow. */
    public static final TagKey<Block> SEASONAL_GROWTH = block("seasonal_growth");

    public static final ResourceKey<DamageType> HEAT_STROKE =
            ResourceKey.create(Registries.DAMAGE_TYPE, DynamicNature.id("heat_stroke"));
    public static final ResourceKey<DamageType> TORNADO_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, DynamicNature.id("tornado"));

    private ModTags() {}

    private static TagKey<Item> item(String name) {
        return TagKey.create(Registries.ITEM, DynamicNature.id(name));
    }

    private static TagKey<Block> block(String name) {
        return TagKey.create(Registries.BLOCK, DynamicNature.id(name));
    }
}

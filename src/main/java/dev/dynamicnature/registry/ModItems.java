package dev.dynamicnature.registry;

import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.temperature.WeatherStationItem;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/** Winter clothes, a sun hat and a pocket weather station, together with their tab in the creative menu. */
public final class ModItems {
    private static final ArmorMaterial FUR = new ArmorMaterial(9,
            Map.of(ArmorType.HELMET, 1, ArmorType.CHESTPLATE, 3, ArmorType.LEGGINGS, 2, ArmorType.BOOTS, 1, ArmorType.BODY, 3),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, ItemTags.WOOL, look("fur"));
    private static final ArmorMaterial STRAW = new ArmorMaterial(4,
            Map.of(ArmorType.HELMET, 1, ArmorType.CHESTPLATE, 1, ArmorType.LEGGINGS, 1, ArmorType.BOOTS, 1, ArmorType.BODY, 1),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, ItemTags.WOOL_CARPETS, look("straw"));

    public static final Item FUR_HAT = armor("fur_hat", FUR, ArmorType.HELMET);
    public static final Item FUR_COAT = armor("fur_coat", FUR, ArmorType.CHESTPLATE);
    public static final Item FUR_TROUSERS = armor("fur_trousers", FUR, ArmorType.LEGGINGS);
    public static final Item FUR_BOOTS = armor("fur_boots", FUR, ArmorType.BOOTS);
    public static final Item STRAW_HAT = armor("straw_hat", STRAW, ArmorType.HELMET);
    public static final Item WEATHER_STATION = register("weather_station", WeatherStationItem::new, new Item.Properties().stacksTo(1));

    public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, DynamicNature.id("main"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.dynamicnature"))
                    .icon(WEATHER_STATION::getDefaultInstance)
                    .displayItems((parameters, output) -> {
                        output.accept(WEATHER_STATION);
                        output.accept(FUR_HAT);
                        output.accept(FUR_COAT);
                        output.accept(FUR_TROUSERS);
                        output.accept(FUR_BOOTS);
                        output.accept(STRAW_HAT);
                    })
                    .build());

    private ModItems() {}

    /** Loads this class, see {@link ModSounds#register()}. */
    public static void register() {}

    private static Item armor(String name, ArmorMaterial material, ArmorType type) {
        return register(name, Item::new, new Item.Properties().humanoidArmor(material, type));
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, DynamicNature.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    /** Points to {@code assets/dynamicnature/equipment/<name>.json}, which names the picture worn on the body. */
    private static ResourceKey<EquipmentAsset> look(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, DynamicNature.id(name));
    }
}

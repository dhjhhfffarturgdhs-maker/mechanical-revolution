package dev.mechanicalrevolution.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.item.BlueprintItem;
import dev.mechanicalrevolution.item.CopperWireItem;
import dev.mechanicalrevolution.item.ForgeHammerItem;
import dev.mechanicalrevolution.item.ForgedItem;
import dev.mechanicalrevolution.item.GuideBookItem;
import dev.mechanicalrevolution.item.ParcelItem;
import dev.mechanicalrevolution.item.RadioRemoteItem;
import dev.mechanicalrevolution.item.TimetableItem;
import dev.mechanicalrevolution.item.UnfinishedItem;
import dev.mechanicalrevolution.item.WelderItem;
import dev.mechanicalrevolution.item.WrenchItem;

/** All items that are not blocks. The order below is the order in the creative inventory. */
public final class ModItems {
	private static final List<Item> ALL = new ArrayList<>();

	public static final Item FORGE_HAMMER = register("forge_hammer", ForgeHammerItem::new,
			new Item.Properties().durability(250));
	public static final Item WRENCH = register("wrench", WrenchItem::new, new Item.Properties().stacksTo(1));

	public static final Item RAW_ZINC = register("raw_zinc");
	public static final Item RAW_BAUXITE = register("raw_bauxite");
	public static final Item BRASS_BLEND = register("brass_blend");
	public static final Item STEEL_BLEND = register("steel_blend");
	public static final Item DURALUMIN_BLEND = register("duralumin_blend");

	public static final Item ZINC_INGOT = register("zinc_ingot");
	public static final Item ALUMINIUM_INGOT = register("aluminium_ingot");
	public static final Item BRASS_INGOT = register("brass_ingot");
	public static final Item STEEL_INGOT = register("steel_ingot");
	public static final Item DURALUMIN_INGOT = register("duralumin_ingot");
	public static final Item ZINC_NUGGET = register("zinc_nugget");
	public static final Item BRASS_NUGGET = register("brass_nugget");
	public static final Item STEEL_NUGGET = register("steel_nugget");

	public static final Item IRON_PLATE = registerForged("iron_plate");
	public static final Item COPPER_PLATE = registerForged("copper_plate");
	public static final Item BRASS_PLATE = registerForged("brass_plate");
	public static final Item STEEL_PLATE = registerForged("steel_plate");
	public static final Item DURALUMIN_PLATE = registerForged("duralumin_plate");
	public static final Item RIVETS = registerForged("rivets");
	public static final Item STEEL_ROD = register("steel_rod");
	public static final Item WOODEN_GEAR = register("wooden_gear");
	public static final Item BRASS_GEAR = register("brass_gear");
	public static final Item STEEL_GEAR = register("steel_gear");
	public static final Item COPPER_COIL = register("copper_coil");

	public static final Item CRUSHED_IRON = register("crushed_iron");
	public static final Item CRUSHED_COPPER = register("crushed_copper");
	public static final Item CRUSHED_GOLD = register("crushed_gold");
	public static final Item CRUSHED_ZINC = register("crushed_zinc");
	public static final Item CRUSHED_BAUXITE = register("crushed_bauxite");
	public static final Item ALUMINA = register("alumina");
	public static final Item COPPER_WIRE = register("copper_wire", CopperWireItem::new, new Item.Properties());
	public static final Item SOLAR_CELL = register("solar_cell");
	public static final Item STEEL_PIPE = register("steel_pipe");
	public static final Item RUBBER = register("rubber");
	public static final Item PULP = register("pulp");
	public static final Item SAW_BLADE = register("saw_blade");
	public static final Item DRILL_BIT = register("drill_bit");
	public static final Item CONTROL_UNIT = register("control_unit");
	public static final Item PRECISION_MECHANISM = register("precision_mechanism");
	public static final Item UNFINISHED_CONTROL_UNIT = unfinished("unfinished_control_unit", 5);
	public static final Item UNFINISHED_MECHANISM = unfinished("unfinished_mechanism", 5);
	public static final Item UNFINISHED_ENGINE = unfinished("unfinished_engine", 6);

	public static final Item SAIL = register("sail");
	public static final Item TACHOMETER = register("tachometer", Item::new, new Item.Properties().stacksTo(1));

	/** Worn on the head it does the same as a tachometer in the hand. */
	public static final Item GOGGLES = register("goggles", Item::new, new Item.Properties().stacksTo(1).component(DataComponents.EQUIPPABLE,
			Equippable.builder(EquipmentSlot.HEAD).setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, MechanicalRevolution.id("goggles"))).build()));
	/** Held in the second hand it lets players reach further. */
	public static final Item REACH_EXTENDER = register("reach_extender", Item::new, new Item.Properties().stacksTo(1).component(
			DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
					.add(Attributes.BLOCK_INTERACTION_RANGE, reach("block_reach"), EquipmentSlotGroup.OFFHAND)
					.add(Attributes.ENTITY_INTERACTION_RANGE, reach("entity_reach"), EquipmentSlotGroup.OFFHAND).build()));

	public static final Item RADIO_REMOTE = register("radio_remote", RadioRemoteItem::new, new Item.Properties().stacksTo(1));

	public static final Item GUIDE_BOOK = register("guide_book", GuideBookItem::new, new Item.Properties().stacksTo(1));
	public static final Item WELDER = register("welder", WelderItem::new, new Item.Properties().stacksTo(1));
	public static final Item TIMETABLE = register("timetable", TimetableItem::new, new Item.Properties().stacksTo(1));
	public static final Item BLUEPRINT = register("blueprint", BlueprintItem::new, new Item.Properties().stacksTo(1));
	public static final Item PARCEL = register("parcel", ParcelItem::new, new Item.Properties().stacksTo(1));

	private ModItems() {
	}

	private static AttributeModifier reach(String name) {
		return new AttributeModifier(MechanicalRevolution.id(name), 3, AttributeModifier.Operation.ADD_VALUE);
	}

	private static Item register(String name) {
		return register(name, Item::new, new Item.Properties());
	}

	private static Item registerForged(String name) {
		return register(name, ForgedItem::new, new Item.Properties());
	}

	/**
	 * @param steps length of the assembly line on which it is finished
	 */
	private static Item unfinished(String name, int steps) {
		return register(name, properties -> new UnfinishedItem(properties, steps), new Item.Properties());
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MechanicalRevolution.id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
		ALL.add(item);
		return item;
	}

	/** All items of the mod except block items. */
	public static List<Item> all() {
		return Collections.unmodifiableList(ALL);
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}

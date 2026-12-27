"""Writes all textures, models, translations and data files of the mod.

Usage: python3 tools/generate_assets.py

The output below src/main/resources is committed, so the mod builds without Python. Run this only after changing
content.py, pixelart.py or models.py.
"""
import json
import pathlib
import shutil
import sys

from PIL import Image

import aviation_art
import aviation_models
import content_aviation
import content_decor
import content_electric
import content_goals
import content_guide
import decor_art
import decor_models
import electric_art
import electric_models
import extras_art
import extras_models
import factory_art
import factory_models
import gui_art
import item_art
import kinetic_models
import logistics_models
import machine_art
import machine_models
import models
import motion_models
import pixelart
import recipes
import works_art
import works_models
from content import BLOCKS, FLUIDS, ITEMS, NAMESPACE, translations
from content import PARTS as CONTENT_PARTS

PARTS = (kinetic_models, machine_models, logistics_models, motion_models, aviation_models, extras_models, works_models, factory_models, electric_models, decor_models)
RESOURCES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = RESOURCES / "assets" / NAMESPACE
DATA = RESOURCES / "data"

ORES = {"zinc_ore": ("stone", "zinc_ore", "raw_zinc"), "deepslate_zinc_ore": ("deepslate", "zinc_ore", "raw_zinc"),
        "bauxite_ore": ("stone", "bauxite_ore", "raw_bauxite")}
CASINGS = ("timber", "copper", "steel", "brass")
HANDHELD = ("forge_hammer", "wrench", "steel_rod", "tachometer", "welder", "reach_extender")
WOODEN = ("timber_casing", "wooden_shaft", "wooden_small_cogwheel", "wooden_cogwheel", "wooden_large_cogwheel", "hand_crank",
          "water_wheel", "windmill", "crate")
# metal name used by common tags -> our name
METALS = {"zinc": "zinc", "brass": "brass", "steel": "steel", "duralumin": "duralumin", "aluminum": "aluminium"}


def own(name):
    return name if ":" in name else f"{NAMESPACE}:{name}"


def write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# -------------------------------------------------------------------------------------------------- textures

def write_textures():
    for folder, sprites in (("block", pixelart.BLOCKS | machine_art.BLOCKS | aviation_art.BLOCKS | extras_art.BLOCKS | works_art.BLOCKS | factory_art.BLOCKS | electric_art.BLOCKS
                             | decor_art.TEXTURES),
                            ("item", pixelart.ITEMS | item_art.ITEMS | extras_art.ITEMS | works_art.ITEMS | factory_art.ITEMS | electric_art.ITEMS), ("entity/equipment/humanoid", extras_art.EQUIPMENT)):
        target = ASSETS / "textures" / folder
        target.mkdir(parents=True, exist_ok=True)
        for name, painter in sprites.items():
            painter().save(target / f"{name}.png")
    gui = ASSETS / "textures/gui"
    gui.mkdir(parents=True, exist_ok=True)
    gui_art.machine_window().save(gui / "machine.png")
    icon = Image.new("RGBA", (16, 16), pixelart.rgb("#2a3038"))
    icon.alpha_composite(pixelart.metal_gear("brass", "steel"))
    icon.resize((128, 128), Image.NEAREST).save(ASSETS / "icon.png")


# ---------------------------------------------------------------------------------------------------- models

def cube(texture):
    return {"parent": "minecraft:block/cube_all", "textures": {"all": own(f"block/{texture}")}}


def block_models():
    result = {name: models.ore(NAMESPACE, stone, overlay) for name, (stone, overlay, _) in ORES.items()}
    result |= {f"{tier}_casing": models.casing(NAMESPACE, tier) for tier in CASINGS}
    result |= {name: cube(name) for name in ("raw_zinc_block", "raw_bauxite_block", "zinc_block", "brass_block", "steel_block",
                                             "duralumin_block", "riveted_steel", "hazard_block", "duralumin_panel")}
    result["corrugated_steel"] = {"parent": "minecraft:block/cube_column", "textures": {
        "side": own("block/corrugated_steel"), "end": own("block/corrugated_steel_end")}}
    result["steel_grate_bottom"] = models.grate(NAMESPACE, False)
    result["steel_grate_top"] = models.grate(NAMESPACE, True)
    result["steel_truss"] = models.truss(NAMESPACE)
    result["industrial_lamp_off"] = models.lamp(NAMESPACE, False)
    result["industrial_lamp_on"] = models.lamp(NAMESPACE, True)
    for part in PARTS:
        result |= part.block_models()
    return result


FACINGS = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180}, "west": {"x": 90, "y": 270},
           "east": {"x": 90, "y": 90}}


# Models that look north, turned to every side.
FRONTS = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
AXES = {"x": {"x": 90, "y": 90}, "y": {}, "z": {"x": 90}}


def facing_state(models_by_property, fronts=tuple(FRONTS)):
    """Block state for a front in six directions. Keys are other properties such as ``powered=true``."""
    variants = {}
    for properties, name in models_by_property.items():
        for front in fronts:
            key = ",".join(sorted(filter(None, (f"facing={front}", *properties.split(",")))))
            variants[key] = {"model": own(f"block/{name}"), **FRONTS[front]}
    return {"variants": variants}


def upright_state(models_by_property):
    """Block state for models that point up and can be fixed to any surface."""
    return {"variants": {",".join(sorted(filter(None, (f"facing={facing}", *properties.split(","))))): {"model": own(f"block/{name}"), **turn}
                         for properties, name in models_by_property.items() for facing, turn in FACINGS.items()}}


def horizontal_state(models_by_property):
    """The same for blocks that only look north, east, south or west."""
    return facing_state(models_by_property, ("north", "east", "south", "west"))


def cable_state(arm, cores):
    """A core with an arm towards every connected side. ``cores`` maps a condition such as ``open=true`` to a model."""
    parts = [{"apply": {"model": own(f"block/{core}")}} | ({"when": dict([condition.split("=")])} if condition else {})
             for condition, core in cores.items()]
    return {"multipart": parts + [{"when": {side: "true"}, "apply": {"model": own(f"block/{arm}"), **turn}} for side, turn in FRONTS.items()]}


def block_state(name):
    reference = own(f"block/{name}")
    for part in PARTS:
        state = part.block_state(name, sys.modules[__name__])
        if state:
            return state
    if name in ("steel_truss", "corrugated_steel"):
        return {"variants": {"axis=x": {"model": reference, "x": 90, "y": 90}, "axis=y": {"model": reference},
                             "axis=z": {"model": reference, "x": 90}}}
    if name == "steel_grate":
        return {"variants": {f"half={half}": {"model": f"{reference}_{half}"} for half in ("bottom", "top")}}
    if name == "industrial_lamp":
        return {"variants": {f"facing={facing},lit={'true' if lit == 'on' else 'false'}": {"model": f"{reference}_{lit}", **turn}
                             for facing, turn in FACINGS.items() for lit in ("off", "on")}}
    return {"variants": {"": {"model": reference}}}


def write_models():
    for name in extras_art.EQUIPMENT:
        write(ASSETS / "equipment" / f"{name}.json", {"layers": {"humanoid": [{"texture": own(name)}]}})
    for name, content in block_models().items():
        write(ASSETS / "models/block" / f"{name}.json", content)
    shown = {"steel_grate": "steel_grate_bottom", "industrial_lamp": "industrial_lamp_off"}
    for part in PARTS:
        shown |= part.ITEM_MODELS
    write(ASSETS / "blockstates/moving_part.json", {"variants": {
        f"part={name}": {"model": own(f"block/moving/{name}")} for part in PARTS for name in part.moving_parts()}})
    for name in BLOCKS:
        write(ASSETS / "blockstates" / f"{name}.json", block_state(name))
        write(ASSETS / "items" / f"{name}.json",
              {"model": {"type": "minecraft:model", "model": own(f"block/{shown.get(name, name)}")}})
    for name in FLUIDS:
        write(ASSETS / "models/block" / f"{name}.json", {"textures": {"particle": "minecraft:block/water_still"}})
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": own(f"block/{name}")}}})
    for name in ITEMS:
        if name in factory_art.UNFINISHED:
            write_unfinished(name, factory_art.UNFINISHED[name][1])
            continue
        if name in factory_models.SOLID_ITEMS:
            shape, places = factory_models.SOLID_ITEMS[name]
            content = {"parent": own(f"block/{shape}"), "display": places}
        else:
            content = {"parent": f"minecraft:item/{'handheld' if name in HANDHELD else 'generated'}", "textures": {"layer0": own(f"item/{name}")}}
        write(ASSETS / "models/item" / f"{name}.json", content)
        write(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": own(f"item/{name}")}})


def write_unfinished(name, looks):
    """Something on an assembly line shows how far it has come."""
    shown = [{"type": "minecraft:model", "model": own(f"item/{name}_{step}")} for step in range(1, looks + 1)]
    for step in range(1, looks + 1):
        write(ASSETS / "models/item" / f"{name}_{step}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": own(f"item/{name}_{step}")}})
    write(ASSETS / "items" / f"{name}.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:component", "component": own("assembly_step"),
        "cases": [{"when": step, "model": look} for step, look in enumerate(shown, 1)], "fallback": shown[0]}})


# ----------------------------------------------------------------------------------------------- loot tables

def loot_table(name):
    if name == "drum":
        keep = {"function": "minecraft:copy_components", "include": [own("stored_fluid")], "source": "block_entity"}
        return {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "rolls": 1.0, "entries": [
            {"type": "minecraft:item", "name": own(name), "functions": [keep]}]}], "random_sequence": own(f"blocks/{name}")}
    if name in ORES:
        silk_touch = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
            {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
        entry = {"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "conditions": [silk_touch], "name": own(name)},
            {"type": "minecraft:item", "functions": [
                {"enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops", "function": "minecraft:apply_bonus"},
                {"function": "minecraft:explosion_decay"}], "name": own(ORES[name][2])}]}
        pool = {"bonus_rolls": 0.0, "entries": [entry], "rolls": 1.0}
    elif name.endswith("_door"):
        # Both halves break together, only the lower one drops something.
        lower = {"condition": "minecraft:block_state_property", "block": own(name), "properties": {"half": "lower"}}
        pool = {"bonus_rolls": 0.0, "rolls": 1.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [
            {"type": "minecraft:item", "name": own(name), "conditions": [lower]}]}
    elif name.endswith("_slab"):
        double = {"condition": "minecraft:block_state_property", "block": own(name), "properties": {"type": "double"}}
        pool = {"bonus_rolls": 0.0, "rolls": 1.0, "entries": [{"type": "minecraft:item", "name": own(name), "functions": [
            {"function": "minecraft:set_count", "add": False, "count": 2.0, "conditions": [double]},
            {"function": "minecraft:explosion_decay"}]}]}
    else:
        pool = {"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": own(name)}], "rolls": 1.0}
    return {"type": "minecraft:block", "pools": [pool], "random_sequence": own(f"blocks/{name}")}


# --------------------------------------------------------------------------------------------------- recipes

RECIPES = {}


def add(name, recipe, unlocked_by):
    assert name not in RECIPES, name
    RECIPES[name] = (recipe, unlocked_by)


def shaped(result, count, pattern, key, category="misc", unlocked_by=None, name=None):
    used = {char for row in pattern for char in row if char != " "}
    assert used == set(key), (result, used, set(key))
    add(name or result, {"type": "minecraft:crafting_shaped", "category": category, "key": key, "pattern": pattern,
                         "result": {"count": count, "id": own(result)}}, unlocked_by or next(iter(key.values())))


def shapeless(result, count, ingredients, category="misc", unlocked_by=None, name=None):
    assert 1 <= len(ingredients) <= 9
    add(name or result, {"type": "minecraft:crafting_shapeless", "category": category, "ingredients": ingredients,
                         "result": {"count": count, "id": own(result)}}, unlocked_by or ingredients[0])


def stonecut(result, count, ingredient):
    add(f"{result}_from_stonecutting", {"type": "minecraft:stonecutting", "ingredient": ingredient, "result": {"count": count, "id": own(result)}}, ingredient)


def portion(value):
    fluid, millibuckets = value
    return {"id": fluid, "millibuckets": millibuckets}


def machine(kind, name, ingredients, results, ticks, fluid=None, fluid_result=None):
    """A machine recipe. Ingredients are names or (name, count), results names, (name, count) or (name, count, chance).

    Dictionaries go into the file as they are.
    """
    recipe = {"type": own(kind), "ticks": ticks}
    if ingredients:
        recipe["ingredients"] = []
        for entry in ingredients:
            item, count = (entry, 1) if isinstance(entry, (str, dict)) else entry
            recipe["ingredients"].append(item if isinstance(item, dict) else {"item": item} | ({"count": count} if count > 1 else {}))
    if fluid:
        recipe["fluid"] = portion(fluid)
    if results:
        recipe["results"] = []
        for entry in results:
            if isinstance(entry, dict):
                recipe["results"].append(entry)
                continue
            item, count, chance = ((entry,) if isinstance(entry, str) else entry) + ((1, 1.0) if isinstance(entry, str) else (1.0,) * (3 - len(entry)))
            recipe["results"].append({"item": {"id": item, "count": count}} | ({"chance": chance} if chance < 1 else {}))
    if fluid_result:
        recipe["fluid_result"] = portion(fluid_result)
    assert f"{kind}/{name}" not in RECIPES, name
    RECIPES[f"{kind}/{name}"] = (recipe, None)


def heated(result, ingredient, experience, blast_only=False, time=200):
    label = ingredient.split("/")[-1] if "/" in ingredient else ingredient.split(":")[-1]
    if ingredient.startswith("#c:ores/"):
        label += "_ore"
    kinds = {"blasting": time // 2} if blast_only else {"smelting": time, "blasting": time // 2}
    for kind, duration in kinds.items():
        add(f"{result.split(':')[-1]}_from_{kind}_{label}",
            {"type": f"minecraft:{kind}", "category": "misc", "cookingtime": duration, "experience": experience,
             "group": result.split(":")[-1], "ingredient": ingredient, "result": {"id": own(result)}}, ingredient)


def define_recipes():
    hammer = own("forge_hammer")
    planks, stick = "#minecraft:planks", "#c:rods/wooden"
    ingot = {metal: f"#c:ingots/{metal}" for metal in ("iron", "copper", "zinc", "brass", "steel", "duralumin", "aluminum")}

    # Tools
    shaped("forge_hammer", 1, ["III", "ISI", " S "], {"I": ingot["iron"], "S": stick}, "equipment")
    shaped("wrench", 1, ["P P", " P ", " S "], {"P": "#c:plates/iron", "S": stick}, "equipment")

    # From ore to alloy
    heated("zinc_ingot", "#c:raw_materials/zinc", 0.7)
    heated("zinc_ingot", "#c:ores/zinc", 0.7)
    heated("aluminium_ingot", "#c:raw_materials/bauxite", 0.8, blast_only=True, time=400)
    heated("aluminium_ingot", "#c:ores/bauxite", 0.8, blast_only=True, time=400)
    shapeless("brass_blend", 4, [ingot["copper"]] * 3 + [ingot["zinc"]], unlocked_by=ingot["zinc"])
    heated("brass_ingot", own("brass_blend"), 0.7)
    shapeless("steel_blend", 1, [ingot["iron"], "#minecraft:coals", "#minecraft:coals"])
    heated("steel_ingot", own("steel_blend"), 0.8, blast_only=True, time=400)
    shapeless("duralumin_blend", 4, [ingot["aluminum"]] * 3 + [ingot["copper"]])
    heated("duralumin_ingot", own("duralumin_blend"), 0.8, blast_only=True, time=400)

    # Storage
    for metal, name in (("zinc", "zinc"), ("brass", "brass"), ("steel", "steel"), ("duralumin", "duralumin")):
        shaped(f"{name}_block", 1, ["###"] * 3, {"#": ingot[metal]}, "building")
        shapeless(f"{name}_ingot", 9, [own(f"{name}_block")], name=f"{name}_ingot_from_block")
    for raw in ("zinc", "bauxite"):
        shaped(f"raw_{raw}_block", 1, ["###"] * 3, {"#": f"#c:raw_materials/{raw}"}, "building")
        shapeless(f"raw_{raw}", 9, [own(f"raw_{raw}_block")])
    for metal in ("zinc", "brass", "steel"):
        shapeless(f"{metal}_nugget", 9, [ingot[metal]])
        shaped(f"{metal}_ingot", 1, ["###"] * 3, {"#": f"#c:nuggets/{metal}"}, name=f"{metal}_ingot_from_nuggets")

    # Parts
    for metal in ("iron", "copper", "brass", "steel", "duralumin"):
        shapeless(f"{metal}_plate", 2, [hammer] + [ingot[metal]] * 3, unlocked_by=hammer)
    shaped("steel_rod", 4, ["#", "#"], {"#": ingot["steel"]})
    shapeless("rivets", 8, [hammer, own("steel_rod")], unlocked_by=own("steel_rod"))
    shaped("wooden_gear", 2, [" S ", "SPS", " S "], {"S": stick, "P": planks}, unlocked_by=planks)
    shaped("brass_gear", 2, [" B ", "BNB", " B "], {"B": ingot["brass"], "N": "#c:nuggets/steel"})
    shaped("steel_gear", 2, [" S ", "SNS", " S "], {"S": ingot["steel"], "N": "#c:nuggets/brass"})
    shaped("copper_coil", 2, [" C ", "CRC", " C "], {"C": ingot["copper"], "R": own("steel_rod")}, unlocked_by=own("steel_rod"))

    # Casings: every tier is built around the previous one
    shaped("timber_casing", 4, ["LPL", "PGP", "LPL"], {"L": "#minecraft:logs", "P": planks, "G": own("wooden_gear")},
           "building", unlocked_by=own("wooden_gear"))
    shaped("copper_casing", 1, [" P ", "PCP", " P "], {"P": "#c:plates/copper", "C": own("timber_casing")}, "building")
    shaped("steel_casing", 1, ["GPR", "PCP", "RPG"], {"P": "#c:plates/steel", "G": own("steel_gear"), "R": own("rivets"),
                                                      "C": own("copper_casing")}, "building")
    shaped("brass_casing", 1, ["GPR", "PCP", "RPG"], {"P": "#c:plates/brass", "G": own("brass_gear"), "R": own("rivets"),
                                                      "C": own("steel_casing")}, "building")

    # Construction
    shaped("riveted_steel", 8, ["PRP", "R R", "PRP"], {"P": "#c:plates/steel", "R": own("rivets")}, "building")
    shaped("corrugated_steel", 6, ["NNN", "PPP"], {"P": "#c:plates/steel", "N": "#c:nuggets/zinc"}, "building")
    shapeless("hazard_block", 4, [own("riveted_steel")] * 4 + ["#c:dyes/yellow", "#c:dyes/black"], "building")
    shaped("steel_grate", 6, ["RRR", "RRR"], {"R": own("steel_rod")}, "building")
    shaped("steel_truss", 4, ["R R", " R ", "R R"], {"R": own("steel_rod")}, "building")
    shaped("industrial_lamp", 2, [" G ", "GCG", "PDP"], {"G": "#c:glass_panes", "C": own("copper_coil"),
                                                         "P": "#c:plates/steel", "D": "#c:dusts/redstone"}, "redstone",
           unlocked_by=own("copper_coil"))
    shaped("duralumin_panel", 8, ["PRP", "R R", "PRP"], {"P": "#c:plates/duralumin", "R": own("rivets")}, "building")


def write_recipes():
    define_recipes()
    for chapter in (recipes.power, recipes.machines, recipes.logistics, recipes.motion, recipes.aviation, recipes.extras, recipes.works, recipes.factory, recipes.electric, decor_models.recipes,
                    recipes.guide):
        chapter(sys.modules[__name__])
    for name, (recipe, unlocked_by) in RECIPES.items():
        write(DATA / NAMESPACE / "recipe" / f"{name}.json", recipe)
        if unlocked_by is None:
            continue  # Machine recipes do not appear in the recipe book.
        write(DATA / NAMESPACE / "advancement/recipes" / f"{name}.json", {
            "parent": "minecraft:recipes/root",
            "criteria": {
                "has_ingredient": {"conditions": {"items": [{"items": unlocked_by}]}, "trigger": "minecraft:inventory_changed"},
                "has_the_recipe": {"conditions": {"recipe": own(name)}, "trigger": "minecraft:recipe_unlocked"}},
            "requirements": [["has_the_recipe", "has_ingredient"]],
            "rewards": {"recipes": [own(name)]}})


# ------------------------------------------------------------------------------------------------------ tags

def tag(kind, identifier, values):
    namespace, path = identifier.split(":")
    write(DATA / namespace / "tags" / kind / f"{path}.json", {"values": values})


def write_tags():
    pickaxe = [name for name in BLOCKS if name not in WOODEN]
    tag("block", "minecraft:mineable/pickaxe", [own(name) for name in pickaxe])
    tag("block", "minecraft:mineable/axe", [own(name) for name in WOODEN])
    tag("block", "minecraft:needs_stone_tool", [own(name) for name in (
        *ORES, "raw_zinc_block", "raw_bauxite_block", "zinc_block", "brass_block", "duralumin_block")])
    tag("block", "minecraft:needs_iron_tool", [own("steel_block")])
    tag("block", "minecraft:beacon_base_blocks", [own(f"{metal}_block") for metal in ("zinc", "brass", "steel", "duralumin")])

    # Vanilla blocks in this list cannot lose anything or break when the wrench turns them.
    tag("block", own("wrench_rotatable"), [*map(own, ("corrugated_steel", "steel_truss", "crate", "stock_terminal")), "#minecraft:logs", *(
        f"minecraft:{name}" for name in (
            "quartz_pillar", "purpur_pillar", "hay_block", "bone_block", "basalt", "polished_basalt", "deepslate",
            "observer", "dispenser", "dropper", "barrel", "furnace", "blast_furnace", "smoker", "carved_pumpkin",
            "jack_o_lantern", "stonecutter", "loom", "repeater", "comparator"))])
    tag("block", own("wrench_pickup"), [own(name) for name in (
        *(f"{tier}_casing" for tier in CASINGS), "riveted_steel", "corrugated_steel", "hazard_block", "duralumin_panel",
        "steel_grate", "steel_truss", "industrial_lamp", *(name for part in CONTENT_PARTS for name in part.BLOCKS))])

    # What moving structures are made of
    tag("block", own("frames"), [own("steel_truss"), *(own(f"{tier}_casing") for tier in CASINGS),
                                 *(own(name) for name in (*content_aviation.BLOCKS, "drive_wheel", "rail_bogie", "coupler", *content_decor.FRAMES))])
    decor_models.tags(sys.modules[__name__])
    tag("block", own("electric"), [own(name) for name in content_electric.SOCKETS])
    tag("block", own("immovable"), [f"minecraft:{name}" for name in (
        "obsidian", "crying_obsidian", "respawn_anchor", "reinforced_deepslate", "spawner", "trial_spawner", "vault", "end_portal_frame",
        "end_portal", "nether_portal", "end_gateway", "beacon", "enchanting_table", "ender_chest")])

    # Common tags let other mods use our materials and the other way round.
    for kind in ("block", "item"):
        tag(kind, "c:ores/zinc", [own("zinc_ore"), own("deepslate_zinc_ore")])
        tag(kind, "c:ores/bauxite", [own("bauxite_ore")])
        tag(kind, "c:ores", ["#c:ores/zinc", "#c:ores/bauxite"])
        tag(kind, "c:storage_blocks/raw_zinc", [own("raw_zinc_block")])
        tag(kind, "c:storage_blocks/raw_bauxite", [own("raw_bauxite_block")])
        stored = [name for name in ("zinc", "brass", "steel", "duralumin")]
        for name in stored:
            tag(kind, f"c:storage_blocks/{name}", [own(f"{name}_block")])
        tag(kind, "c:storage_blocks", [f"#c:storage_blocks/{name}" for name in ("raw_zinc", "raw_bauxite", *stored)])
    for common, name in METALS.items():
        tag("item", f"c:ingots/{common}", [own(f"{name}_ingot")])
    tag("item", "c:ingots", [f"#c:ingots/{common}" for common in METALS])
    for group, folder, names in (("nugget", "nuggets", ("zinc", "brass", "steel")),
                                 ("plate", "plates", ("iron", "copper", "brass", "steel", "duralumin")),
                                 ("gear", "gears", ("wooden", "brass", "steel"))):
        for name in names:
            tag("item", f"c:{folder}/{name}", [own(f"{name}_{group}")])
        tag("item", f"c:{folder}", [f"#c:{folder}/{name}" for name in names])
    for name in ("zinc", "bauxite"):
        tag("item", f"c:raw_materials/{name}", [own(f"raw_{name}")])
    tag("item", "c:raw_materials", ["#c:raw_materials/zinc", "#c:raw_materials/bauxite"])
    tag("item", "c:rods/steel", [own("steel_rod")])
    tag("item", "c:rods", ["#c:rods/steel"])
    tag("item", "c:tools/wrench", [own("wrench")])


# ----------------------------------------------------------------------------------------------- ore generation

def write_ore_generation():
    veins = {
        "zinc_ore": (8, [("stone", "zinc_ore"), ("deepslate", "deepslate_zinc_ore")], 9,
                     {"type": "minecraft:trapezoid", "min_inclusive": {"absolute": -40}, "max_inclusive": {"absolute": 56}}),
        "bauxite_ore": (10, [("stone", "bauxite_ore")], 7,
                        {"type": "minecraft:uniform", "min_inclusive": {"absolute": 40}, "max_inclusive": {"absolute": 120}}),
    }
    for name, (size, targets, count, height) in veins.items():
        write(DATA / NAMESPACE / "worldgen/configured_feature" / f"{name}.json", {
            "type": "minecraft:ore",
            "config": {"discard_chance_on_air_exposure": 0.0, "size": size, "targets": [
                {"state": {"Name": own(block)},
                 "target": {"predicate_type": "minecraft:tag_match", "tag": f"minecraft:{stone}_ore_replaceables"}}
                for stone, block in targets]}})
        write(DATA / NAMESPACE / "worldgen/placed_feature" / f"{name}.json", {
            "feature": own(name),
            "placement": [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
                          {"type": "minecraft:height_range", "height": height}, {"type": "minecraft:biome"}]})


def write_guide():
    """One line per page and scene keeps the file readable."""
    library = content_guide.library()
    lines = [f' "categories": {json.dumps(library["categories"])}']
    lines.append(' "pages": [\n' + ",\n".join(f"  {json.dumps(entry)}" for entry in library["pages"]) + "\n ]")
    lines.append(' "scenes": {\n' + ",\n".join(f"  {json.dumps(name)}: {json.dumps(entry)}" for name, entry in library["scenes"].items()) + "\n }")
    path = ASSETS / "guide/library.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("{\n" + ",\n".join(lines) + "\n}\n", encoding="utf-8")
    # Everybody receives the book once, because without it nobody would know where to begin.
    write(DATA / NAMESPACE / "advancement/guide_book.json", {
        "criteria": {"joined": {"trigger": "minecraft:tick"}},
        "rewards": {"loot": [f"{NAMESPACE}:gift/guide_book"]},
    })
    write(DATA / NAMESPACE / "loot_table/gift/guide_book.json", {
        "type": "minecraft:advancement_reward",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NAMESPACE}:guide_book"}]}],
    })


def write_achievements():
    """Most achievements ask for items. The others have a criterion only our own code can fulfil."""
    for name, (parent, icon, frame, _, _, items) in content_goals.GOALS.items():
        texts = f"advancement.{NAMESPACE}.{name}"
        criteria = {choices.split("|")[0]: {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": [own(item) for item in choices.split("|")]}]}}
                    for choices in items} or {"done": {"trigger": "minecraft:impossible"}}
        display = {"icon": {"id": own(icon), "count": 1}, "title": {"translate": f"{texts}.title"}, "description": {"translate": f"{texts}.description"}, "frame": frame}
        if parent is None:
            # The first one opens the page. Everybody gets it at once, so there is no need to talk about it.
            display |= {"background": own("block/riveted_steel"), "show_toast": False, "announce_to_chat": False}
        write(DATA / NAMESPACE / "advancement" / f"{name}.json", ({"parent": own(parent)} if parent else {}) | {
            "display": display, "criteria": criteria, "requirements": [[criterion] for criterion in criteria]})


def main():
    for path in (ASSETS / "models", ASSETS / "blockstates", ASSETS / "items", ASSETS / "equipment", ASSETS / "lang", ASSETS / "textures", DATA):
        shutil.rmtree(path, ignore_errors=True)
    write_textures()
    write_models()
    for index, language in enumerate(("uk_ua", "ru_ru")):
        write(ASSETS / "lang" / f"{language}.json", translations(index))
    write_guide()
    write_achievements()
    for name in BLOCKS:
        write(DATA / NAMESPACE / "loot_table/blocks" / f"{name}.json", loot_table(name))
    write_recipes()
    write_tags()
    write_ore_generation()
    files = [path for path in RESOURCES.rglob("*") if path.is_file()]
    print(f"{len(files)} files, {len(BLOCKS)} blocks, {len(ITEMS)} items, {len(RECIPES)} recipes")


if __name__ == "__main__":
    main()

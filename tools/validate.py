"""Checks assets and data files for mistakes the game would only mention in its log, or not at all.

Usage: python3 tools/validate.py
Needs nothing but Python, so the automatic build runs it as well.
"""
import json
import pathlib
import re
import struct
import sys

from content import BLOCKS, CREATIVE_ONLY, FLUIDS, INTERFACE, ITEMS, NAMESPACE, SAME_IN_BOTH, USED_DIRECTLY

ROOT = pathlib.Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "src/main/resources"
ASSETS = RESOURCES / "assets" / NAMESPACE
DATA = RESOURCES / "data"
JAVA = "\n".join(path.read_text(encoding="utf-8") for folder in ("src/main/java", "src/client/java")
                 for path in sorted((ROOT / folder).rglob("*.java")))
# Tags from Minecraft and the Fabric API that our recipes use.
KNOWN_TAGS = {"minecraft:planks", "minecraft:logs", "minecraft:coals", "c:rods/wooden", "c:ingots/iron", "c:ingots/copper",
              "c:dyes/yellow", "c:dyes/black", "c:glass_panes", "c:dusts/redstone", "c:gems/quartz", "minecraft:wool",
              "minecraft:wooden_slabs"}
problems = []


def check(condition, message):
    if not condition:
        problems.append(message)


def load(path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as error:
        problems.append(f"{path.relative_to(ROOT)}: {error}")
        return {}


def own(identifier):
    namespace, _, path = identifier.partition(":")
    return path if namespace == NAMESPACE else None


def check_registration():
    """Java code and content table have to agree."""
    fluids = set(re.findall(r'= register\("(\w+)"\)', java("fluid/ModFluids")))
    check(fluids == set(FLUIDS), f"liquids: Java and content.py differ in {fluids ^ set(FLUIDS)}")
    buckets = {f"{name}_bucket" for name in FLUIDS}
    for name, table, file in (("blocks", set(BLOCKS), "ModBlocks"), ("items", set(ITEMS) - buckets, "ModItems")):
        # Every helper method takes the name of the block as its first argument.
        registered = set(re.findall(r'public static final \w+ \w+ = \w+\(\s*"(\w+)"', java(f"registry/{file}"))) - {"moving_part"}
        check(registered == table, f"{name}: Java and content.py differ in {registered ^ table}")
    parts = {name.lower() for name in re.findall(r"\b[A-Z][A-Z_]+\b", re.search(r"enum Part[^{]*\{([^;]*);", java("block/MovingPartBlock"))[1])}
    drawn = {path.stem for path in (ASSETS / "models/block/moving").glob("*.json")}
    check(parts == drawn, f"moving parts: Java and models differ in {parts ^ drawn}")


def java(name):
    return (ROOT / f"src/main/java/dev/mechanicalrevolution/{name}.java").read_text(encoding="utf-8")


def check_models():
    used_textures = set()
    models = {path.relative_to(ASSETS / "models").with_suffix("").as_posix(): load(path)
              for path in (ASSETS / "models").rglob("*.json")}
    for name, model in models.items():
        parent = own(model.get("parent", ""))
        check(parent is None or parent in models, f"model {name}: parent {parent} is missing")
        textures = model.get("textures", {})
        for key, texture in textures.items():
            if texture.startswith("#"):
                check(texture[1:] in textures, f"model {name}: {key} points to unknown {texture}")
            elif own(texture):
                used_textures.add(own(texture))
        for element in model.get("elements", []):
            values = element["from"] + element["to"]
            check(all(-16 <= value <= 32 for value in values), f"model {name}: box {values} is too large for the game")
            check(all(a < b for a, b in zip(element["from"], element["to"])), f"model {name}: box {values} is inside out")
            for face in element["faces"].values():
                check(face["texture"][1:] in textures, f"model {name}: face uses unknown {face['texture']}")
                check(all(0 <= value <= 16 for value in face.get("uv", [])), f"model {name}: uv {face.get('uv')} out of range")

    files = {path.relative_to(ASSETS / "textures").with_suffix("").as_posix(): path
             for path in (ASSETS / "textures").rglob("*.png")}
    check(used_textures <= set(files), f"missing textures: {used_textures - set(files)}")
    check(set(files) <= used_textures, f"unused textures: {set(files) - used_textures}")
    for name, path in files.items():
        size = struct.unpack(">II", path.read_bytes()[16:24])
        check(size == (16, 16), f"texture {name} is {size}")

    shown = set()
    for name in (*BLOCKS, *FLUIDS, "moving_part"):
        state = load(ASSETS / "blockstates" / f"{name}.json")
        for variant in (*state.get("variants", {}).values(), *(part["apply"] for part in state.get("multipart", []))):
            check(own(variant["model"]) in models, f"block state {name}: model {variant['model']} is missing")
            shown.add(own(variant["model"]))
    for name in (*BLOCKS, *ITEMS):
        reference = load(ASSETS / "items" / f"{name}.json").get("model", {}).get("model", "")
        check(own(reference) in models, f"item {name}: model {reference} is missing")
        shown.add(own(reference))
    check(set(models) == shown, f"models that are never shown: {set(models) - shown}")


def check_languages():
    ukrainian, russian = (load(ASSETS / "lang" / f"{code}.json") for code in ("uk_ua", "ru_ru"))
    check(set(ukrainian) == set(russian), f"languages differ in {set(ukrainian) ^ set(russian)}")
    names = f"screen.{NAMESPACE}.settings.language."
    for code, texts, foreign in (("uk_ua", ukrainian, "ыэъё"), ("ru_ru", russian, "іїєґ'’")):
        for key, text in texts.items():
            check(text.strip() == text and text, f"{code}: {key} is empty or padded")
            if key.startswith(names):
                continue  # Languages are always shown in their own spelling.
            check(not set(text.lower()) & set(foreign), f"{code}: {key} contains letters of the other language: {text}")
            check(not re.search(r"[A-Za-z]", re.sub(r"%(\d\$)?s", "", text)), f"{code}: {key} contains Latin letters: {text}")

    for key, text in ukrainian.items():
        # A copied line often has no telltale letters, but it is identical in both files.
        check(text != russian.get(key) or text in SAME_IN_BOTH or key.startswith(names), f"{key} is not translated: {text}")

    # Every key mentioned in Java code has to exist. Keys built from parts are listed by their beginning.
    for prefix in ("message", "itemGroup", "key"):
        for suffix in re.findall(rf'"{prefix}\." \+ MechanicalRevolution\.MOD_ID \+ "([\w.]+)"', JAVA):
            check(any(key.startswith(f"{prefix}.{NAMESPACE}{suffix}") for key in ukrainian), f"no text for {prefix}…{suffix}")
    for prefix, pattern in (("reading", r'lines\.accept\("(\w+)"'), ("adjust", r'valueName\(\) \{\s*return "(\w+)"')):
        for name in re.findall(pattern, JAVA):
            check(any(key.startswith(f"{prefix}.{NAMESPACE}.{name}") for key in ukrainian), f"no text for {prefix} {name}")
    for key, text in ukrainian.items():
        check(text.count("%s") == russian.get(key, "").count("%s"), f"{key}: the languages use different placeholders")
    for suffix in re.findall(r'KEY \+ "(\.[\w.]+)"', JAVA):
        check(any(key.startswith(f"screen.{NAMESPACE}.settings{suffix}") for key in ukrainian), f"no text for settings{suffix}")
    check(set(INTERFACE) <= set(ukrainian), "interface texts are missing, run generate_assets.py")
    for key in (*(f"block.{NAMESPACE}.{name}" for name in BLOCKS), *(f"item.{NAMESPACE}.{name}" for name in ITEMS)):
        check(key in ukrainian and f"{key}.description" in ukrainian, f"{key} has no name or explanation")


def item_tags():
    tags = {}
    for path in DATA.glob("*/tags/item/**/*.json"):
        namespace = path.relative_to(DATA).parts[0]
        name = path.relative_to(DATA / namespace / "tags/item").with_suffix("").as_posix()
        tags[f"{namespace}:{name}"] = load(path)["values"]
    return tags


def check_recipes():
    tags = item_tags()
    everything = {f"{NAMESPACE}:{name}" for name in (*BLOCKS, *ITEMS)}

    def members(tag):
        result = set()
        for value in tags.get(tag, []):
            result |= members(value[1:]) if value.startswith("#") else {value}
        return result

    for tag, values in tags.items():
        for value in values:
            known = value[1:] in tags if value.startswith("#") else value in everything or not own(value)
            check(known, f"tag {tag} contains unknown {value}")

    recipes = []
    for path in sorted((DATA / NAMESPACE / "recipe").glob("*.json")):
        recipe = load(path)
        ingredients = list(recipe.get("key", {}).values()) + recipe.get("ingredients", [])
        if "ingredient" in recipe:
            ingredients.append(recipe["ingredient"])
        for ingredient in ingredients:
            if ingredient.startswith("#"):
                check(ingredient[1:] in tags or ingredient[1:] in KNOWN_TAGS, f"recipe {path.stem}: unknown tag {ingredient}")
            elif own(ingredient):
                check(ingredient in everything, f"recipe {path.stem}: unknown item {ingredient}")
        check(recipe["result"]["id"] in everything, f"recipe {path.stem}: unknown result")
        advancement = load(DATA / NAMESPACE / "advancement/recipes" / path.name)
        check(advancement.get("rewards", {}).get("recipes") == [f"{NAMESPACE}:{path.stem}"], f"recipe {path.stem} is never unlocked")
        recipes.append((ingredients, recipe["result"]["id"]))

    # Two different recipes must never match the same grid.
    grids = {}
    for path in sorted((DATA / NAMESPACE / "recipe").glob("*.json")):
        recipe = load(path)
        if recipe["type"] == "minecraft:crafting_shaped":
            grid = tuple(tuple(recipe["key"].get(char, "") for char in row) for row in recipe["pattern"])
        elif recipe["type"] == "minecraft:crafting_shapeless":
            grid = tuple(sorted(recipe["ingredients"]))
        else:
            grid = (recipe["type"], recipe["ingredient"])
        check(grid not in grids, f"recipes {path.stem} and {grids.get(grid)} use the same ingredients")
        grids[grid] = path.stem

    # Starting with nothing but the ores, everything else has to be craftable.
    available = {f"{NAMESPACE}:{name}" for name in ("raw_zinc", "raw_bauxite", "zinc_ore", "deepslate_zinc_ore", "bauxite_ore")}
    changed = True
    while changed:
        changed = False
        for ingredients, result in recipes:
            if result not in available and all(
                    (ingredient[1:] in KNOWN_TAGS or members(ingredient[1:]) & available) if ingredient.startswith("#")
                    else ingredient in available or not own(ingredient) for ingredient in ingredients):
                available.add(result)
                changed = True
    impossible = everything - available - {f"{NAMESPACE}:{name}" for name in CREATIVE_ONLY}
    check(not impossible, f"impossible to obtain: {impossible}")

    # Parts nobody needs are clutter.
    needed = {item for ingredients, _ in recipes for ingredient in ingredients
              for item in (members(ingredient[1:]) if ingredient.startswith("#") else {ingredient})}
    unused = {f"{NAMESPACE}:{name}" for name in ITEMS} - needed - {f"{NAMESPACE}:{name}" for name in USED_DIRECTLY}
    check(not unused, f"items without any use: {unused}")


def check_blocks():
    for name in BLOCKS:
        text = json.dumps(load(DATA / NAMESPACE / "loot_table/blocks" / f"{name}.json"))
        dropped = set(re.findall(rf'"{NAMESPACE}:(\w+)"', text))
        check(dropped and dropped <= {*BLOCKS, *ITEMS}, f"loot table of {name} drops {dropped}")
    mineable = set()
    for tool in ("pickaxe", "axe"):
        mineable |= {own(value) for value in load(DATA / "minecraft/tags/block/mineable" / f"{tool}.json").get("values", [])}
    check(mineable == set(BLOCKS), f"no tool is assigned to {set(BLOCKS) - mineable}")
    for feature in (DATA / NAMESPACE / "worldgen/placed_feature").glob("*.json"):
        target = own(load(feature).get("feature", ""))
        check((DATA / NAMESPACE / "worldgen/configured_feature" / f"{target}.json").exists(), f"{feature.stem} places unknown {target}")
        check(f'addOre("{feature.stem}")' in JAVA, f"ore vein {feature.stem} is never added to the world")


def check_sounds():
    definitions = load(ASSETS / "sounds.json")
    registered = set(re.findall(r'= register\("([\w.]+)"\)', (ROOT / "src/main/java/dev/mechanicalrevolution/registry/ModSounds.java")
                                .read_text(encoding="utf-8")))
    check(registered == set(definitions), f"sounds: Java and sounds.json differ in {registered ^ set(definitions)}")
    for event, definition in definitions.items():
        check(definition["subtitle"] in INTERFACE, f"sound {event} has no subtitle text")
        for sound in definition["sounds"]:
            file = ASSETS / "sounds" / f"{own(sound)}.ogg"
            check(file.exists(), f"sound file {file.name} is missing")
            if file.exists():
                # Byte 11 of the Vorbis header holds the channel count. Only mono sounds get quieter with distance.
                header = file.read_bytes()
                check(header[header.index(b"\x01vorbis") + 11] == 1, f"{file.name} is not mono")


def main():
    for step in (check_registration, check_models, check_languages, check_recipes, check_blocks, check_sounds):
        step()
    if problems:
        print(*problems, sep="\n")
        sys.exit(f"{len(problems)} problem(s) found")
    print(f"All good: {len(BLOCKS)} blocks, {len(ITEMS)} items, {sum(1 for _ in RESOURCES.rglob('*.json'))} JSON files.")


if __name__ == "__main__":
    main()

"""Checks assets and data files for mistakes the game would only mention in its log, or not at all.

Usage: python3 tools/validate.py
Needs nothing but Python, so the automatic build runs it as well.
"""
import json
import pathlib
import re
import struct
import sys
import zlib

import content_decor
import content_electric
import content_goals
from content import BLOCKS, CREATIVE_ONLY, FLUIDS, INTERFACE, ITEMS, MADE_BY_BLOCKS, NAMESPACE, SAME_IN_BOTH, USED_DIRECTLY

ROOT = pathlib.Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "src/main/resources"
ASSETS = RESOURCES / "assets" / NAMESPACE
DATA = RESOURCES / "data"
JAVA = "\n".join(path.read_text(encoding="utf-8") for folder in ("src/main/java", "src/client/java")
                 for path in sorted((ROOT / folder).rglob("*.java")))
# Tags from Minecraft and the Fabric API that our recipes use.
KNOWN_TAGS = {
    *(f"minecraft:{name}" for name in (
        "planks", "logs", "coals", "buttons", "wool", "wooden_slabs", "bamboo_blocks", "crimson_stems", "warped_stems", "leaves", "sand",
        *(f"{wood}_logs" for wood in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak")))),
    *(f"c:{name}" for name in (
        "rods/wooden", "rods/blaze", "ingots/iron", "ingots/copper", *(f"dyes/{colour}" for colour in content_decor.COLOURS), "leathers", "glass_panes", "dusts/redstone",
        "gems/quartz", "gems/lapis", "storage_blocks/iron", "raw_materials/iron", "raw_materials/copper", "raw_materials/gold", "cobblestones",
        "gravels", "stones", "seeds",
        *(f"ores/{ore}" for ore in ("iron", "copper", "gold", "coal", "redstone", "lapis", "diamond", "emerald", "quartz"))))}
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
        registered |= decoration() if file == "ModBlocks" else set()
        check(registered == table, f"{name}: Java and content.py differ in {registered ^ table}")
    entities = set(re.findall(r'EntityType<\w+> \w+ = register\("(\w+)"', java("registry/ModEntities")))
    named = {key.split(".")[-1] for key in INTERFACE if key.startswith(f"entity.{NAMESPACE}.")}
    check(entities == named, f"entities: Java and content differ in {entities ^ named}")
    parts = {name.lower() for name in re.findall(r"\b[A-Z][A-Z_]+\b", re.search(r"enum Part[^{]*\{([^;]*);", java("block/MovingPartBlock"))[1])}
    drawn = {path.stem for path in (ASSETS / "models/block/moving").glob("*.json")}
    check(parts == drawn, f"moving parts: Java and models differ in {parts ^ drawn}")


def decoration():
    """Names that the loops of DecorBlocks.java register."""
    text = java("registry/DecorBlocks")
    skipped = {name.lower() for name in re.findall(r"colour != DyeColor\.(\w+)", text)}
    check(skipped == set(content_decor.OLD_ENVELOPES), f"envelopes: Java leaves out {skipped}")
    families = re.findall(r'new Material\("(\w+)"', text) + [f"{colour}_airframe" for colour in content_decor.COLOURS]
    result = {f"{family}{part}" for family in families for part in ("", "_stairs", "_slab")}
    return result | set(re.findall(r'seeThrough\("(\w+)"', text)) | {f"{colour}_envelope" for colour in content_decor.COLOURS if colour not in skipped}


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

    windows = {path.name for path in (ASSETS / "textures/gui").glob("*.png")}
    drawn = set(re.findall(r'"textures/gui/(\w+\.png)"', JAVA))
    check(windows == drawn, f"window textures: Java and files differ in {windows ^ drawn}")
    for path in (ASSETS / "equipment").glob("*.json"):
        used_textures |= {f"entity/equipment/{layer}/{own(entry['texture'])}" for layer, entries in load(path)["layers"].items() for entry in entries}
        check(f'"{path.stem}"' in java("registry/ModItems"), f"equipment {path.stem} belongs to no item")
    files = {path.relative_to(ASSETS / "textures").with_suffix("").as_posix(): path
             for path in (ASSETS / "textures").rglob("*.png") if path.parent.name != "gui"}
    check(used_textures <= set(files), f"missing textures: {used_textures - set(files)}")
    check(set(files) <= used_textures, f"unused textures: {set(files) - used_textures}")
    for name, path in files.items():
        size = struct.unpack(">II", path.read_bytes()[16:24])
        check(size == ((64, 32) if "equipment" in name else (16, 16)), f"texture {name} is {size}")

    shown = set()
    for name in (*BLOCKS, *FLUIDS, "moving_part"):
        state = load(ASSETS / "blockstates" / f"{name}.json")
        for variant in (*state.get("variants", {}).values(), *(part["apply"] for part in state.get("multipart", []))):
            check(own(variant["model"]) in models, f"block state {name}: model {variant['model']} is missing")
            shown.add(own(variant["model"]))
    for name in (*BLOCKS, *ITEMS):
        definition = load(ASSETS / "items" / f"{name}.json").get("model", {})
        looks = [*(case["model"] for case in definition["cases"]), definition["fallback"]] if "cases" in definition else [definition]
        for look in looks:
            check(own(look.get("model", "")) in models, f"item {name}: model {look.get('model')} is missing")
            shown.add(own(look.get("model", "")))
    check(set(models) == shown, f"models that are never shown: {set(models) - shown}")
    check_layers(models, files)


def is_solid(path):
    """Whether a texture covers everything. Reads the few kinds of PNG files our own tools write."""
    data, place, packed = path.read_bytes(), 8, b""
    width, _, depth, colour, *_ = struct.unpack(">IIBBBBB", data[16:29])
    assert (depth, colour) == (8, 6), path
    while place < len(data):
        length, kind = struct.unpack(">I4s", data[place:place + 8])
        packed += data[place + 8:place + 8 + length] if kind == b"IDAT" else b""
        place += length + 12
    raw, stride, above = zlib.decompress(packed), 4 * width, bytes(4 * width)
    for row in range(len(raw) // (stride + 1)):
        method, line = raw[row * (stride + 1)], bytearray(raw[row * (stride + 1) + 1:(row + 1) * (stride + 1)])
        for i in range(stride):
            a, b, c = line[i - 4] if i >= 4 else 0, above[i], above[i - 4] if i >= 4 else 0
            near = min((abs(b - c), 0, a), (abs(a - c), 1, b), (abs(a + b - 2 * c), 2, c))[2]
            line[i] = (line[i] + (0, a, b, (a + b) // 2, near)[method]) % 256
        if min(line[3::4]) < 255:
            return False
        above = line
    return True


def check_layers(models, files):
    """Blocks whose textures have holes need a render layer of their own, or the holes turn black."""
    text = (ROOT / "src/client/java/dev/mechanicalrevolution/client/render/BlockLayers.java").read_text(encoding="utf-8")
    layered = {name.lower() for name in re.findall(r"ModBlocks\.(\w+)", text)} | set(re.findall(r'seeThrough\("(\w+)"', java("registry/DecorBlocks")))
    solid = {f"{NAMESPACE}:{name}": is_solid(path) for name, path in files.items() if name.startswith("block/")}
    for name in BLOCKS:
        state = load(ASSETS / "blockstates" / f"{name}.json")
        parts = (*state.get("variants", {}).values(), *(part["apply"] for part in state.get("multipart", [])))
        textures = {texture for part in parts for texture in models[own(part["model"])].get("textures", {}).values() if not texture.startswith("#")}
        holes = {texture for texture in textures if not solid.get(texture, "ore" not in name)}
        check(bool(holes) == (name in layered), f"block {name}: {'needs' if holes else 'does not need'} a see-through layer {holes or ''}")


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
    for path in sorted((ROOT / "src").rglob("*.java")):
        text = path.read_text(encoding="utf-8")
        for constant, prefix in re.findall(r'String (\w+) = "([\w.]+)\." \+ MechanicalRevolution\.MOD_ID \+ "\."', text):
            for name in re.findall(rf'\b{constant} \+ "(\w+)"', text):
                check(any(key.startswith(f"{prefix}.{NAMESPACE}.{name}") for key in ukrainian), f"{path.stem}: no text for {prefix} {name}")
    findings = set(re.findall(r'(?:add|Line)\([^;]*?"([a-z_]+)"', java("aviation/PreflightCheck"))) | set(re.findall(r': "([a-z_]+)", ', java("aviation/PreflightCheck")))
    written = {key.split(".check_")[1] for key in ukrainian if key.startswith(f"aircraft.{NAMESPACE}.check_")}
    check(findings <= written, f"pre-flight check: no text for {findings - written}")
    check(written <= set(re.findall(r'"([a-z_]+)"', java("aviation/PreflightCheck"))), f"pre-flight check: texts without use {written}")
    for source in ("Aircraft", "Vehicle", "Train"):
        for name in re.findall(r'(?:tell\(player, [^";]*|tellEveryone\(|refuse\(player, |failed\()"(\w+)"', java(f"entity/{source}Entity")):
            check(f"message.{NAMESPACE}.aircraft.{name}" in ukrainian, f"no text for the vehicle message {name}")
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


def check_assembly_lines():
    """Every step has to continue the one before it, and the last one has to be the one Java counts up to."""
    lengths = {name: int(steps) for name, steps in re.findall(r'unfinished\("(\w+)", (\d+)\)', java("registry/ModItems"))}
    made, used, finished = set(), set(), {}
    for path in sorted((DATA / NAMESPACE / "recipe").rglob("*.json")):
        recipe = load(path)
        if not own(recipe["type"]):
            continue
        started = [(own(entry["item"]), entry["step"]) for entry in recipe.get("ingredients", []) if entry.get("step")]
        for entry in recipe.get("results", []):
            step = entry["item"].get("components", {}).get(f"{NAMESPACE}:assembly_step")
            if step:
                made.add((own(entry["item"]["id"]), step))
                check(step == 1 and not started or started == [(own(entry["item"]["id"]), step - 1)], f"recipe {path.stem} does not follow step {step - 1}")
            elif started:
                finished[started[0][0]] = started[0][1] + 1
        used |= set(started)
    check(made == used, f"assembly lines that break off: {made ^ used}")
    check(finished == lengths, f"assembly lines: Java counts {lengths}, the recipes {finished}")


def check_achievements():
    """All of them have to hang on one tree, ask for existing things and match the deeds Java knows."""
    goals = content_goals.GOALS
    for name, (parent, icon, frame, _, _, items) in goals.items():
        check(load(DATA / NAMESPACE / "advancement" / f"{name}.json").get("criteria"), f"achievement {name} has no file, run generate_assets.py")
        check(frame in ("task", "goal", "challenge"), f"achievement {name}: unknown frame {frame}")
        wanted = {item for choices in items for item in choices.split("|")}
        check(wanted | {icon} <= {*BLOCKS, *ITEMS}, f"achievement {name} asks for unknown things {(wanted | {icon}) - {*BLOCKS, *ITEMS}}")
        way = [name]
        while parent is not None and parent in goals and parent not in way:
            way.append(parent)
            parent = goals[parent][0]
        check(parent is None and way[-1] == "engineer", f"achievement {name} does not hang on the tree")
    deeds = set(re.findall(r'^\t[A-Z_]+\("(\w+)"\)', java("registry/Deed"), re.M))
    check(deeds == {name for name, goal in goals.items() if not goal[5]}, f"achievements: Java knows the deeds {deeds}")
    files = {path.stem for path in (DATA / NAMESPACE / "advancement").glob("*.json")}
    check(files == set(goals) | {"guide_book"}, f"achievements: files and list differ in {files ^ set(goals)}")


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

    def known(value):
        return value[1:] in tags or value[1:] in KNOWN_TAGS if value.startswith("#") else value in everything or not own(value)

    def pail(portion):
        """Liquids are counted as the bucket that holds them."""
        return f"{portion['id']}_bucket" if own(portion["id"]) else portion["id"]

    recipes = []
    folder = DATA / NAMESPACE / "recipe"
    for path in sorted(folder.rglob("*.json")):
        name = path.relative_to(folder).with_suffix("").as_posix()
        recipe = load(path)
        if own(recipe["type"]):
            ingredients = [entry["item"] for entry in recipe.get("ingredients", [])]
            results = [entry["item"]["id"] for entry in recipe.get("results", [])]
            ingredients += [pail(recipe["fluid"])] if "fluid" in recipe else []
            results += [pail(recipe["fluid_result"])] if "fluid_result" in recipe else []
            check(own(recipe["type"]) == path.parent.name, f"recipe {name} lies in the wrong folder")
            check(ingredients and results, f"recipe {name} is incomplete")
        else:
            ingredients = list(recipe.get("key", {}).values()) + recipe.get("ingredients", [])
            ingredients += [recipe["ingredient"]] if "ingredient" in recipe else []
            results = [recipe["result"]["id"]]
            advancement = load(DATA / NAMESPACE / "advancement/recipes" / f"{name}.json")
            check(advancement.get("rewards", {}).get("recipes") == [f"{NAMESPACE}:{name}"], f"recipe {name} is never unlocked")
        for value in (*ingredients, *results):
            check(known(value), f"recipe {name}: unknown {value}")
        recipes.append((ingredients, results))

    # Two different recipes must never match the same grid.
    grids = {}
    for path in sorted(folder.rglob("*.json")):
        recipe = load(path)
        if own(recipe["type"]):
            # The amount does not tell two recipes apart, because a full stack always contains enough for both.
            grid = (recipe["type"], tuple(sorted((entry["item"], entry.get("step", 0)) for entry in recipe.get("ingredients", []))), recipe.get("fluid", {}).get("id"))
        elif recipe["type"] == "minecraft:crafting_shaped":
            grid = tuple(tuple(recipe["key"].get(char, "") for char in row) for row in recipe["pattern"])
        elif recipe["type"] == "minecraft:crafting_shapeless":
            grid = tuple(sorted(recipe["ingredients"]))
        elif recipe["type"] == "minecraft:stonecutting":
            grid = (recipe["type"], recipe["ingredient"], recipe["result"]["id"])  # The player picks one of many results.
        else:
            grid = (recipe["type"], recipe["ingredient"])
        check(grid not in grids, f"recipes {path.stem} and {grids.get(grid)} use the same ingredients")
        grids[grid] = path.stem

    # Starting with nothing but the ores, everything else has to be craftable.
    available = {f"{NAMESPACE}:{name}" for name in ("raw_zinc", "raw_bauxite", "zinc_ore", "deepslate_zinc_ore", "bauxite_ore")}
    changed = True
    while changed:
        changed = False
        for ingredients, results in recipes:
            if not set(results) <= available and all(
                    (ingredient[1:] in KNOWN_TAGS or members(ingredient[1:]) & available) if ingredient.startswith("#")
                    else ingredient in available or not own(ingredient) for ingredient in ingredients):
                available |= set(results)
                changed = True
    impossible = everything - available - {f"{NAMESPACE}:{name}" for name in CREATIVE_ONLY | MADE_BY_BLOCKS}
    check(not impossible, f"impossible to obtain: {impossible}")

    # Parts nobody needs are clutter.
    needed = {item for ingredients, _ in recipes for ingredient in ingredients
              for item in (members(ingredient[1:]) if ingredient.startswith("#") else {ingredient})}
    unused = {f"{NAMESPACE}:{name}" for name in ITEMS} - needed - {f"{NAMESPACE}:{name}" for name in USED_DIRECTLY}
    check(not unused, f"items without any use: {unused}")


def check_guide():
    library = load(ASSETS / "guide/library.json")
    texts = load(ASSETS / "lang/uk_ua.json")
    pages = {page["id"]: page for page in library["pages"]}
    check(len(pages) == len(library["pages"]), "encyclopedia: two pages have the same name")
    explained = {}
    for name, page in pages.items():
        for item in page["items"]:
            check(own(item) in {*BLOCKS, *ITEMS}, f"page {name}: unknown item {item}")
            check(item not in explained, f"{item} is explained by {name} and {explained.get(item)}")
            explained[item] = name
        check(own(page["icon"]) in {*BLOCKS, *ITEMS}, f"page {name}: unknown icon {page['icon']}")
        check(set(page["related"]) <= set(pages), f"page {name}: unknown pages {set(page['related']) - set(pages)}")
        check(name not in page["related"], f"page {name} points to itself")
        for scene in (*page["scenes"], *filter(None, page["steps"])):
            check(scene in library["scenes"], f"page {name}: unknown scene {scene}")
        check(page["titled"] or page["items"], f"page {name} has no title")
        # Every working part needs the full explanation, materials and decoration get by with less.
        if page["category"] not in ("lessons", "materials", "decoration") and name not in ("wrench", "tachometer", "creative_motor", "welder", "biofuel", "lubricant"):
            check(len(page["sections"]) == 7, f"page {name} explains only {page['sections']}")
    missing = {f"{NAMESPACE}:{name}" for name in (*BLOCKS, *ITEMS)} - set(explained) - {f"{NAMESPACE}:guide_book"}
    check(not missing, f"encyclopedia: nothing about {missing}")
    used = {scene for page in pages.values() for scene in (*page["scenes"], *page["steps"])} - {""}
    check(set(library["scenes"]) == used, f"encyclopedia: scenes nobody shows: {set(library['scenes']) - used}")
    for name, scene in library["scenes"].items():
        places = [tuple(block[:3]) for block in scene["blocks"]]
        check(len(places) == len(set(places)), f"scene {name}: two blocks in the same place")
        for _, _, _, block, properties, _, *example in scene["blocks"]:
            for item in example:
                check(not own(item) or own(item).partition("#")[0] in {*BLOCKS, *ITEMS}, f"scene {name}: unknown item {item}")
            if not own(block):
                continue
            check(own(block) in BLOCKS, f"scene {name}: unknown block {block}")
            state = load(ASSETS / "blockstates" / f"{own(block)}.json")
            wanted = set(filter(None, properties.split(",")))
            if "variants" in state:
                # The axis of parts that only consist of moving models does not appear in their block state.
                rests = [wanted - set(key.split(",")) for key in state["variants"] if set(filter(None, key.split(","))) <= wanted]
                check(any(rest <= {"axis=x", "axis=y", "axis=z", "facing=up"} for rest in rests), f"scene {name}: {block} has no state {properties}")
            else:
                known = {f"{key}={choice}" for part in state["multipart"] for key, value in part.get("when", {}).items() for choice in value.split("|")}
                check(all(value.replace("false", "true") in known for value in wanted), f"scene {name}: {block} has no state {properties}")
    for category in library["categories"]:
        check(any(page["category"] == category["id"] for page in pages.values()), f"encyclopedia: category {category['id']} is empty")
    longest = max((len(text), key) for key, text in texts.items() if key.startswith(f"guide.{NAMESPACE}.page"))
    check(longest[0] < 420, f"{longest[1]} is too long for a page")


def check_blocks():
    for name in BLOCKS:
        text = json.dumps(load(DATA / NAMESPACE / "loot_table/blocks" / f"{name}.json"))
        dropped = set(re.findall(rf'"name": "{NAMESPACE}:(\w+)"', text))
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


def check_devices():
    """Whatever has moving parts needs a renderer, and whatever takes electricity needs a socket."""
    code = "".join(path.read_text(encoding="utf-8") for path in sorted((ROOT / "src/client/java").rglob("*Layouts.java")))
    renderers = set(re.findall(r"Parts\(ModBlockEntities\.(\w+)\)", (ROOT / "src/client/java/dev/mechanicalrevolution/client/render/BlockRenderers.java").read_text(encoding="utf-8")))
    moving = set(re.findall(r"ModBlocks\.(\w+)", code))
    for kind, arguments in re.findall(r"BlockEntityType<[^;=]*> (\w+) = (?:register|processing)\((.*?)\);", java("registry/ModBlockEntities"), re.S):
        blocks = moving & set(re.findall(r"ModBlocks\.(\w+)", arguments))
        check(not blocks or kind in renderers, f"moving parts of {blocks} are never drawn: BlockRenderers does not know {kind}")
    appliances = set(re.findall(r'^\t[A-Z_]+\("(\w+)", [\d.]+\)', java("power/Appliance"), re.M))
    check(appliances and appliances <= set(content_electric.SOCKETS), f"no cable can be plugged into {appliances - set(content_electric.SOCKETS)}")
    check(set(content_electric.SOCKETS) <= set(BLOCKS), f"unknown blocks with sockets: {set(content_electric.SOCKETS) - set(BLOCKS)}")


def main():
    for step in (check_registration, check_models, check_languages, check_recipes, check_assembly_lines, check_achievements, check_guide, check_blocks, check_sounds, check_devices):
        step()
    if problems:
        print(*problems, sep="\n")
        sys.exit(f"{len(problems)} problem(s) found")
    print(f"All good: {len(BLOCKS)} blocks, {len(ITEMS)} items, {sum(1 for _ in RESOURCES.rglob('*.json'))} JSON files.")


if __name__ == "__main__":
    main()

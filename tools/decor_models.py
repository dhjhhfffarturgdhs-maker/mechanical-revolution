"""Models, recipes and tags of all decoration. The shapes of stairs, slabs, panes and doors come from the game."""
from content_decor import BLOCKS, COLOURS, FAMILIES, MATERIALS, OLD_ENVELOPES, PANES

OWN = "mechanical_revolution:block/"
STAIRS = {"": "stairs", "_inner": "inner_stairs", "_outer": "outer_stairs"}
PANE_PARTS = ("post", "side", "side_alt", "noside", "noside_alt")
DOOR_PARTS = tuple(f"{half}_{hinge}{way}" for half in ("bottom", "top") for hinge in ("left", "right") for way in ("", "_open"))
ITEM_MODELS = {name: f"{name}_item" for name in (*PANES, "steel_ladder", "steel_door")} | {"steel_trapdoor": "steel_trapdoor_bottom"}


def moving_parts():
    return {}


def block_models():
    result = {}
    for name in FAMILIES:
        texture = {side: OWN + name for side in ("bottom", "top", "side")}
        result[name] = {"parent": "minecraft:block/cube_all", "textures": {"all": OWN + name}}
        result |= {f"{name}_stairs{suffix}": {"parent": f"minecraft:block/{parent}", "textures": texture} for suffix, parent in STAIRS.items()}
        result[f"{name}_slab"] = {"parent": "minecraft:block/slab", "textures": texture}
        result[f"{name}_slab_top"] = {"parent": "minecraft:block/slab_top", "textures": texture}
    for name in ("industrial_glass", "brass_glass", *(f"{name}_envelope" for name in COLOURS if name not in OLD_ENVELOPES)):
        result[name] = {"parent": "minecraft:block/cube_all", "textures": {"all": OWN + name}}
    for name, (pane, rim) in PANES.items():
        for part in PANE_PARTS:
            result[f"{name}_{part}"] = {"parent": f"minecraft:block/template_glass_pane_{part}", "textures": {"pane": OWN + pane, "edge": OWN + rim}}
        result[f"{name}_item"] = {"parent": "minecraft:item/generated", "textures": {"layer0": OWN + pane}}
    result["steel_ladder"] = {"parent": "minecraft:block/ladder", "textures": {"texture": OWN + "steel_ladder", "particle": OWN + "steel_ladder"}}
    result["steel_ladder_item"] = {"parent": "minecraft:item/generated", "textures": {"layer0": OWN + "steel_ladder"}}
    result["steel_door_item"] = {"parent": "minecraft:item/generated", "textures": {"layer0": OWN + "steel_door_item"}}
    for part in DOOR_PARTS:
        result[f"steel_door_{part}"] = {"parent": f"minecraft:block/door_{part}",
                                        "textures": {"top": OWN + "steel_door_top", "bottom": OWN + "steel_door_bottom"}}
    for part in ("bottom", "top", "open"):
        result[f"steel_trapdoor_{part}"] = {"parent": f"minecraft:block/template_orientable_trapdoor_{part}", "textures": {"texture": OWN + "steel_trapdoor"}}
    return result


def stairs_state(model):
    """The forty variants of a staircase, calculated the way the game places its own."""
    turns = {"east": 0, "south": 90, "west": 180, "north": 270}
    variants = {}
    for facing, turn in turns.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                kind = shape.split("_")[0]
                y = turn
                if half == "bottom" and shape.endswith("left"):
                    y -= 90
                if half == "top" and shape.endswith("right"):
                    y += 90
                variant = {"model": f"{model}{'' if kind == 'straight' else '_' + kind}"}
                if half == "top":
                    variant["x"] = 180
                if y % 360:
                    variant["y"] = y % 360
                if len(variant) > 1:
                    variant["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = variant
    return {"variants": variants}


def slab_state(full):
    return {"variants": {f"type={kind}": {"model": model} for kind, model in (("bottom", f"{full}_slab"), ("top", f"{full}_slab_top"), ("double", full))}}


def pane_state(name):
    parts = [{"apply": {"model": f"{OWN}{name}_post"}}]
    for side, model, y in (("north", "side", 0), ("east", "side", 90), ("south", "side_alt", 0), ("west", "side_alt", 90)):
        parts.append({"when": {side: "true"}, "apply": {"model": f"{OWN}{name}_{model}"} | ({"y": y} if y else {})})
    for side, model, y in (("north", "noside", 0), ("east", "noside_alt", 0), ("south", "noside_alt", 90), ("west", "noside", 270)):
        parts.append({"when": {side: "false"}, "apply": {"model": f"{OWN}{name}_{model}"} | ({"y": y} if y else {})})
    return {"multipart": parts}


def door_state():
    variants = {}
    for facing, turn in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
        for half, part in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for opened in (False, True):
                    y = (turn + (0 if not opened else 90 if hinge == "left" else 270)) % 360
                    model = {"model": f"{OWN}steel_door_{part}_{hinge}{'_open' if opened else ''}"}
                    variants[f"facing={facing},half={half},hinge={hinge},open={str(opened).lower()}"] = model | ({"y": y} if y else {})
    return {"variants": variants}


def trapdoor_state():
    variants = {}
    for facing, turn in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
        for half in ("bottom", "top"):
            closed = {"model": f"{OWN}steel_trapdoor_{half}"}
            variants[f"facing={facing},half={half},open=false"] = closed | ({"y": turn} if turn else {})
            opened = {"model": f"{OWN}steel_trapdoor_open"}
            y = turn
            if half == "top":
                opened["x"] = 180
                y = (turn + 180) % 360
            variants[f"facing={facing},half={half},open=true"] = opened | ({"y": y} if y else {})
    return {"variants": variants}


def block_state(name, states):
    if name not in BLOCKS:
        return None
    family = name.removesuffix("_stairs").removesuffix("_slab")
    if family in FAMILIES and name.endswith("_stairs"):
        return stairs_state(OWN + name)
    if family in FAMILIES and name.endswith("_slab"):
        return slab_state(OWN + family)
    if name in PANES:
        return pane_state(name)
    if name == "steel_ladder":
        return states.horizontal_state({"": name})
    if name == "steel_door":
        return door_state()
    if name == "steel_trapdoor":
        return trapdoor_state()
    return {"variants": {"": {"model": OWN + name}}}


# ----------------------------------------------------------------------------------------------------- recipes

def recipes(g):
    own = g.own
    ring = ["###", "#O#", "###"]
    nugget, plate = "#c:nuggets/steel", {metal: f"#c:plates/{metal}" for metal in ("steel", "copper", "brass")}
    build = dict(category="building")
    g.shaped("industrial_bricks", 8, ring, {"#": "minecraft:bricks", "O": own("rivets")}, **build)
    g.shaped("sooty_bricks", 8, ring, {"#": own("industrial_bricks"), "O": "#minecraft:coals"}, **build)
    g.shaped("concrete_panel", 8, ring, {"#": "minecraft:smooth_stone", "O": "#c:rods/steel"}, **build)
    g.shaped("concrete_tiles", 4, ["##", "##"], {"#": own("concrete_panel")}, **build)
    g.shaped("checker_plate", 8, [" P ", "PNP", " P "], {"P": plate["steel"], "N": nugget}, **build)
    g.machine("washing", "rusted_steel", [own("riveted_steel")], [own("rusted_steel")], 60, fluid=("minecraft:water", 100))
    for metal in ("steel", "copper", "brass"):
        g.shaped(f"{metal}_tiles", 8, [" P ", "PRP", " P "], {"P": plate[metal], "R": own("rivets")}, **build)
    g.shaped("zinc_tiles", 8, [" P ", "PRP", " P "], {"P": "#c:ingots/zinc", "R": own("rivets")}, **build)
    for name in FAMILIES:
        g.shaped(f"{name}_stairs", 4, ["#  ", "## ", "###"], {"#": own(name)}, **build)
        g.shaped(f"{name}_slab", 6, ["###"], {"#": own(name)}, **build)
    for name in MATERIALS:
        g.stonecut(f"{name}_stairs", 1, own(name))
        g.stonecut(f"{name}_slab", 2, own(name))
    g.shaped("industrial_glass", 8, ring, {"#": "minecraft:glass", "O": "#c:rods/steel"}, unlocked_by=own("steel_rod"), **build)
    g.shaped("brass_glass", 8, ring, {"#": "minecraft:glass", "O": plate["brass"]}, unlocked_by=own("brass_plate"), **build)
    for name in ("industrial_glass", "brass_glass"):
        g.shaped(f"{name}_pane", 16, ["###", "###"], {"#": own(name)}, **build)
    g.shaped("steel_bars", 8, ["###", "###"], {"#": nugget}, **build)
    g.shaped("mesh_fence", 6, ["NRN", "NRN"], {"N": "#c:nuggets/zinc", "R": "#c:rods/steel"}, unlocked_by=own("steel_rod"), **build)
    g.shaped("steel_ladder", 6, ["R R", "RRR", "R R"], {"R": "#c:rods/steel"}, **build)
    g.shaped("steel_door", 3, ["PP", "PP", "PP"], {"P": plate["steel"]}, **build)
    g.shaped("steel_trapdoor", 2, ["PPP", "PPP"], {"P": plate["steel"]}, **build)
    for name in COLOURS:
        dye = f"#c:dyes/{name}"
        g.shaped(f"{name}_airframe", 8, ring, {"#": f"#{own('painted_airframes')}", "O": dye}, unlocked_by=own("airframe"), **build)
        if name not in OLD_ENVELOPES:
            g.shaped(f"{name}_envelope", 8, ring, {"#": own("envelope"), "O": dye}, unlocked_by=own("envelope"), **build)


def tags(g):
    own = g.own
    hulls = [own("airframe"), *(own(f"{name}_airframe") for name in COLOURS)]
    g.tag("item", own("painted_airframes"), hulls)
    for kind in ("block", "item"):
        g.tag(kind, "minecraft:stairs", [own("airframe_stairs"), *(own(f"{name}_stairs") for name in FAMILIES)])
        g.tag(kind, "minecraft:slabs", [own("airframe_slab"), *(own(f"{name}_slab") for name in FAMILIES)])
        g.tag(kind, "minecraft:doors", [own("steel_door")])
        g.tag(kind, "minecraft:trapdoors", [own("steel_trapdoor")])
    g.tag("block", "minecraft:climbable", [own("steel_ladder")])
    g.tag("block", own("aircraft_hull"), [own(name) for name in (
        "airframe_stairs", "airframe_slab", "aircraft_window", "duralumin_panel", "industrial_glass", "industrial_glass_pane", "brass_glass", "brass_glass_pane",
        *(f"{name}_airframe{part}" for name in COLOURS for part in ("_stairs", "_slab")))])

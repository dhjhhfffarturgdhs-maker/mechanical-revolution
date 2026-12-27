"""Models of the powered machines (Phase 3). Fronts look north, axles of moving parts point up."""
from content import NAMESPACE
from kinetic_models import flange, shell
from shapes import around, bar, build, crosswise, cylinder, disc, face_uv, north, ring, shaft


def saw_blade(radius=7, teeth=14):
    result = disc(radius - 1.2, 7.5, 8.5, "steel", sides=12)
    result += around(teeth, (7.1, 7.55, 8 + radius - 1.6), (8.9, 8.45, 8 + radius), "steel", skip=("north",))
    return result + disc(2, 6.6, 9.4, "brass")


def drill_head():
    result = [bar((6.4, 8, 6.4), (9.6, 14, 9.6), "steel")] + disc(5.6, 13, 14.6, "dark")
    for step, radius in enumerate((5.0, 4.1, 3.2, 2.3, 1.4)):
        y = 14.6 + step * 1.8
        result += disc(radius, y, y + 1.85, "steel")
        for side in range(3):
            # Cutting ridges wind around the cone.
            result += around(1, (7.3, y + 0.1, 8 + radius - 1), (8.7, y + 1.7, 8 + radius + 0.7), "brass",
                             offset=side * 120 + step * 28, skip=("north",))
    return result


def moving_parts():
    return {
        "press_head": [bar((4, 10.4, 4), (12, 12.4, 12), "dark"), bar((6.4, 12.4, 6.4), (9.6, 20, 9.6), "steel"),
                       bar((5.4, 12.4, 5.4), (10.6, 13.4, 10.6), "brass")],
        "saw_blade": saw_blade(),
        "whisk": [bar((7.1, 3.4, 7.1), (8.9, 15, 8.9), "steel")] + disc(2.2, 9, 10.4, "brass")
        + around(4, (7.5, 3, 8.6), (8.5, 7.8, 12.2), "steel") + around(4, (7.3, 3, 11.8), (8.7, 8.6, 12.6), "dark"),
        "roller": disc(2.5, 2, 14, "dark") + around(8, (7.3, 2.4, 10), (8.7, 13.6, 11.4), "steel", skip=("north",))
        + disc(1.6, 0.6, 15.4, "steel"),
        "impeller": around(6, (7.6, 7, 9), (8.4, 9.4, 13), "steel") + disc(1.8, 6.6, 9.8, "brass"),
        "drum": ring(4.6, 5.2, 4, 12, "copper") + disc(5, 3.6, 4.4, "copper") + around(3, (7.4, 4.4, 10.6), (8.6, 11.8, 12.7), "steel"),
        "bowl": ring(4.8, 5.6, 6, 13, "steel", sides=12) + disc(5.2, 5.2, 6.2, "steel", sides=12)
        + around(6, (7.5, 6.2, 8), (8.5, 12, 12.9), "brass") + disc(1.6, 4, 13.6, "dark"),
        "forming_roll": disc(2.1, 3, 13, "steel") + disc(2.3, 5, 5.8, "brass") + disc(2.3, 10.2, 11, "brass") + disc(1.2, 1, 15, "dark"),
        "grindstone": disc(6, 5.4, 10.6, "stone", sides=16) + disc(1.8, 3, 13, "steel") + around(4, (7.2, 5.2, 9), (8.8, 10.8, 11), "dark"),
        "crafting_hand": [bar((7, 12, 7), (9, 18, 9), "steel"), bar((5, 10.8, 5), (11, 12.4, 11), "brass")]
        + around(4, (7.4, 9.2, 9.6), (8.6, 11, 10.8), "dark"),
        "reel": disc(1.2, 0.8, 15.2, "steel") + around(5, (7.6, 1.4, 11.4), (8.4, 14.6, 13.4), "steel")
        + [box for low in (1.2, 7.4, 13.6) for box in around(5, (7.3, low, 8.8), (8.7, low + 1.2, 11.6), "wood")],
        "drill_head": drill_head(),
        "fan_blades": [bar((7, 8, 7), (9, 13, 9), "steel")] + disc(2, 11.4, 14.4, "brass")
        + around(6, (6.4, 12.2, 9.4), (9.6, 13.2, 14.6), "copper"),
        "hand": [bar((6.6, 4, 6.6), (9.4, 14, 9.4), "steel"), bar((5.4, 13.6, 5.4), (10.6, 15, 10.6), "brass")]
        + around(3, (7.2, 14.8, 10.4), (8.8, 18, 11.8), "dark"),
    }


# -------------------------------------------------------------------------------------------------- housings

def side_flanges():
    return [flange("west"), flange("east")]


def press():
    result = [bar((0.4, 0, 1), (15.6, 3, 15), "frame"), bar((4, 3, 4), (12, 5.4, 12), "dark")]
    for x in (0.6, 12.4):
        result.append(bar((x, 3, 4), (x + 3, 13, 12), "plate"))
    result += [bar((0.4, 12.6, 3), (15.6, 16, 13), "frame"), bar((5, 12.4, 2.4), (11, 15.4, 13.6), "hazard")]
    return result + side_flanges()


def saw():
    result = [bar((0.8, 0, 0.8), (15.2, 2, 15.2), "frame"), bar((1.6, 2, 1.6), (14.4, 10, 14.4), "plate"),
              bar((0.8, 10, 0.8), (7, 11.2, 15.2), "frame"), bar((9, 10, 0.8), (15.2, 11.2, 15.2), "frame"),
              bar((7, 10, 11.6), (9, 11.2, 15.2), "frame"), bar((3, 11.2, 13), (13, 13, 14.4), "brass"),
              bar((4, 4, 0.9), (12, 8.6, 1.7), "vent", uv=face_uv)]
    return result + side_flanges()


def mixer():
    result = [bar((1, 0, 1), (15, 2, 15), "frame")]
    for a, b in (((1.6, 2, 1.6), (14.4, 9, 3)), ((1.6, 2, 13), (14.4, 9, 14.4)), ((1.6, 2, 3), (3, 9, 13)), ((13, 2, 3), (14.4, 9, 13))):
        result.append(bar(a, b, "copper_plate", uv=face_uv))
    for a, b in (((1, 8.6, 1), (15, 10, 3)), ((1, 8.6, 13), (15, 10, 15)), ((1, 8.6, 3), (3, 10, 13)), ((13, 8.6, 3), (15, 10, 13))):
        result.append(bar(a, b, "copper"))
    for x in (0.2, 13.8):
        result.append(bar((x, 0, 6), (x + 2, 16, 10), "frame"))
    result += [bar((0.2, 13, 5), (15.8, 16, 11), "frame"), bar((5.4, 12.4, 4.4), (10.6, 15.6, 11.6), "brass_plate", uv=face_uv)]
    return result + side_flanges()


def crusher():
    result = [bar((0.6, 0, 0.6), (15.4, 2.4, 15.4), "frame"), bar((1.4, 2.4, 1.4), (14.6, 7.4, 14.6), "black_plate", uv=face_uv)]
    for a, b in (((0.6, 7, 0.6), (15.4, 15.4, 2.6)), ((0.6, 7, 13.4), (15.4, 15.4, 15.4)), ((0.6, 7, 2.6), (2.6, 15.4, 13.4)),
                 ((13.4, 7, 2.6), (15.4, 15.4, 13.4))):
        result.append(bar(a, b, "plate", uv=face_uv))
    for a, b in (((0, 14.6, 0), (16, 16, 2)), ((0, 14.6, 14), (16, 16, 16)), ((0, 14.6, 2), (2, 16, 14)), ((14, 14.6, 2), (16, 16, 14))):
        result.append(bar(a, b, "hazard"))
    result.append(bar((4, 2.4, 0.4), (12, 6.4, 1.6), "vent", uv=face_uv))
    return result + side_flanges()


def industrial_furnace():
    result = [bar((0.4, 0, 0.4), (15.6, 2, 15.6), "frame"), bar((1, 2, 1), (15, 12, 15), "brick", uv=face_uv),
              bar((0.4, 11.4, 0.4), (15.6, 13, 15.6), "frame"), bar((3, 2.6, 0.1), (13, 10.6, 1.4), "firebox", uv=face_uv, emission=9),
              bar((10.6, 13, 10.6), (14.4, 16, 14.4), "brick", uv=face_uv), bar((10, 15, 10), (15, 16, 15), "band")]
    result += ring(4.4, 5.4, 12.8, 14.6, "brass", sides=12)
    return result + side_flanges()


def washing_machine():
    result = shell("copper_frame", "copper_plate") + ring_front(5.4, 6.6, 0.3, 1.4, "steel")
    result += [bar((3, 13, 0.4), (13, 14.8, 1.2), "brass"), bar((4, 13.4, 0.1), (5.2, 14.4, 0.6), "red"),
               bar((6, 13.4, 0.1), (7.2, 14.4, 0.6), "green"), bar((3.2, 14.8, 5), (6.2, 16, 8), "copper")]
    # An opening shows the drum: the middle of the front panel is missing.
    result = [element for element in result if not (element["from"] == [2, 2, 2] or element["from"] == (2, 2, 2))]
    result += [bar((2, 2, 12.6), (14, 14, 14), "copper_plate", uv=face_uv), bar((2, 2, 2), (2.8, 14, 12.6), "dark"),
               bar((13.2, 2, 2), (14, 14, 12.6), "dark"), bar((2.8, 2, 2), (13.2, 2.8, 12.6), "dark"),
               bar((2.8, 13.2, 2), (13.2, 14, 12.6), "dark")]
    for a, b in (((2, 2, 1.4), (14, 3.4, 2)), ((2, 12.6, 1.4), (14, 14, 2)), ((2, 3.4, 1.4), (3.4, 12.6, 2)), ((12.6, 3.4, 1.4), (14, 12.6, 2))):
        result.append(bar(a, b, "copper"))
    return result + side_flanges()


def ring_front(inner, outer, low, high, texture):
    """A ring standing on the front side."""
    return north(ring(inner, outer, 16 - high, 16 - low, texture, sides=12))


def centrifuge():
    result = [bar((1, 0, 1), (15, 2, 15), "frame")] + cylinder(6.6, 2, 4.6, "plate", axis="y", sides=12)
    result += ring(6.2, 7, 4.6, 11, "blue", sides=12) + ring(6, 7.4, 10.6, 12, "steel", sides=12)
    for x in (0.4, 13.6):
        for z in (0.4, 13.6):
            result.append(bar((x, 0, z), (x + 2, 12.4, z + 2), "frame"))
    result.append(bar((5, 2.2, 0.4), (11, 6.2, 1.4), "dial_low", uv=face_uv))
    return result + side_flanges()


def metal_former():
    result = [bar((0.4, 0, 0.4), (15.6, 2.6, 15.6), "frame"), bar((2.4, 2.6, 7), (13.6, 13, 15), "green", uv=face_uv)]
    for x in (0.6, 13):
        result.append(bar((x, 2.6, 1.4), (x + 2.4, 14, 15), "frame"))
    result += [bar((0.4, 13, 1), (15.6, 15.4, 15), "frame"), bar((3.4, 6.2, 0), (12.6, 7, 4), "steel"),
               bar((6.6, 15.4, 3), (9.4, 16, 6), "red")]
    return result + side_flanges()


def industrial_grinder():
    result = [bar((1, 0, 1), (15, 2, 15), "frame"), bar((3, 2, 4), (13, 5, 12), "plate"), bar((2, 4.4, 2), (14, 5.6, 14), "copper"),
              bar((3.6, 9.4, 0.6), (12.4, 10.4, 3), "steel")]
    for x in (0.8, 12.6):
        result.append(bar((x, 2, 5.4), (x + 2.6, 13, 10.6), "frame"))
    return result + side_flanges()


def mechanical_crafter():
    result = [bar((0.8, 0, 0.8), (15.2, 2, 15.2), "brass_frame"), bar((1.4, 2, 1.4), (14.6, 9, 14.6), "brass_panel", uv=face_uv),
              bar((1, 9, 1), (15, 10, 15), "crafting_top", uv=face_uv)]
    for z in (1, 13.4):
        for x in (0.8, 13.6):
            result.append(bar((x, 10, z), (x + 1.6, 15, z + 1.6), "brass"))
    result += [bar((0.8, 14.4, 0.8), (15.2, 16, 3), "brass_frame"), bar((0.8, 14.4, 13), (15.2, 16, 15.2), "brass_frame"),
               bar((6, 14.6, 3), (10, 15.8, 13), "steel")]
    return result + side_flanges()


def drill():
    result = [flange("south"), bar((2, 2, 6), (14, 14, 14.8), "plate", uv=face_uv), bar((1.4, 1.4, 11), (14.6, 14.6, 13), "hazard"),
              bar((1.4, 1.4, 5.4), (14.6, 14.6, 7), "frame")]
    return result + cylinder(4.6, 2.4, 6, "dark", axis="z")


def harvester():
    result = [bar((0.6, 0, 7), (15.4, 3, 15.4), "frame"), bar((2.4, 3, 7.6), (13.6, 12, 14.8), "green", uv=face_uv)]
    for x in (0.3, 14.3):
        result.append(bar((x, 5, 0.6), (x + 1.4, 11, 13), "frame"))
    result += [bar((3, 12, 9), (13, 14, 14), "brass"), bar((2, 1, 5.4), (14, 2, 7.6), "steel")]
    return result + side_flanges()


def deployer():
    result = [flange("south"), bar((2, 2, 4), (14, 14, 14.8), "brass_panel", uv=face_uv)]
    for x, y in ((1.4, 1.4), (12.6, 1.4), (1.4, 12.6), (12.6, 12.6)):
        result.append(bar((x, y, 2), (x + 2, y + 2, 14.8), "brass"))
    return result + [bar((4, 4, 1.4), (12, 12, 4), "frame"), bar((6.4, 14.4, 6), (9.6, 15.6, 10), "red")]


def fan():
    result = [flange("south")]
    for a, b in (((0, 0, 0), (16, 2, 9)), ((0, 14, 0), (16, 16, 9)), ((0, 2, 0), (2, 14, 9)), ((14, 2, 0), (16, 14, 9))):
        result.append(bar(a, b, "copper_frame"))
    result += [bar((7, 2, 8), (9, 14, 9.4), "dark"), bar((2, 7, 8), (14, 9, 9.4), "dark")]
    return result + cylinder(4.2, 9, 14.8, "plate", axis="z")


HOUSINGS = {"press": (press, "plate"), "saw": (saw, "plate"), "mixer": (mixer, "copper_plate"), "crusher": (crusher, "plate"),
            "industrial_furnace": (industrial_furnace, "brick"), "washing_machine": (washing_machine, "copper_plate"),
            "centrifuge": (centrifuge, "blue"), "metal_former": (metal_former, "green"), "industrial_grinder": (industrial_grinder, "plate"),
            "mechanical_crafter": (mechanical_crafter, "brass_panel"), "drill": (drill, "plate"), "harvester": (harvester, "green"),
            "deployer": (deployer, "brass_panel"), "fan": (fan, "copper_frame")}
ITEM_MODELS = {name: f"{name}_item" for name in HOUSINGS}


def moved(elements, x=0.0, y=0.0, z=0.0):
    """Copies a model to another place inside the block."""
    offset = (x, y, z)
    result = []
    for element in elements:
        copy = dict(element, **{key: [value + offset[i] for i, value in enumerate(element[key])] for key in ("from", "to")})
        if "rotation" in element:
            copy["rotation"] = dict(element["rotation"], origin=[value + offset[i] for i, value in enumerate(element["rotation"]["origin"])])
        result.append(copy)
    return result


def block_models():
    parts = moving_parts()
    stubs = crosswise(shaft("steel", 12, 16)) + crosswise(shaft("steel", 0, 4))
    result = {f"moving/{name}": build(elements, next(iter(elements[0]["faces"].values()))["texture"][1:]) for name, elements in parts.items()}
    inside = {
        "press": parts["press_head"], "saw": moved(crosswise(parts["saw_blade"]), 0, 1, -4), "mixer": parts["whisk"],
        "crusher": moved(crosswise(parts["roller"]), 0, 3.6, -3.4) + moved(crosswise(parts["roller"]), 0, 3.6, 3.4),
        "industrial_furnace": moved(parts["impeller"], 0, 5.4, 0), "washing_machine": moved(north(parts["drum"]), 0, 0, -1.6),
        "centrifuge": parts["bowl"],
        "metal_former": moved(crosswise(parts["forming_roll"]), 0, 2.3, -3.6) + moved(crosswise(parts["forming_roll"]), 0, -2.3, -3.6),
        "industrial_grinder": moved(crosswise(parts["grindstone"]), 0, 3.4, 0), "mechanical_crafter": parts["crafting_hand"],
        "drill": north(parts["drill_head"]), "harvester": moved(crosswise(parts["reel"]), 0, 0, -6.5), "deployer": north(parts["hand"]),
        "fan": north(parts["fan_blades"])}
    for name, (housing, particle) in HOUSINGS.items():
        result[name] = build(housing(), particle)
        extra = [] if name in ("drill", "deployer", "fan") else stubs
        result[f"{name}_item"] = build(housing() + inside[name] + extra, particle)
    return result


def block_state(name, facing_state, cable_state):
    return facing_state({"": name}) if name in HOUSINGS else None

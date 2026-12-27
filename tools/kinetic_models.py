"""Models of Phase 2: shafts, gears, controls and engines. Fronts look north, axles point up."""
from content import NAMESPACE
from shapes import around, bar, build, crosswise, cylinder, disc, face_uv, gear, north, ring, shaft, small_display



def own(name):
    return f"{NAMESPACE}:{name}"


NAMES = {"small": "small_cogwheel", "medium": "cogwheel", "large": "large_cogwheel"}


def chain_link():
    """A roller chain along the axle direction. Its plates stand across the south side."""
    result = []
    for y in range(0, 16, 4):
        for z in (6.5, 8.8):
            result.append(bar((7.1, y + 0.2, z), (8.9, y + 3.8, z + 0.7), "steel"))
        result.append(bar((7.4, y + 1.4, 7.2), (8.6, y + 2.6, 8.8), "dark"))
    return result


def sprocket():
    result = shaft("steel")
    result += disc(4.6, 6.4, 9.6, "steel")
    result += around(8, (7.2, 7.3, 12), (8.8, 8.7, 13.4), "dark")
    result += disc(3.6, 4.5, 11.5, "brass")
    return result


def flywheel():
    result = shaft("steel")
    result += ring(15, 20, 4, 12, "dark", sides=16)
    result += ring(14.6, 15.4, 5, 11, "brass", sides=16)
    result += around(6, (6.9, 6, 11), (9.1, 10, 23.2), "steel", skip=("north", "south"))
    result += disc(4.6, 3.6, 12.4, "brass")
    return result


def crank():
    return [bar((6.6, 8, 6.6), (9.4, 13.2, 9.4), "steel"), bar((6.9, 13, 4.6), (9.1, 14.4, 17), "steel"),
            bar((6.4, 12.8, 6.4), (9.6, 14.6, 9.6), "brass"), bar((7.1, 14.4, 14.6), (8.9, 19.4, 16.4), "wood")]


def water_wheel():
    result = shaft("wood", 0, 16)
    for low in (2, 12.4):
        result += ring(15.5, 18, low, low + 1.6, "planks", sides=16)
        result += around(8, (7.2, low + 0.2, 11), (8.8, low + 1.4, 22.5), "wood", skip=("north",))
    result += around(8, (7.4, 2.2, 14), (8.6, 13.8, 23.9), "planks", offset=22.5)
    result += around(8, (7.4, 2.2, 14), (8.6, 13.8, 23.9), "planks")
    result += disc(4.8, 1.6, 14.4, "planks")
    result += disc(5.1, 2.6, 3.6, "band") + disc(5.1, 12.4, 13.4, "band")
    return result


def windmill_hub():
    result = [bar((6.2, 4, 6.2), (9.8, 14, 9.8), "steel")]
    result += disc(6, 12, 17, "planks")
    result += disc(6.3, 13.2, 15.8, "band")
    result += disc(3.2, 17, 19.4, "brass")
    return result


def sail():
    """Half of one sail: a pole with a lattice and a canvas, extending upwards and looking south."""
    result = [bar((7.3, 8, 7.4), (8.7, 32, 8.6), "wood")]
    for y in range(14, 32, 4):
        result.append(bar((8.7, y, 7.8), (14.2, y + 0.6, 8.3), "wood"))
    result.append(bar((13.6, 13.6, 7.75), (14.2, 31.4, 8.35), "wood"))
    result.append(bar((8.7, 13.4, 7.6), (13.8, 31.2, 7.8), "cloth"))
    return result


def moving_parts():
    """Name of every part and its boxes. Has to match the enum MovingPartBlock.Part."""
    parts = {"wooden_shaft": shaft("wood"), "steel_shaft": shaft("steel"), "half_shaft": shaft("steel", 8, 16),
             "shaft_stub": shaft("steel", 12, 16)}
    for size, name in NAMES.items():
        parts[f"wooden_{name}"] = gear("wood", size)
        parts[f"steel_{name}"] = gear("steel", size)
    parts |= {"chain_sprocket": sprocket(), "chain": chain_link(), "flywheel": flywheel(), "crank": crank(),
              "water_wheel": water_wheel(), "windmill_hub": windmill_hub(), "sail": sail(),
              "piston": [bar((6.6, 9.5, 6.6), (9.4, 17, 9.4), "steel"), bar((6, 15.2, 6), (10, 16.2, 10), "brass")],
              "crank_disc": disc(4.4, 7, 9, "brass") + [bar((7, 6.4, 10.4), (9, 9.6, 12.2), "dark")]}
    return parts


# -------------------------------------------------------------------------------------------------- housings

def shell(frame="frame", panel="panel", low=1, high=15):
    """Panels held by a frame, a little smaller than a whole block so that flanges can stand out."""
    result = [bar((low + 1, low + 1, low + 1), (high - 1, high - 1, high - 1), panel, uv=face_uv)]
    for x in (low, high - 2):
        for z in (low, high - 2):
            result.append(bar((x, low, z), (x + 2, high, z + 2), frame))
    for y in (low, high - 2):
        for z in (low, high - 2):
            result.append(bar((low + 2, y, z), (high - 2, y + 2, z + 2), frame, skip=("west", "east")))
        for x in (low, high - 2):
            result.append(bar((x, y, low + 2), (x + 2, y + 2, high - 2), frame, skip=("north", "south")))
    return result


FLANGES = {"north": ((3, 3, 0), (13, 13, 1.4)), "south": ((3, 3, 14.6), (13, 13, 16)), "west": ((0, 3, 3), (1.4, 13, 13)),
           "east": ((14.6, 3, 3), (16, 13, 13)), "up": ((3, 14.6, 3), (13, 16, 13)), "down": ((3, 0, 3), (13, 1.4, 13))}


def flange(side, texture="bearing"):
    return bar(*FLANGES[side], texture, uv=face_uv)


def gearbox(selected):
    result = shell("brass_frame", "plate") + [flange("north"), flange("south")]
    for x, side in ((14.2, 1), (0.8, -1)):
        result.append(bar((x, 3.5, 3.5), (x + 1, 12.5, 12.5), "selector", uv=face_uv))
        pointer = (14.9, 15.6) if side > 0 else (0.4, 1.1)
        angle = (75 - selected * 30) * side
        result.append(bar((pointer[0], 7.5, 7.5), (pointer[1], 12, 8.5), "red", rotation=("x", angle, (8, 8, 8))))
    return result


def angle_gearbox():
    result = shell("frame", "plate") + [flange(side) for side in ("north", "south", "west", "east")]
    result += disc(4, 14.4, 15.8, "brass") + disc(4, 0.2, 1.6, "brass")
    return result


def switched(kind, powered):
    colour = {"clutch": "blue", "reverser": "green", "brake": "red"}[kind]
    result = [flange("north"), flange("south")]
    if kind == "brake":
        result += cylinder(5.4, 2, 14, "steel", axis="z")
        gap = 0.0 if powered else 0.9
        for x, y, w, h in ((1.4 - gap, 3, 2, 10), (12.6 + gap, 3, 2, 10)):
            result.append(bar((x, y, 4), (x + w, y + h, 12), colour))
        result += [bar((1, 12.6, 6), (15, 14.4, 10), "frame"), bar((1, 1, 6), (15, 2.6, 10), "frame")]
    elif kind == "clutch":
        gap = 1.2 if powered else 0.0
        result += cylinder(5.6, 2.5, 7.6 - gap, colour, axis="z") + cylinder(5.6, 8.4 + gap, 13.5, "steel", axis="z")
        result += [bar((2, 1, 3), (4, 3, 13), "frame"), bar((12, 1, 3), (14, 3, 13), "frame"),
                   bar((2, 0, 2), (14, 1.4, 14), "frame")]
    else:
        result += shell("frame", colour, 2, 14)
    result += [bar((6.5, 14, 6.5), (9.5, 15.2, 9.5), "frame"),
               bar((7, 15.2, 7), (9, 16, 9), "lamp_on" if powered else "lamp_off", uv=face_uv, emission=10 if powered else 0)]
    return result


def speed_controller():
    result = shell("brass_frame", "brass_plate") + [flange("north"), flange("south")]
    for x in ((14.3, 15.4), (0.6, 1.7)):
        result.append(bar((x[0], 3, 3), (x[1], 13, 13), "dial", uv=face_uv))
    result += disc(3.4, 14.4, 15.6, "steel") + [bar((7.4, 15.4, 5), (8.6, 16, 8.6), "red")]
    return result


def rotation_sensor():
    result = [flange("north"), flange("south"), bar((3, 0, 2), (13, 3, 14), "frame"), bar((4, 3, 5), (12, 14, 11), "plate")]
    for x in ((11.8, 12.8), (3.2, 4.2)):
        result.append(bar((x[0], 4.2, 4), (x[1], 12.2, 12), "dial_low", uv=face_uv))
    result += [bar((6.8, 14, 6.8), (9.2, 15.4, 9.2), "red")]
    return result


def hand_crank_base():
    return [bar((2, 2, 13), (14, 14, 16), "timber_frame", uv=face_uv), bar((4.4, 4.4, 9), (11.6, 11.6, 13), "planks"),
            bar((4, 4, 9.6), (12, 12, 10.8), "band")]


def windmill_base():
    result = [bar((1, 0, 3), (15, 3, 15), "planks"), bar((3, 3, 4), (13, 14, 14), "planks"),
              bar((2.4, 11, 3.4), (13.6, 13, 14.6), "band"), bar((2.4, 4, 3.4), (13.6, 6, 14.6), "band")]
    result += cylinder(4.6, 1.6, 4, "steel", axis="z") + [bar((4, 14, 5), (12, 16, 13), "wood")]
    result.append(flange("south", "timber_bearing"))
    return result


def steam_boiler():
    result = cylinder(7.4, 3.5, 13, "copper_plate", axis="y")
    result += cylinder(7.8, 5, 6, "band", axis="y") + cylinder(7.8, 10.6, 11.6, "band", axis="y")
    result += cylinder(5.4, 13, 14.6, "copper", axis="y") + cylinder(2.2, 14.6, 16, "brass", axis="y")
    result += [bar((0.6, 0, 0.6), (15.4, 3.6, 15.4), "frame"),
               bar((4, 1, 0), (12, 8, 1.4), "firebox", uv=face_uv, emission=6),
               bar((5.6, 8.6, -0.2), (10.4, 13.4, 0.8), "dial", uv=face_uv)]
    return result


def steam_engine():
    """Upright engine: the axle crosses the lower half, the cylinder stands on four columns."""
    result = [bar((0, 0, 0), (16, 3, 16), "frame"), bar((0.4, 3, 5), (2.4, 11, 11), "dark"),
              bar((13.6, 3, 5), (15.6, 11, 11), "dark")]
    for x in (2.6, 11.8):
        for z in (2.2, 12.2):
            result.append(bar((x, 3, z), (x + 1.6, 12, z + 1.6), "steel"))
    result += [bar((1.6, 11, 1.6), (14.4, 12.6, 14.4), "frame")]
    result += cylinder(4.2, 12.6, 15.6, "copper_plate", axis="y") + cylinder(4.6, 13.4, 14.2, "brass", axis="y")
    result += [bar((6.4, 3, 0.4), (9.6, 9, 2.4), "copper"), bar((1.2, 12.8, 6.8), (3.8, 15, 9.2), "copper")]
    return result


def combustion_engine():
    result = [flange("north"), bar((2, 0, 2), (14, 3, 15), "frame"), bar((3.4, 3, 1.4), (12.6, 9, 15), "plate")]
    for z in (2.2, 6.6, 11):
        for x, angle in ((8.6, -28), (3.4, 28)):
            result.append(bar((x, 8, z), (x + 4, 13.4, z + 3.4), "fins", rotation=("z", angle, (8, 7, 8)), uv=face_uv))
    result += [bar((13, 4.5, 2), (14.6, 6.1, 16), "dark"), bar((1.4, 4.5, 2), (3, 6.1, 16), "dark"),
               bar((6.4, 12, 4), (9.6, 15.4, 12), "red"), bar((7, 15.4, 6), (9, 16, 8), "brass")]
    return result


def electric_motor(body="blue"):
    result = [flange("north"), bar((3, 0, 3), (13, 2.6, 14), "frame")]
    result += cylinder(5.8, 1.4, 13.6, "fins", axis="z") + cylinder(6.3, 2.4, 4, body, axis="z")
    result += cylinder(6.3, 11, 13, body, axis="z") + cylinder(4.6, 13.6, 15.4, "vent", axis="z", uv=face_uv)
    result += [bar((5, 13, 5), (11, 15.8, 10.4), body), bar((6.8, 14, 10.4), (9.2, 15.4, 16), "wire")]
    return result


def generator():
    result = [flange("north"), bar((2, 0, 2), (14, 2.6, 15), "frame")]
    result += cylinder(6.4, 5.4, 11, "winding", axis="z") + cylinder(6.9, 2, 5.4, "green", axis="z")
    result += cylinder(6.9, 11, 14.4, "green", axis="z")
    result += [bar((4.6, 13.8, 6), (11.4, 16, 10.6), "black_plate", uv=face_uv), bar((6.8, 6.8, 14.4), (9.2, 9.2, 16), "wire")]
    return result


def accumulator():
    result = [bar((1, 0, 1), (15, 2, 15), "frame"), bar((1.6, 2, 1.6), (14.4, 13, 14.4), "cell", uv=face_uv),
              bar((1, 12.4, 1), (15, 13.8, 15), "black_plate")]
    result += cylinder(1.6, 13.8, 16, "copper", axis="y", centre=(4.4, 8)) + cylinder(1.6, 13.8, 16, "steel", axis="y", centre=(11.6, 8))
    return result


def creative_motor():
    result = [flange("north"), flange("south"), bar((3, 0, 3), (13, 2.6, 13), "hazard")]
    result += cylinder(5.6, 1.4, 14.6, "purple", axis="z") + cylinder(6.2, 3, 5, "brass", axis="z")
    result += cylinder(6.2, 11, 13, "brass", axis="z") + [bar((5.4, 13, 5.4), (10.6, 15, 10.6), "purple")]
    return result


def cable_parts():
    return {"power_cable_core": [bar((6, 6, 6), (10, 10, 10), "wire")],
            "power_cable_arm": [bar((6.5, 6.5, 0), (9.5, 9.5, 6), "wire")]}


SCALES = {"cogwheel": 0.42, "large_cogwheel": 0.3, "flywheel": 0.36, "water_wheel": 0.3}


def block_models():
    """All block models of this phase by file name."""
    result = {}
    for name, elements in moving_parts().items():
        scale = next((value for key, value in SCALES.items() if name.split("_", 1)[-1] == key or name == key), None)
        particle = "planks" if name.startswith("wooden_co") or name.startswith("wooden_la") or name == "water_wheel" else \
            "wood" if name in ("wooden_shaft", "wooden_small_cogwheel", "sail") else "steel"
        result[f"moving/{name}"] = build(elements, particle, small_display(scale) if scale else None)
    for selected in range(6):
        result[f"gearbox_{selected}"] = build(gearbox(selected), "brass_frame")
    result["angle_gearbox"] = build(angle_gearbox(), "frame")
    for kind in ("clutch", "reverser", "brake"):
        for state in (False, True):
            result[f"{kind}{'_on' if state else ''}"] = build(switched(kind, state), "frame")
    result |= {"speed_controller": build(speed_controller(), "brass_frame"), "rotation_sensor": build(rotation_sensor(), "frame"),
               "hand_crank": build(hand_crank_base(), "planks"), "windmill": build(windmill_base(), "planks"),
               "steam_boiler": build(steam_boiler(), "copper_plate"), "steam_engine": build(steam_engine(), "frame"),
               "combustion_engine": build(combustion_engine(), "plate"), "electric_motor": build(electric_motor(), "blue"),
               "generator": build(generator(), "green"), "accumulator": build(accumulator(), "cell"),
               "creative_motor": build(creative_motor(), "purple")}
    result |= {name: build(elements, "wire") for name, elements in cable_parts().items()}

    # Items show the housing together with its moving parts.
    end = north(shaft("steel", 8, 16))
    whole = {"hand_crank": (hand_crank_base() + north(crank()), "planks"),
             "windmill": (windmill_base() + north(windmill_hub()), "planks"),
             "steam_engine": (steam_engine() + crosswise(shaft("steel") + moving_parts()["crank_disc"]) + moving_parts()["piston"],
                              "frame"),
             "combustion_engine": (combustion_engine() + end, "plate"), "electric_motor": (electric_motor() + end, "blue"),
             "generator": (generator() + end, "green"), "creative_motor": (creative_motor() + north(shaft("steel")), "purple"),
             "rotation_sensor": (rotation_sensor() + north(shaft("steel")), "frame"),
             "speed_controller": (speed_controller() + end, "brass_frame"), "clutch": (switched("clutch", False) + end, "frame"),
             "reverser": (switched("reverser", False) + end, "frame"), "brake": (switched("brake", False) + end, "frame"),
             "gearbox": (gearbox(2) + end, "brass_frame"),
             "angle_gearbox": (angle_gearbox() + end + crosswise(shaft("steel")), "frame"),
             "power_cable": (north([bar((6.5, 0, 6.5), (9.5, 16, 9.5), "wire"), bar((6, 6, 6), (10, 10, 10), "wire")]), "wire")}
    result |= {f"{name}_item": build(elements, particle) for name, (elements, particle) in whole.items()}
    ITEM_MODELS.update({name: f"{name}_item" for name in whole})
    return result


AXLE_PARTS = ("wooden_shaft", "steel_shaft", "flywheel", "water_wheel", *(
    f"{material}_{name}" for material in ("wooden", "steel") for name in NAMES.values()))
ITEM_MODELS = {name: f"moving/{name}" for name in AXLE_PARTS} | {"chain_drive": "moving/chain_sprocket"}


def block_state(name, states):
    if name in AXLE_PARTS or name == "chain_drive":
        # Drawn by the renderer for moving parts; the game only takes the colour of the dust from here.
        return {"variants": {"": {"model": own(f"block/{ITEM_MODELS[name]}")}}}
    if name == "angle_gearbox":
        return {"variants": {"axis=x": {"model": own("block/angle_gearbox"), "x": 90, "y": 90},
                             "axis=y": {"model": own("block/angle_gearbox")},
                             "axis=z": {"model": own("block/angle_gearbox"), "x": 90}}}
    if name == "gearbox":
        return states.facing_state({f"gear={gear}": f"gearbox_{gear}" for gear in range(6)})
    if name in ("clutch", "reverser", "brake"):
        return states.facing_state({"powered=false": name, "powered=true": f"{name}_on"})
    if name == "power_cable":
        return states.cable_state("power_cable_arm", {"": "power_cable_core"})
    if name in ("speed_controller", "rotation_sensor", "hand_crank", "windmill", "steam_boiler", "steam_engine", "combustion_engine",
                "electric_motor", "generator", "accumulator", "creative_motor"):
        return states.facing_state({"": name})
    return None

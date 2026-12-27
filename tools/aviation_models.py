"""Models of aircraft parts (Phase 6). Fronts look north. Flaps and wheels are authored looking south around the middle of the block."""
from aviation_art import ENVELOPES
from content import NAMESPACE
from kinetic_models import flange
from shapes import around, bar, build, cylinder, disc, face_uv, north, shaft, small_display


def cube(texture):
    return {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NAMESPACE}:block/{texture}"}}


def skin(start, end, texture="wing"):
    """A panel that shows its texture without stretching, seen from above as well as from the side."""
    return bar(start, end, texture)


def blades(count, inner, outer, width, texture="blade", tip="yellow"):
    """Propeller blades around an axle that points up, slightly twisted against the direction of travel."""
    result = []
    for step in range(count):
        angle = step * 360 / count
        angle = angle - 360 if angle > 180 else angle
        half = width / 2
        for a, b, name in ((inner, outer - 2.4, texture), (outer - 2.4, outer, tip)):
            result.append(bar((8 - half, 7.4, 8 + a), (8 + half, 8.6, 8 + b), name, rotation=("y", angle, (8, 8, 8)) if angle else None))
    return result


def moving_parts():
    cone = disc(2.6, 5.6, 9.4, "red", sides=8) + disc(1.8, 9.4, 11, "red", sides=8) + disc(0.9, 11, 12, "red", sides=8)
    return {
        "propeller": cone + blades(2, 1.6, 15.2, 3),
        "large_propeller": disc(3.4, 5.4, 9.6, "yellow", sides=8) + disc(2.4, 9.6, 11.6, "yellow", sides=8) + disc(1.2, 11.6, 13, "yellow", sides=8)
        + blades(3, 2.2, 23.2, 4.2, tip="red"),
        "rotor_hub": disc(4, 11.2, 13.8, "steel", sides=12) + disc(2, 13.8, 15, "dark", sides=8)
        + around(4, (7, 11.8, 8), (9, 13.2, 14), "dark"),
        # Stretched to the length of the rotor by the renderer.
        "rotor_blade": [bar((6.1, 12.1, 9.4), (9.9, 12.9, 22.9), "blade"), bar((6.1, 12.09, 22.9), (9.9, 12.91, 24), "yellow")],
        "tail_rotor": disc(1.8, 6, 9.6, "steel", sides=8) + blades(2, 1.2, 15.2, 2, tip="red"),
        "aileron_flap": [bar((0.4, 6.7, 1.5), (15.6, 9.3, 7.6), "flap"), *cylinder(1.3, 0.3, 15.7, "steel", axis="x")],
        "elevator_flap": [bar((0.4, 7, -1.5), (15.6, 9, 7.6), "flap"), *cylinder(1.1, 0.3, 15.7, "steel", axis="x")],
        "rudder_flap": [bar((7, 0.4, -1.5), (9, 15.6, 7.6), "flap"), *cylinder(1.1, 0.3, 15.7, "steel", axis="y")],
        "wheel": cylinder(3.5, 6.3, 9.7, "tyre", axis="x", sides=12) + [
            bar((6.1, 5.2, 5.2), (9.9, 10.8, 10.8), "wheel", uv=face_uv, skip=("up", "down", "north", "south"))],
    }


def cockpit():
    result = [bar((0, 0, 0), (16, 5.6, 16), "airframe"), bar((0, 5.6, 0), (1.2, 10, 16), "airframe"), bar((14.8, 5.6, 0), (16, 10, 16), "airframe"),
              bar((1.2, 5.6, 0), (14.8, 12.6, 2.8), "airframe"),
              bar((1.6, 6.4, 2.8), (14.4, 12.2, 3.4), "instruments", uv=face_uv),
              bar((3, 5.6, 7.4), (13, 7.2, 13.4), "leather"), bar((3, 5.6, 13), (13, 16, 15.2), "leather"),
              bar((7.4, 5.6, 4.6), (8.6, 9.6, 5.8), "dark"), bar((7, 9.6, 4.2), (9, 10.6, 6.2), "red")]
    # A low windscreen: three panes in a frame.
    result += [bar((1.2, 12.6, 0.4), (14.8, 13.4, 1.4), "alloy"), bar((1.2, 13.4, 0.7), (14.8, 19, 1.1), "canopy", uv=face_uv, skip=("up", "down")),
               bar((1.2, 19, 0.4), (14.8, 19.8, 1.4), "alloy"), bar((0.4, 10, 0.4), (1.4, 19.8, 1.4), "alloy"), bar((14.6, 10, 0.4), (15.6, 19.8, 1.4), "alloy")]
    return result


def seat():
    return [bar((1, 0, 1), (15, 2, 15), "alloy"), bar((3, 2, 4), (5, 5, 13), "dark"), bar((11, 2, 4), (13, 5, 13), "dark"),
            bar((2, 5, 2.4), (14, 7.2, 13.4), "leather"), bar((2, 5, 12.6), (14, 16, 15), "leather"),
            bar((1, 7.2, 5), (2.4, 10, 13), "dark"), bar((13.6, 7.2, 5), (15, 10, 13), "dark")]


def wing():
    return [skin((0, 6, 1), (16, 10, 16)), bar((0, 6.8, 0), (16, 9.2, 1), "alloy")]


def hinged_wing(low, high, end):
    """The fixed half in front of a flap."""
    return [skin((0, low, 1), (16, high, end)), bar((0, low + 0.7, 0), (16, high - 0.7, 1), "alloy")]


def tail_fin(end=16):
    return [skin((6.5, 0, 1), (9.5, 16, end)), bar((7.2, 0, 0), (8.8, 16, 1), "alloy")]


def piston_engine():
    result = [bar((3.4, 3.4, 1.4), (12.6, 12.6, 15), "cowling", uv=face_uv), bar((2.4, 2.4, 11), (13.6, 13.6, 14.6), "frame"), flange("north"), flange("south")]
    # Cylinders with cooling fins stand around the crankcase like a star.
    for x, y, a, b in ((0.4, 6, 3.4, 10), (12.6, 6, 15.6, 10), (6, 0.4, 10, 3.4), (6, 12.6, 10, 15.6)):
        result.append(bar((x, y, 3), (a, b, 8.4), "fins"))
    result += [bar((3.2, 1.4, 8.6), (4.8, 3.4, 16), "copper"), bar((11.2, 1.4, 8.6), (12.8, 3.4, 16), "copper")]
    return result


def turbine_engine():
    result = cylinder(6.6, 1, 12, "alloy", axis="z", sides=12) + cylinder(7.2, 0.6, 3, "frame", axis="z", sides=12)
    result += cylinder(5, 12, 15.4, "dark", axis="z", sides=12)
    result += [bar((3, 3, 0.2), (13, 13, 0.7), "turbine_front", uv=face_uv), bar((4, 4, 15.2), (12, 12, 15.8), "turbine_back", uv=face_uv),
               bar((6, 14, 4), (10, 16, 11), "alloy"), bar((6, 0, 4), (10, 2, 11), "alloy")]
    return result


def hub_mount():
    return north(shaft("steel", 0, 7)) + [bar((5, 5, 13), (11, 11, 16), "alloy")]


def mast():
    return [bar((4, 0, 4), (12, 2, 12), "alloy"), bar((6.6, 2, 6.6), (9.4, 12, 9.4), "steel"), *disc(3.4, 6.4, 7.4, "brass", sides=8),
            bar((4.6, 7, 7.5), (5.6, 12, 8.5), "dark"), bar((10.4, 7, 7.5), (11.4, 12, 8.5), "dark")]


def landing_gear():
    return [bar((7, 8.4, 7), (9, 22, 9), "steel"), bar((6.4, 11, 6.4), (9.6, 17, 9.6), "alloy"), bar((4.6, 7.2, 7), (11.4, 8.6, 9), "dark"),
            bar((4.6, 2.6, 7.2), (5.7, 7.2, 8.8), "dark"), bar((10.3, 2.6, 7.2), (11.4, 7.2, 8.8), "dark")]


def landing_skid():
    return [bar((6.8, 0, 0), (9.2, 1.4, 16), "alloy"), bar((7.2, 1.4, 3), (8.8, 16, 4.6), "steel"), bar((7.2, 1.4, 11.4), (8.8, 16, 13), "steel")]


def pontoon():
    return [bar((3, 0, 0), (13, 8, 16), "airframe"), bar((4.4, 8, 0), (11.6, 9.4, 16), "alloy"), bar((4.6, -0.9, 0), (11.4, 0, 16), "alloy"),
            bar((7.2, 9.4, 3), (8.8, 16, 4.6), "steel"), bar((7.2, 9.4, 11.4), (8.8, 16, 13), "steel")]


def aircraft_tank():
    result = cylinder(6.8, 1, 15, "fuel_tank", axis="z", sides=12)
    for z in (0.6, 7.2, 13.8):
        result += cylinder(7.2, z, z + 1.6, "alloy", axis="z", sides=12)
    return result + [bar((6, 14.4, 3), (10, 16, 6), "brass"), bar((2, 0, 2), (14, 1.2, 14), "alloy")]


ITEM_MODELS = {name: f"{name}_item" for name in ("aileron", "elevator", "rudder", "propeller", "large_propeller", "main_rotor", "large_main_rotor",
                                                 "tail_rotor", "landing_gear", "cockpit")}
STAIRS = {"straight": "stairs", "inner": "inner_stairs", "outer": "outer_stairs"}
DIRECTED = {"passenger_seat": seat, "wing": wing, "tail_fin": tail_fin, "landing_skid": landing_skid, "pontoon": pontoon, "cockpit": cockpit,
            "landing_gear": landing_gear}


def back(elements, dx=0, dy=0, dz=0):
    """Turns a part authored looking south to the north and moves it."""
    faces = {"north": "south", "south": "north", "west": "east", "east": "west", "up": "up", "down": "down"}
    result = []
    for element in elements:
        (x0, y0, z0), (x1, y1, z1) = element["from"], element["to"]
        turned = {"from": [16 - x1 + dx, y0 + dy, 16 - z1 + dz], "to": [16 - x0 + dx, y1 + dy, 16 - z0 + dz],
                  "faces": {faces[name]: face for name, face in element["faces"].items()}}
        if "rotation" in element:
            old = element["rotation"]
            x, y, z = old["origin"]
            turned["rotation"] = {"origin": [16 - x + dx, y + dy, 16 - z + dz], "axis": old["axis"],
                                  "angle": old["angle"] if old["axis"] == "y" else -old["angle"]}
        result.append(turned)
    return result


def rotor_item(count, reach):
    parts = moving_parts()
    result = mast() + parts["rotor_hub"]
    for step in range(count):
        angle = step * 360 / count
        angle = angle - 360 if angle > 180 else angle
        result.append(bar((6.8, 12.1, 9.4), (9.2, 12.9, 8 + reach), "blade", rotation=("y", angle, (8, 8, 8)) if angle else None))
    return result


def block_models():
    parts = moving_parts()
    result = {f"moving/{name}": build(elements, "alloy") for name, elements in parts.items()}
    result |= {name: build(elements(), "alloy") for name, elements in DIRECTED.items()}
    result |= {"aileron": build(hinged_wing(6, 10, 8.4), "alloy"), "tailplane": build([skin((0, 6.5, 1), (16, 9.5, 16)), bar((0, 7.2, 0), (16, 8.8, 1), "alloy")], "alloy"),
               "elevator": build(hinged_wing(6.5, 9.5, 5.6), "alloy"), "rudder": build(tail_fin(5.6), "alloy"),
               "piston_engine": build(piston_engine(), "alloy"), "turbine_engine": build(turbine_engine(), "alloy"),
               "propeller": build(hub_mount(), "alloy"), "large_propeller": build(hub_mount(), "alloy"), "tail_rotor": build(hub_mount(), "alloy"),
               "main_rotor": build(mast(), "alloy"), "large_main_rotor": build(mast(), "alloy"), "aircraft_tank": build(aircraft_tank(), "alloy")}
    result |= {"aileron_item": build(hinged_wing(6, 10, 8.4) + back(parts["aileron_flap"], dz=1.5), "alloy"),
               "elevator_item": build(hinged_wing(6.5, 9.5, 5.6) + back(parts["elevator_flap"], dz=-1.5), "alloy"),
               "rudder_item": build(tail_fin(5.6) + back(parts["rudder_flap"], dz=-1.5), "alloy"),
               "propeller_item": build(hub_mount() + north(parts["propeller"]), "alloy", small_display(0.42)),
               "large_propeller_item": build(hub_mount() + north(parts["large_propeller"]), "alloy", small_display(0.3)),
               "tail_rotor_item": build(hub_mount() + north(parts["tail_rotor"]), "alloy", small_display(0.42)),
               "main_rotor_item": build(rotor_item(3, 21), "alloy", small_display(0.32)),
               "large_main_rotor_item": build(rotor_item(4, 23), "alloy", small_display(0.3)),
               "landing_gear_item": build(landing_gear() + back(parts["wheel"], dy=-4.5), "alloy"),
               "cockpit_item": build(cockpit(), "alloy", small_display(0.55))}
    result |= {name: cube(name) for name in ("aircraft_window", *ENVELOPES)}
    sides = {side: f"{NAMESPACE}:block/airframe{'' if side == 'side' else '_top'}" for side in ("bottom", "top", "side")}
    result["airframe"] = {"parent": "minecraft:block/cube_bottom_top", "textures": sides}
    result |= {f"airframe_stairs{'' if shape == 'straight' else '_' + shape}": {"parent": f"minecraft:block/{parent}", "textures": sides}
               for shape, parent in STAIRS.items()}
    return result | {f"airframe_slab{'' if half == 'bottom' else '_top'}": {"parent": f"minecraft:block/slab{'' if half == 'bottom' else '_top'}", "textures": sides}
                     for half in ("bottom", "top")}


def stairs_state(own):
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
                variant = {"model": own(f"block/airframe_stairs{'' if kind == 'straight' else '_' + kind}")}
                if half == "top":
                    variant["x"] = 180
                if y % 360:
                    variant["y"] = y % 360
                if len(variant) > 1:
                    variant["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = variant
    return {"variants": variants}


def block_state(name, states):
    if name in ("main_rotor", "large_main_rotor", "airframe", "aircraft_window", "aircraft_tank", *ENVELOPES):
        return {"variants": {"": {"model": states.own(f"block/{name}")}}}
    if name in ("propeller", "large_propeller", "tail_rotor", "piston_engine", "turbine_engine"):
        return states.facing_state({"": name})
    if name in DIRECTED or name in ("aileron", "tailplane", "elevator", "rudder"):
        return states.horizontal_state({"": name})
    if name == "airframe_stairs":
        return stairs_state(states.own)
    if name == "airframe_slab":
        return {"variants": {f"type={kind}": {"model": states.own(f"block/{model}")} for kind, model in
                             (("bottom", "airframe_slab"), ("top", "airframe_slab_top"), ("double", "airframe"))}}
    return None

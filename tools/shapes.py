"""Geometry helpers for machines: rings, discs, cylinders and gears made of boxes. Axles always point up."""
import math

from content import NAMESPACE
from models import box, model, strip_uv

CENTRE = (8, 8, 8)


def tex(name):
    return name if ":" in name else f"{NAMESPACE}:block/{name}"


def bar(start, end, texture, **options):
    """A box whose faces show the texture at its natural size, however long the box is."""
    options.setdefault("uv", strip_uv)
    options.setdefault("cull", False)
    return box(start, end, texture, **options)


def face_uv(*_):
    """Shows the whole texture on every face."""
    return [0, 0, 16, 16]


def around(count, start, end, texture, axis="y", offset=0.0, origin=CENTRE, wobble=0.0, **options):
    """Repeats a box around an axis. A tiny wobble keeps overlapping faces from flickering."""
    result = []
    index = "xyz".index(axis)
    for step in range(count):
        shift = [0, 0, 0]
        shift[index] = wobble * (step % 2)
        a = tuple(start[i] - shift[i] for i in range(3))
        b = tuple(end[i] + shift[i] for i in range(3))
        angle = offset + step * 360 / count
        angle = (angle + 180) % 360 - 180
        result.append(bar(a, b, texture, rotation=(axis, round(angle, 3), origin) if angle else None, **options))
    return result


def ring(inner, outer, low, high, texture, sides=8, offset=0.0, **options):
    """A regular polygon with a hole, lying flat."""
    half = outer * math.tan(math.pi / sides)
    return around(sides, (8 - half, low, 8 + inner), (8 + half, high, 8 + outer), texture, offset=offset, wobble=0.01,
                  **options)


def disc(radius, low, high, texture, sides=8, **options):
    """A filled regular polygon. Each box reaches from one side to the opposite one."""
    half = radius * math.tan(math.pi / sides)
    result = []
    for step in range(sides // 2):
        gap = 0.012 * step
        angle = step * 360 / sides
        angle = angle - 180 if angle > 90 else angle
        result.append(bar((8 - half, low - gap, 8 - radius), (8 + half, high + gap, 8 + radius), texture,
                          rotation=("y", angle, CENTRE) if angle else None, **options))
    return result


def cylinder(radius, start, end, texture, axis="y", centre=(8, 8), sides=8, **options):
    """A filled polygon along any axis. ``centre`` holds the two other coordinates in the order x, y, z."""
    half = radius * math.tan(math.pi / sides)
    others = [i for i in range(3) if i != "xyz".index(axis)]
    origin = [8, 8, 8]
    origin[others[0]], origin[others[1]] = centre
    result = []
    for step in range(sides // 2):
        gap = 0.012 * step
        a, b = [0, 0, 0], [0, 0, 0]
        index = "xyz".index(axis)
        a[index], b[index] = start - gap, end + gap
        a[others[0]], b[others[0]] = centre[0] - half, centre[0] + half
        a[others[1]], b[others[1]] = centre[1] - radius, centre[1] + radius
        angle = step * 360 / sides
        angle = angle - 180 if angle > 90 else angle
        result.append(bar(tuple(a), tuple(b), texture, rotation=(axis, angle, tuple(origin)) if angle else None, **options))
    return result


def shaft(material, low=0, high=16):
    """The common axle, four pixels thick, with ridges or bands that make its turning visible."""
    if material == "wood":
        result = [bar((6, low, 6), (10, high, 10), "wood")]
        for y in (low + 1, high - 2.5):
            result.append(bar((5.7, y, 5.7), (10.3, y + 1.5, 10.3), "band"))
        return result
    return [bar((6.2, low, 6.2), (9.8, high, 9.8), "steel"), bar((5.6, low + 0.01, 7.2), (10.4, high - 0.01, 8.8), "dark"),
            bar((7.2, low + 0.02, 5.6), (8.8, high - 0.02, 10.4), "dark")]


# Tip and root radius in pixels. Tips stay inside the 48 pixels that a single model may measure.
GEARS = {"small": (8, 8.9, 6.2), "medium": (16, 16.4, 13.8), "large": (24, 24.0, 21.6)}


def gear(material, size):
    """A cogwheel with separate teeth, a rim, spokes and a hub. A tooth always points along the south side."""
    teeth, tip, root = GEARS[size]
    wood = material == "wood"
    body, trim = ("planks", "band") if wood else ("steel", "brass")
    result = shaft(material)
    result += around(teeth, (6.6, 5.6, 7.9 + root - 0.4), (9.4, 10.4, 8 + tip), "wood" if wood else "steel", skip=("north",))
    if size == "small":
        result += disc(root, 5, 11, body)
        result += disc(4.2, 4.2, 11.8, trim)
    else:
        rim = 3.2 if size == "medium" else 4
        result += ring(root - rim, root, 5, 11, body, sides=16 if size == "large" else 12)
        result += disc(4.6, 4.4, 11.6, trim)
        spokes = 6 if size == "large" else 4
        result += around(spokes, (6.8, 5.8, 8 + 4), (9.2, 10.2, 8 + root - rim + 0.3), "wood" if wood else "dark",
                         skip=("north", "south"), offset=30 if size == "large" else 45)
    return result


COMMON = {"wood": "beam_timber", "planks": "planks", "band": "beam_carbon", "steel": "steel_beam", "dark": "beam_carbon",
          "brass": "beam_brass", "copper": "beam_copper", "cloth": "cloth", "winding": "winding", "wire": "wire",
          "frame": "steel_casing_frame", "panel": "steel_casing_panel", "timber_frame": "timber_casing_frame",
          "timber_panel": "timber_casing_panel", "copper_frame": "copper_casing_frame", "brass_frame": "brass_casing_frame",
          "bearing": "bearing_brass", "timber_bearing": "bearing_timber", "plate": "plate_steel", "copper_plate": "plate_copper",
          "brass_plate": "plate_brass", "black_plate": "plate_carbon", "red": "plate_red", "blue": "plate_blue",
          "green": "plate_green", "purple": "plate_purple", "fins": "fins_steel", "vent": "vent_steel", "dial": "dial_mid",
          "dial_low": "dial_low", "firebox": "firebox", "lamp_on": "lamp_red_on", "lamp_off": "lamp_red_off", "cell": "cell",
          "selector": "gear_selector", "hazard": "hazard_block", "stone": "grindstone", "brick": "firebrick",
          "crafting_top": "crafting_top", "brass_panel": "brass_casing_panel", "copper_panel": "copper_casing_panel",
          "slat": "slat", "glass": "tank_glass", "liquid_water": "liquid_water", "liquid_lava": "liquid_glow",
          "liquid_biofuel": "liquid_green", "liquid_lubricant": "liquid_yellow", "liquid_other": "liquid_zinc",
          "arrow_split": "arrow_split", "arrow_merge": "arrow_merge", "arrow_sort": "arrow_sort", "arrow_flow": "arrow_flow",
          "truss": "steel_beam", "duralumin": "duralumin_panel", "alloy": "beam_duralumin", "yellow": "beam_yellow",
          "wing": "wing_skin", "flap": "flap_skin", "canopy": "aircraft_window", "wheel": "wheel_side",
          **{name: name for name in ("airframe", "airframe_top", "instruments", "leather", "tyre", "turbine_front", "turbine_back", "blade", "cowling",
                                     "fuel_tank")}}


def build(elements, particle, display=None):
    """Collects the textures an element list uses and makes a complete model of it."""
    used = {face["texture"][1:] for element in elements for face in element["faces"].values()} | {particle}
    textures = {"particle": f"#{particle}", **{name: tex(COMMON[name]) for name in sorted(used)}}
    extra = {"display": display} if display else {}
    return model(textures, elements, **extra)


def small_display(scale):
    """Shrinks models that are larger than a block, so they fit into slots and hands."""
    hand = [round(scale * 0.62, 3)] * 3
    return {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [round(scale, 3)] * 3},
            "ground": {"translation": [0, 3, 0], "scale": [round(scale * 0.45, 3)] * 3},
            "fixed": {"scale": [round(scale * 0.8, 3)] * 3},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": hand},
            "firstperson_righthand": {"rotation": [0, 45, 0], "scale": hand},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": hand}}


def north(elements):
    """Turns axle parts, which point up, so that they come out of the north side of a housing."""
    faces = {"up": "north", "down": "south", "north": "down", "south": "up", "west": "west", "east": "east"}
    result = []
    for element in elements:
        (x0, y0, z0), (x1, y1, z1) = element["from"], element["to"]
        turned = {"from": [x0, z0, 16 - y1], "to": [x1, z1, 16 - y0],
                  "faces": {faces[name]: face for name, face in element["faces"].items()}}
        if "rotation" in element:
            old = element["rotation"]
            axis, sign = {"x": ("x", 1), "y": ("z", -1), "z": ("y", 1)}[old["axis"]]
            x, y, z = old["origin"]
            turned["rotation"] = {"origin": [x, z, 16 - y], "axis": axis, "angle": sign * old["angle"]}
        result.append(turned | {key: element[key] for key in ("light_emission", "shade") if key in element})
    return result


def crosswise(elements):
    """Turns axle parts so that they run from the west to the east side."""
    faces = {"up": "east", "down": "west", "west": "up", "east": "down", "north": "north", "south": "south"}
    result = []
    for element in elements:
        (x0, y0, z0), (x1, y1, z1) = element["from"], element["to"]
        turned = {"from": [y0, 16 - x1, z0], "to": [y1, 16 - x0, z1],
                  "faces": {faces[name]: face for name, face in element["faces"].items()}}
        if "rotation" in element:
            old = element["rotation"]
            axis, sign = {"x": ("y", -1), "y": ("x", 1), "z": ("z", 1)}[old["axis"]]
            x, y, z = old["origin"]
            turned["rotation"] = {"origin": [y, 16 - x, z], "axis": axis, "angle": sign * old["angle"]}
        result.append(turned | {key: element[key] for key in ("light_emission", "shade") if key in element})
    return result

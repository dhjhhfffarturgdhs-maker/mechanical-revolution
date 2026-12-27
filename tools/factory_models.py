"""Models of warehouses and assembly lines (Phase 12). Fronts look north."""
from machine_models import moved
from shapes import COMMON, bar, build, cylinder, face_uv

COMMON |= {name: name for name in ("parcel_top", "parcel_side", "curtain", "packer_out", "packer_in", "packer_side", "stock_screen", "stock_keys")}


def parcel():
    """Stands on the bottom of its block and looks south."""
    return [bar((3.2, 0, 3.2), (12.8, 6.6, 12.8), "parcel_side", uv=face_uv, skip=("up",)), bar((3.1, 6.5, 3.1), (12.9, 6.8, 12.9), "parcel_top", uv=face_uv)]


def moving_parts():
    return {"parcel": parcel()}


def packer(unpacks):
    """A tunnel at the height of a belt, with a floor of rollers and a rubber curtain. The storage stands behind the vent."""
    result = [bar((0, 0, 0), (16, 1.8, 16), "frame"), bar((0.6, 1.8, 0.6), (15.4, 6.8, 15.4), "plate"), bar((0, 6, 0), (16, 7.2, 16), "frame"),
              bar((3, 2.6, 0.2), (13, 5.4, 0.8), "vent", uv=face_uv)]
    for x in (0.4, 13.4):
        result.append(bar((x, 7.2, 0.4), (x + 2.2, 15, 15.6), "packer_side", uv=face_uv))
    result += [bar((2.6, 7.2, 13), (13.4, 15, 15.6), "plate"), bar((3, 3, 15.4), (13, 13, 15.8), "brass"), bar((4, 4, 15.7), (12, 12, 16), "vent", uv=face_uv, skip=("north",))]
    for z in (0.6, 3.2, 5.8, 8.4, 11):
        result += cylinder(0.7, 2.6, 13.4, "steel", axis="x", centre=(7.3, z + 0.7), sides=4)
    # The rim of the opening and the curtain behind it.
    result += [bar((2, 14.4, 0), (14, 15.2, 1), "brass"), bar((2, 7.2, 0), (2.9, 14.4, 1), "brass"), bar((13.1, 7.2, 0), (14, 14.4, 1), "brass")]
    for strip in range(5):
        x = 3 + strip * 2.02
        result.append(bar((x, 11 + 0.5 * (strip % 2), 1.2), (x + 1.86, 14.8, 1.6), "curtain"))
    result += [bar((0, 15, 0), (16, 15.6, 16), "frame"), bar((1.8, 15.6, 1.8), (14.2, 16, 14.2), "packer_in" if unpacks else "packer_out", uv=face_uv)]
    for x in (0, 14.4):
        for z in (0, 14.4):
            result.append(bar((x, 7.2, z), (x + 1.6, 16, z + 1.6), "brass"))
    return result


def stock_terminal(on):
    """A desk with keys, a printer and a large screen."""
    lamp = "lamp_on" if on else "lamp_off"
    return [bar((1, 0, 1), (15, 1.8, 15), "frame"), bar((3, 1.8, 3), (13, 6, 13), "plate", uv=face_uv), bar((4, 2.6, 2.6), (12, 5.4, 3), "vent", uv=face_uv),
            bar((0, 6, 0), (16, 8, 16), "frame"), bar((0.6, 8, 0.6), (15.4, 8.4, 15.4), "black_plate"), bar((3.6, 8.4, 1.6), (11.4, 9, 7), "stock_keys", uv=face_uv),
            bar((1, 8.4, 9.4), (15, 16, 14), "brass_frame"), bar((1.8, 9, 9), (14.2, 15.4, 9.4), "stock_screen", uv=face_uv, emission=9),
            bar((2.6, 9.6, 14), (13.4, 15, 14.6), "vent", uv=face_uv),
            bar((0.9, 8.4, 2), (3, 10, 6), "plate"), bar((1.2, 9.4, 3.4), (2.7, 12, 3.6), "cloth"),
            bar((12.4, 8.4, 2.4), (14.6, 9, 5), "dark"), bar((12.8, 9, 2.8), (14.2, 10, 4.6), lamp, uv=face_uv, emission=10 if on else 0)]


ITEM_MODELS = {"packer": "packer_item", "stock_terminal": "stock_terminal_off"}
# Items that show a model instead of a flat picture, with its place in slots and hands.
SOLID_ITEMS = {"parcel": ("moving/parcel", {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 3.9, 0], "scale": [0.98, 0.98, 0.98]},
    "ground": {"translation": [0, 3, 0], "scale": [0.6, 0.6, 0.6]},
    "fixed": {"translation": [0, 3.8, 0], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 4, 2], "scale": [0.6, 0.6, 0.6]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 3, 0], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 3, 0], "scale": [0.6, 0.6, 0.6]}})}


def block_models():
    result = {"moving/parcel": build(parcel(), "parcel_side"), "packer": build(packer(False), "frame"), "packer_unpacking": build(packer(True), "frame")}
    result |= {"packer_item": build(packer(False) + moved(parcel(), 0, 8.1, -8), "frame",
                                    {"gui": {"rotation": [30, 225, 0], "translation": [-1.4, -0.4, 0], "scale": [0.52, 0.52, 0.52]}}),
               "stock_terminal_off": build(stock_terminal(False), "frame"), "stock_terminal_on": build(stock_terminal(True), "frame")}
    return result


def block_state(name, states):
    if name == "packer":
        return states.facing_state({"unpacking=false": "packer", "unpacking=true": "packer_unpacking"})
    if name == "stock_terminal":
        return states.horizontal_state({"lit=false": "stock_terminal_off", "lit=true": "stock_terminal_on"})
    return None

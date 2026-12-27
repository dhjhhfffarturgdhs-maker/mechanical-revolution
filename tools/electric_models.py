"""Models of solar panels, insulators, lamps and electric machines (Phase 13). Fronts look north, lamps and insulators up."""
import factory_models
from extras_models import display_board
from shapes import COMMON, around, bar, build, crosswise, cylinder, disc, face_uv, small_display

COMMON |= {name: name for name in ("solar_cells", "solar_edge", "ceramic", "electric_bulb_on", "electric_bulb_off", "lens", "heater_on", "heater_off", "bolt_plate",
                                   "dark_screen", "signal_on", "signal_off", "camera_shell", "test_picture")}
LIGHTS = 4


def sockets(start, end, low=6.5):
    """Ends of cables on all four sides of a housing that does not reach the edge of its block."""
    high = low + 3
    return [bar((6.5, low, 0), (9.5, high, start), "wire"), bar((6.5, low, end), (9.5, high, 16), "wire"), bar((0, low, 6.5), (start, high, 9.5), "wire"),
            bar((end, low, 6.5), (16, high, 9.5), "wire")]


def accumulator(charge):
    """A box of cells with two poles. Four lamps on every side show its charge."""
    result = [bar((1, 0, 1), (15, 2, 15), "frame"), bar((1.6, 2, 1.6), (14.4, 12.6, 14.4), "cell", uv=face_uv), bar((1, 12.4, 1), (15, 13.8, 15), "black_plate")]
    for index in range(LIGHTS):
        lit = index < charge
        texture, x = "signal_on" if lit else "signal_off", 3.5 + 2.4 * index
        options = {"uv": face_uv, "emission": 11 if lit else 0}
        result += [bar((14.2 - x, 10.4, 1.3), (16 - x, 11.6, 1.6), texture, skip=("south",), **options), bar((x, 10.4, 14.4), (x + 1.8, 11.6, 14.7), texture, skip=("north",), **options),
                   bar((1.3, 10.4, x), (1.6, 11.6, x + 1.8), texture, skip=("east",), **options), bar((14.4, 10.4, 14.2 - x), (14.7, 11.6, 16 - x), texture, skip=("west",), **options)]
    result += cylinder(1.6, 13.8, 16, "copper", axis="y", centre=(4.4, 8)) + cylinder(1.6, 13.8, 16, "steel", axis="y", centre=(11.6, 8))
    return result + sockets(1.6, 14.4)


def solar_panel():
    """Flat cells on four feet. Panels side by side form one surface."""
    result = [bar((0, 6.5, 0), (16, 9.4, 16), "solar_edge", skip=("up",), cull=True), bar((0, 9.3, 0), (16, 9.5, 16), "solar_cells", uv=face_uv, skip=("down", "north", "south", "west", "east")),
              bar((5, 3.4, 5), (11, 6.5, 11), "black_plate", uv=face_uv), bar((6.5, 0, 6.5), (9.5, 3.4, 9.5), "wire")]
    for x in (0.8, 13.4):
        for z in (0.8, 13.4):
            result += [bar((x, 0.8, z), (x + 1.8, 6.5, z + 1.8), "steel"), bar((x - 0.4, 0, z - 0.4), (x + 2.2, 0.8, z + 2.2), "dark")]
    return result


def solar_tracker():
    """The post that carries the large panel, with a motor at its foot."""
    result = [bar((1.6, 0, 1.6), (14.4, 1.6, 14.4), "frame"), bar((3.4, 1.6, 3.4), (12.6, 11, 12.6), "bolt_plate", uv=face_uv), bar((2.8, 10.4, 2.8), (13.2, 12, 13.2), "brass_frame")]
    result += cylinder(1.9, 12, 20, "steel", axis="y") + cylinder(2.6, 14.6, 15.8, "brass", axis="y")
    result += [bar((5.6, 19, 5), (10.4, 21, 11), "plate")]
    for z in (4.6, 10):
        result.append(bar((6.2, 20, z), (9.8, 23.6, z + 1.4), "plate"))
    return result + sockets(3.4, 12.6)


def solar_wing():
    """Six large cells on a frame. It turns around the line through the middle of its block from north to south."""
    west, north, wide, deep = -7, -15, 15, 46 / 3
    result = [bar((west, 9.4, north), (west + 30, 10.8, north + 46), "solar_edge", skip=("up",))]
    for column in range(2):
        for row in range(3):
            x, z = west + column * wide, north + row * deep
            result.append(bar((round(x, 3), 10.7, round(z, 3)), (round(x + wide, 3), 10.9, round(z + deep, 3)), "solar_cells", uv=face_uv,
                              skip=("down", "north", "south", "west", "east")))
    result += cylinder(1.1, -13.4, 29.4, "steel", axis="z", centre=(8, 8), sides=6)
    for z in (-11, 0.4, 14.2, 25.6):
        result += [bar((-5, 8.4, z), (21, 9.4, z + 1.4), "steel"), bar((6.4, 7, z - 0.2), (9.6, 9, z + 1.6), "dark")]
    return result


def wire():
    """One block of thin wire towards the south."""
    return [bar((7.5, 7.5, 0), (8.5, 8.5, 16), "dark", skip=("north", "south"))]


def camera_head():
    """Turns around the middle of its block and looks south."""
    result = [bar((5.3, 5.9, 3.6), (10.7, 10.3, 12.4), "camera_shell", uv=face_uv), bar((4.8, 10.3, 3.2), (11.2, 10.9, 14.2), "plate"),
              bar((7, 7, 2.6), (9, 9, 3.6), "wire")]
    result += cylinder(2.1, 12.4, 13.5, "dark", axis="z", centre=(8, 8), sides=8)
    return result + [bar((6.7, 6.7, 13.4), (9.3, 9.3, 13.7), "lens", uv=face_uv), bar((9.3, 9.3, 12.3), (10.2, 10.1, 12.7), "signal_on", uv=face_uv, emission=8)]


def turned_round(elements):
    """Half a turn around the vertical axis, so that something that looks south looks north."""
    faces = {"north": "south", "south": "north", "west": "east", "east": "west", "up": "up", "down": "down"}
    result = []
    for element in elements:
        (x0, y0, z0), (x1, y1, z1) = element["from"], element["to"]
        turned = element | {"from": [16 - x1, y0, 16 - z1], "to": [16 - x0, y1, 16 - z0], "faces": {faces[side]: face for side, face in element["faces"].items()}}
        if "rotation" in element:
            old = element["rotation"]
            x, y, z = old["origin"]
            turned["rotation"] = old | {"origin": [16 - x, y, 16 - z], "angle": old["angle"] if old["axis"] == "y" else -old["angle"]}
        result.append(turned)
    return result


def moving_parts():
    return {"solar_wing": solar_wing(), "wire": wire(), "camera_head": camera_head()}


def camera_foot(state):
    """The bracket with a ball on which the head turns. Its lamp shows whether the camera works or raises the alarm."""
    lamp = {"off": "signal_off", "on": "signal_on", "alarm": "lamp_on"}[state]
    result = [bar((4.4, 0, 4.4), (11.6, 1.4, 11.6), "frame"), bar((6.5, 0, 6.5), (9.5, 1.8, 9.5), "wire")]
    result += cylinder(1.3, 1.4, 7.4, "steel", axis="y", sides=6) + [bar((6.5, 6.6, 6.5), (9.5, 9.6, 9.5), "dark")]
    return result + [bar((5, 1.4, 5), (6.6, 1.9, 6.6), lamp, uv=face_uv, emission=0 if state == "off" else 11)]


def monitor(on):
    """A flat screen in the back half of its block. The renderer lays the picture of a camera over it."""
    result = [bar((0, 0, 8.6), (16, 16, 14.4), "black_plate"), bar((1, 1, 8.3), (15, 15, 8.7), "test_picture" if on else "dark_screen", uv=face_uv, emission=9 if on else 0)]
    for a, b in (((0, 0, 8), (16, 1.1, 8.8)), ((0, 14.9, 8), (16, 16, 8.8)), ((0, 1.1, 8), (1.1, 14.9, 8.8)), ((14.9, 1.1, 8), (16, 14.9, 8.8))):
        result.append(bar(a, b, "plate"))
    return result + [bar((2, 2, 14.4), (14, 14, 15.4), "vent", uv=face_uv), bar((6.5, 6.5, 15.2), (9.5, 9.5, 16), "wire")]


def insulator():
    """Three porcelain plates on a pin, with a metal head for the wires."""
    result = [bar((5, 0, 5), (11, 1.2, 11), "frame"), bar((6.5, 0, 6.5), (9.5, 1.6, 9.5), "wire")] + cylinder(1.3, 1.2, 11, "steel", axis="y", sides=6)
    for radius, low in ((3.1, 1.8), (2.7, 4.7), (2.3, 7.4)):
        result += disc(radius, low, low + 1.5, "ceramic") + disc(radius - 0.9, low + 1.5, low + 2.4, "ceramic")
    return result + disc(1.7, 10.4, 11.8, "brass", sides=6) + [bar((7.4, 11.8, 6.4), (8.6, 13, 9.6), "steel")]


def electric_lamp(lit, automatic):
    """A frosted glass on a flat foot."""
    glass = "electric_bulb_on" if lit else "electric_bulb_off"
    look = {"uv": face_uv, "emission": 15 if lit else 0, "shade": False if lit else None}
    result = [bar((3, 0, 3), (13, 1.4, 13), "steel"), bar((3.6, 1.4, 3.6), (12.4, 2.4, 12.4), "brass"), bar((4.2, 2.4, 4.2), (11.8, 5.6, 11.8), glass, **look),
              bar((5, 5.6, 5), (11, 6.8, 11), glass, **look), bar((6.5, 0, 6.5), (9.5, 0.6, 9.5), "wire")]
    for a, b in (((3.6, 5, 7.5), (12.4, 5.9, 8.5)), ((7.5, 5.01, 3.6), (8.5, 5.89, 12.4))):
        result.append(bar(a, b, "steel"))
    if automatic:
        result += [bar((10.9, 1.4, 10.9), (12.9, 3.6, 12.9), "dark"), bar((11.1, 3.6, 11.1), (12.7, 3.9, 12.7), "lens", uv=face_uv)]
    return result


def electric_furnace(lit):
    """A steel box with glowing wires behind a grate and cooling fins on top."""
    result = [bar((0, 0, 0), (16, 2.4, 16), "frame"), bar((1, 2.4, 3), (15, 13, 15), "bolt_plate", uv=face_uv), bar((0, 12.6, 0), (16, 14.4, 16), "frame"),
              bar((2.6, 3.6, 2.4), (13.4, 11.4, 3.2), "heater_on" if lit else "heater_off", uv=face_uv, emission=14 if lit else 0)]
    for a, b in (((1, 2.4, 1), (2.6, 12.6, 3)), ((13.4, 2.4, 1), (15, 12.6, 3)), ((2.6, 11.4, 1), (13.4, 12.6, 3)), ((2.6, 2.4, 1), (13.4, 3.6, 3))):
        result.append(bar(a, b, "plate"))
    for x in (4.6, 7.5, 10.4):
        result.append(bar((x, 3.4, 0.8), (x + 1, 11.6, 1.6), "dark"))
    for x in range(5):
        result.append(bar((2.2 + 2.5 * x, 14.4, 2), (3.4 + 2.5 * x, 16, 14), "steel"))
    result += [bar((6, 11.7, 0.6), (10, 12.5, 1), "lamp_on" if lit else "lamp_off", uv=face_uv, emission=10 if lit else 0)]
    return result + sockets(1, 15)[1:]


def dark(elements, screens):
    """The same model without electricity: its screens are black and nothing shines."""
    result = []
    for element in elements:
        faces = {side: face | ({"texture": "#dark_screen"} if face["texture"][1:] in screens else {}) for side, face in element["faces"].items()}
        shown = {key: value for key, value in element.items() if key != "light_emission"} if any(face["texture"] == "#dark_screen" for face in faces.values()) else element
        result.append(shown | {"faces": faces})
    return result


def packer(unpacks, running):
    """The packer of the warehouse with a lamp above its tunnel."""
    return factory_models.packer(unpacks) + [bar((6.4, 14.5, -0.25), (9.6, 15.1, 0.1), "signal_on" if running else "signal_off", uv=face_uv, emission=11 if running else 0)]


ITEM_MODELS = {"accumulator": "accumulator_4", "solar_tracker": "solar_tracker_item", "electric_lamp": "electric_lamp_off", "electric_furnace": "electric_furnace_off", "camera": "camera_item", "monitor": "monitor_on",
               "display_board": "display_board_on"}


def block_models():
    result = {f"accumulator_{charge}": build(accumulator(charge), "cell") for charge in range(LIGHTS + 1)}
    result |= {"solar_panel": build(solar_panel(), "solar_edge"), "solar_tracker": build(solar_tracker(), "plate"), "insulator": build(insulator(), "ceramic"),
               "moving/solar_wing": build(solar_wing(), "solar_edge", small_display(0.36)), "moving/wire": build(wire(), "dark")}
    raised = [element | {"from": [element["from"][0], element["from"][1] + 14, element["from"][2]], "to": [element["to"][0], element["to"][1] + 14, element["to"][2]]}
              | ({"rotation": element["rotation"] | {"origin": [element["rotation"]["origin"][0], element["rotation"]["origin"][1] + 14, element["rotation"]["origin"][2]]}}
                 if "rotation" in element else {}) for element in solar_wing()]
    result["solar_tracker_item"] = build(solar_tracker() + raised, "plate", small_display(0.34) | {"gui": {"rotation": [30, 225, 0], "translation": [0, -2.6, 0], "scale": [0.27, 0.27, 0.27]}})
    for lit in (False, True):
        state = "on" if lit else "off"
        result[f"electric_furnace_{state}"] = build(electric_furnace(lit), "bolt_plate")
        result[f"electric_lamp_{state}"] = build(electric_lamp(lit, False), "steel")
        result[f"electric_lamp_{state}_automatic"] = build(electric_lamp(lit, True), "steel")
        for name, unpacks in (("packer", False), ("packer_unpacking", True)):
            result[f"{name}_{state}"] = build(packer(unpacks, lit), "frame")
    result |= {"display_board_on": build(display_board(), "brass"), "display_board_off": build(dark(display_board(), ("screen",)), "brass"),
               "monitor_on": build(monitor(True), "black_plate"), "monitor_off": build(monitor(False), "black_plate"),
               "moving/camera_head": build(camera_head(), "camera_shell"), **{f"camera_{state}": build(camera_foot(state), "frame") for state in ("off", "on", "alarm")},
               "camera_item": build(camera_foot("on") + turned_round(camera_head()), "camera_shell", {"gui": {"rotation": [30, 225, 0], "translation": [-0.6, 1, 0], "scale": [0.92, 0.92, 0.92]}}),
               "stock_terminal_dead": build(dark(factory_models.stock_terminal(False), ("stock_screen",)), "frame")}
    return result


def block_state(name, states):
    if name == "accumulator":
        return states.facing_state({f"charge={charge}": f"accumulator_{charge}" for charge in range(LIGHTS + 1)})
    if name == "electric_furnace":
        return states.facing_state({"lit=false": "electric_furnace_off", "lit=true": "electric_furnace_on"})
    if name == "insulator":
        return states.upright_state({"": "insulator"})
    if name == "electric_lamp":
        return states.upright_state({f"automatic={automatic},lit={lit}": f"electric_lamp_{'on' if lit == 'true' else 'off'}{'_automatic' if automatic == 'true' else ''}"
                                     for automatic in ("false", "true") for lit in ("false", "true")})
    if name == "camera":
        return states.upright_state({"running=false": "camera_off", "powered=false,running=true": "camera_on", "powered=true,running=true": "camera_alarm"})
    if name == "monitor":
        return states.horizontal_state({"running=false": "monitor_off", "running=true": "monitor_on"})
    if name == "display_board":
        return states.horizontal_state({"running=false": "display_board_off", "running=true": "display_board_on"})
    if name == "packer":
        return states.facing_state({f"running={running},unpacking={unpacking}": f"packer{'_unpacking' if unpacking == 'true' else ''}_{'on' if running == 'true' else 'off'}"
                                    for running in ("false", "true") for unpacking in ("false", "true")})
    if name == "stock_terminal":
        return states.horizontal_state({"running=false": "stock_terminal_dead", "lit=false,running=true": "stock_terminal_off", "lit=true,running=true": "stock_terminal_on"})
    return None

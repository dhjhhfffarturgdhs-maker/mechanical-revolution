"""Models of conveyors, automation and pipes (Phase 4). Belts run north in the housing models."""
from content import NAMESPACE
from kinetic_models import flange, shell
from machine_models import moved
from shapes import around, bar, build, crosswise, cylinder, disc, face_uv, north, ring, shaft


def moving_parts():
    parts = {
        "belt_roller": disc(3, 2.2, 13.8, "dark") + disc(1.7, 0, 16, "steel"),
        "slat": [bar((2.2, 6.7, 6.3), (13.8, 8, 9.7), "slat")],
        "arm_base": disc(5.4, 8, 9.6, "brass", sides=12) + [bar((4.6, 9.6, 6), (6.2, 15, 10), "frame"), bar((9.8, 9.6, 6), (11.4, 15, 10), "frame")]
        + crosswise(disc(1.8, 4, 12, "steel")) ,
        "arm_beam": [bar((6.6, 8, 6.8), (9.4, 32, 9.2), "steel"), bar((6.2, 10, 7.4), (9.8, 30, 8.6), "brass")]
        + crosswise(disc(2, 5.6, 10.4, "dark")),
        "arm_claw": crosswise(disc(1.8, 5.8, 10.2, "brass")) + [bar((6.8, 5.4, 6.8), (9.2, 8, 9.2), "steel")]
        + around(3, (7.3, 2.2, 10), (8.7, 5.8, 11.2), "dark"),
    }
    # Moved to the height of the shoulder, where the beams start.
    parts["arm_base"][-4:] = moved(parts["arm_base"][-4:], 0, 4.8, 0)
    for name in ("water", "lava", "biofuel", "lubricant", "other"):
        parts[f"liquid_{name}"] = [bar((0, 0, 0), (16, 16, 16), f"liquid_{name}", uv=face_uv, emission=12 if name == "lava" else 0)]
    return parts


def rails(east=True, west=True, south=False):
    result = [bar((1, 0, 1), (15, 2, 15), "plate"), bar((2, 2, 0.02), (14, 5.6, 15.98), "dark")]
    if west:
        result.append(bar((0, 0, 0), (2, 9, 16), "frame"))
    if east:
        result.append(bar((14, 0, 0), (16, 9, 16), "frame"))
    if south:
        result.append(bar((2, 0, 14), (14, 9, 16), "frame"))
    return result


def slope(up):
    """``up`` is 1 when the north end is the higher one."""
    middle = (8, 16, 8)
    result = [bar((x, 10.6, -3.3), (x + 2, 17, 19.3), "frame", rotation=("x", 45 * up, middle)) for x in (0, 14)]
    result.append(bar((2, 11, -3.2), (14, 13.6, 19.2), "dark", rotation=("x", 45 * up, middle)))
    high, low = ((0, 5), (5, 10)) if up > 0 else ((11, 16), (6, 11))
    result += [bar((1, 0, high[0]), (15, 13, high[1]), "plate"), bar((1, 0, low[0]), (15, 7, low[1]), "plate"),
               bar((0, 0, 0), (16, 2, 16), "frame")]
    return result


def shaft_piece(up):
    colour = "green" if up else "red"
    result = []
    for x in (0, 14):
        for z in (0, 14):
            result.append(bar((x, 0, z), (x + 2, 16, z + 2), "frame"))
    result += [bar((0.4, 0, 2), (1.4, 16, 14), "plate", uv=face_uv), bar((14.6, 0, 2), (15.6, 16, 14), "plate", uv=face_uv),
               bar((2, 0, 14.4), (14, 16, 15.4), "vent", uv=face_uv)]
    for y in (0, 14.6):
        result.append(bar((2, y, 0.3), (14, y + 1.4, 1.5), "frame"))
    y = 11 if up else 2.6
    return result + [bar((0.3, y, -0.3), (1.7, y + 2.6, 0.3), colour), bar((14.3, y, -0.3), (15.7, y + 2.6, 0.3), colour)]


def junction(plate):
    result = rails(False, False)
    for x in (0, 13):
        for z in (0, 13):
            result.append(bar((x, 0, z), (x + 3, 13, z + 3), "frame"))
    result += [bar((0, 13, 0), (16, 15, 16), "frame"), bar((1, 15, 1), (15, 16, 15), plate, uv=face_uv)]
    for a, b in (((3, 11.4, 0.5), (13, 13, 1.5)), ((3, 11.4, 14.5), (13, 13, 15.5)), ((0.5, 11.4, 3), (1.5, 13, 13)), ((14.5, 11.4, 3), (15.5, 13, 13))):
        result.append(bar(a, b, "slat"))
    return result


def funnel(texture, collecting=False):
    """Wide at the back and narrow at the front; the collector is the other way round."""
    steps = [((1, 1, 11), (15, 15, 16)), ((2.4, 2.4, 5), (13.6, 13.6, 11)), ((4, 4, 0), (12, 12, 5))]
    result = [bar(a, b, texture, uv=face_uv) for a, b in steps] if not collecting else []
    if collecting:
        for a, b in (((0, 0, 0), (16, 3, 4)), ((0, 13, 0), (16, 16, 4)), ((0, 3, 0), (3, 13, 4)), ((13, 3, 0), (16, 13, 4))):
            result.append(bar(a, b, texture))
        result += [bar((2, 2, 4), (14, 14, 11), "plate", uv=face_uv), bar((4, 4, 11), (12, 12, 16), "frame"),
                   bar((3, 7.4, 1.4), (13, 8.6, 2.4), "steel"), bar((7.4, 3, 1.4), (8.6, 13, 2.4), "steel")]
    else:
        result += [bar((0.4, 0.4, 14.4), (15.6, 15.6, 15.6), "frame"), bar((3.4, 3.4, 0.4), (12.6, 12.6, 1.6), "frame")]
    return result + [bar((1, 5, 5), (3, 11, 11), "bearing", uv=face_uv), bar((13, 5, 5), (15, 11, 11), "bearing", uv=face_uv)]


def crate():
    result = shell("timber_frame", "planks", 0, 16)
    return result + [bar((2.6, 2.6, 0.4), (13.4, 13.4, 1.6), "timber_panel", uv=face_uv), bar((2, 3.4, 0.2), (14, 5.8, 1), "band")]


def arm_foot():
    return [bar((0.6, 0, 0.6), (15.4, 2, 15.4), "frame"), bar((2, 2, 2), (14, 6.4, 14), "brass_panel", uv=face_uv),
            bar((1.4, 6, 1.4), (14.6, 7.6, 14.6), "brass"), flange_low("west"), flange_low("east")]


def flange_low(side):
    """A bearing that ends below the turntable of the arm."""
    x = (0, 1.4) if side == "west" else (14.6, 16)
    return bar((x[0], 3.4, 3.4), (x[1], 12.6, 12.6), "bearing", uv=face_uv)


def pipe_core(texture="frame", low=4.4):
    """A cage around a glass tube, so that the liquid inside can be seen."""
    high = 16 - low
    result = [bar((6.4, 6.4, 6.4), (9.6, 9.6, 9.6), "black_plate")]
    for a in (low, high - 1.6):
        for b in (low, high - 1.6):
            result += [bar((a, b, low), (a + 1.6, b + 1.6, high), texture), bar((a, low, b), (a + 1.6, high, b + 1.6), texture, skip=("up", "down")),
                       bar((low, a, b), (high, a + 1.6, b + 1.6), texture, skip=("west", "east"))]
    return result


def pipe_arm():
    """Leads north."""
    result = [bar((6.6, 6.6, 0), (9.4, 9.4, 6.4), "black_plate"), bar((4.8, 4.8, 0), (11.2, 11.2, 1.4), "frame")]
    for x in (5.4, 9.2):
        for y in (5.4, 9.2):
            result.append(bar((x, y, 1.4), (x + 1.4, y + 1.4, 4.4), "steel"))
    return result


def valve_core(is_open):
    result = pipe_core("copper") + [bar((7.2, 11.6, 7.2), (8.8, 14, 8.8), "steel")]
    turn = 0 if is_open else 45
    result += [bar((3.6, 14, 7.2), (12.4, 15.2, 8.8), "green" if is_open else "red", rotation=("y", turn, (8, 8, 8)) if turn else None),
               bar((7.2, 14.02, 3.6), (8.8, 15.18, 12.4), "green" if is_open else "red", rotation=("y", turn, (8, 8, 8)) if turn else None)]
    return result


def pump():
    result = [flange("north", "bearing"), flange("south", "bearing")]
    result += cylinder(6.4, 3, 13, "copper_plate", axis="x") + cylinder(6.9, 6.4, 9.6, "copper", axis="x")
    result += [bar((2, 0, 2), (14, 2, 14), "frame"), bar((4, 4, 1), (12, 12, 15), "copper"), bar((5, 14, 4.4), (11, 15.2, 11.6), "arrow_flow", uv=face_uv)]
    return result + [bar((0.6, 5, 5), (3, 11, 11), "bearing", uv=face_uv), bar((13, 5, 5), (15.4, 11, 11), "bearing", uv=face_uv)]


def fluid_tank():
    result = [bar((0, 0, 0), (16, 1, 16), "copper_frame", uv=face_uv), bar((0, 15, 0), (16, 16, 16), "copper_frame", uv=face_uv)]
    for x in (0, 14.6):
        for z in (0, 14.6):
            result.append(bar((x, 1, z), (x + 1.4, 15, z + 1.4), "copper"))
    for a, b in (((1.4, 1, 0.5), (14.6, 15, 0.9)), ((1.4, 1, 15.1), (14.6, 15, 15.5)), ((0.5, 1, 1.4), (0.9, 15, 14.6)), ((15.1, 1, 1.4), (15.5, 15, 14.6))):
        result.append(bar(a, b, "glass", uv=face_uv))
    return result


def drum():
    result = cylinder(6.8, 0.4, 15.6, "blue", axis="y") + cylinder(7.3, 0, 1.4, "band", axis="y") + cylinder(7.3, 14.6, 16, "band", axis="y")
    return result + cylinder(7.2, 5, 6, "band", axis="y") + cylinder(7.2, 10, 11, "band", axis="y") + cylinder(1.3, 15, 16.6, "brass", axis="y", centre=(5, 5))


def distributor():
    result = shell("copper_frame", "copper_plate", 3, 13)
    for part in (north, crosswise, lambda elements: elements):
        result += part([bar((5.6, 0, 5.6), (10.4, 3.4, 10.4), "brass"), bar((5.6, 12.6, 5.6), (10.4, 16, 10.4), "brass")])
    return result


CONVEYORS = {"straight": (rails, ()), "left": (lambda: rails(True, False, True) + [bar((0, 0, 0), (2, 9, 2), "frame")], ()),
             "right": (lambda: rails(False, True, True) + [bar((14, 0, 0), (16, 9, 2), "frame")], ()),
             "rising": (lambda: slope(1), ()), "falling": (lambda: slope(-1), ()), "lift": (lambda: shaft_piece(True), ()),
             "drop": (lambda: shaft_piece(False), ())}
PLAIN = {"splitter": (lambda: junction("arrow_split"), "frame"), "merger": (lambda: junction("arrow_merge"), "frame"),
         "sorter": (lambda: junction("arrow_sort"), "frame"), "loader": (lambda: funnel("brass_plate"), "brass_plate"),
         "unloader": (lambda: funnel("copper_plate"), "copper_plate"), "collector": (lambda: funnel("green", True), "green"),
         "crate": (crate, "planks"), "mechanical_arm": (arm_foot, "brass_panel"), "mechanical_pump": (pump, "copper_plate"),
         "fluid_tank": (fluid_tank, "copper_frame"), "drum": (drum, "blue"), "fluid_distributor": (distributor, "copper_plate")}
ITEM_MODELS = {name: f"{name}_item" for name in ("conveyor", "mechanical_arm", "mechanical_pump", "fluid_pipe", "valve", "fluid_filter",
                                                 "loader", "unloader", "collector")}


def block_models():
    parts = moving_parts()
    result = {f"moving/{name}": build(elements, next(iter(elements[0]["faces"].values()))["texture"][1:]) for name, elements in parts.items()}
    result |= {f"conveyor_{shape}": build(painter(), "frame") for shape, (painter, _) in CONVEYORS.items()}
    result |= {name: build(painter(), particle) for name, (painter, particle) in PLAIN.items()}
    result |= {"pipe_arm": build(pipe_arm(), "frame"), "fluid_pipe_core": build(pipe_core(), "frame"),
               "valve_core_open": build(valve_core(True), "copper"), "valve_core_closed": build(valve_core(False), "copper"),
               "fluid_filter_core": build(pipe_core("brass", 3.6), "brass")}

    through = pipe_arm() + north(north(pipe_arm()))
    slats = [element for step in range(4) for element in moved(parts["slat"], 0, 0, step * 4 - 6)]
    folded = crosswise([]) + moved(parts["arm_base"], 0, 0, 0) + moved(parts["arm_beam"], 0, 4.8, 0)[:2]
    axle = crosswise(shaft("steel"))
    result |= {"conveyor_item": build(rails() + slats + crosswise(parts["belt_roller"]), "frame"),
               "mechanical_arm_item": build(arm_foot() + [dict(e, to=[e["to"][0], min(28, e["to"][1]), e["to"][2]]) for e in folded] + axle, "brass_panel",
                                            {"gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.48, 0.48, 0.48]}}),
               "mechanical_pump_item": build(pump() + axle, "copper_plate"),
               "fluid_pipe_item": build(pipe_core() + through, "frame"), "valve_item": build(valve_core(True) + through, "copper"),
               "fluid_filter_item": build(pipe_core("brass", 3.6) + through, "brass"),
               "loader_item": build(funnel("brass_plate") + axle, "brass_plate"), "unloader_item": build(funnel("copper_plate") + axle, "copper_plate"),
               "collector_item": build(funnel("green", True) + axle, "green")}
    return result


def block_state(name, states):
    if name == "conveyor":
        return states.horizontal_state({f"shape={shape}": f"conveyor_{shape}" for shape in CONVEYORS})
    if name in ("splitter", "merger", "sorter", "crate"):
        return states.horizontal_state({"": name})
    if name in ("loader", "unloader", "collector", "mechanical_arm", "mechanical_pump"):
        return states.facing_state({"": name})
    if name in ("fluid_tank", "drum", "fluid_distributor"):
        return {"variants": {"": {"model": f"{NAMESPACE}:block/{name}"}}}
    if name == "fluid_pipe":
        return states.cable_state("pipe_arm", {"": "fluid_pipe_core"})
    if name == "valve":
        return states.cable_state("pipe_arm", {"open=true": "valve_core_open", "open=false": "valve_core_closed"})
    if name == "fluid_filter":
        return states.cable_state("pipe_arm", {"": "fluid_filter_core"})
    return None

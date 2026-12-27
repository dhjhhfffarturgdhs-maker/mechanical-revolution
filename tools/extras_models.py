"""Models of redstone devices, further logistics and driven wheels (Phase 9). Fronts look north."""
from aviation_models import back
from content import NAMESPACE
from machine_models import moved
from shapes import COMMON, bar, build, crosswise, cylinder, disc, face_uv, shaft

COMMON |= {name: name for name in ("relay_delay", "relay_clock", "latch_top", "lever_top", "radio_top", "screen")}


def own(name):
    return f"{NAMESPACE}:block/{name}"


def moving_parts():
    return {
        # Turns around the middle of the block and stands upright in its middle position.
        "smooth_handle": [bar((7.2, 8, 7.2), (8.8, 16.4, 8.8), "steel"), bar((6.4, 16, 6.4), (9.6, 18.6, 9.6), "red"), bar((6.9, 18.6, 6.9), (9.1, 19.2, 9.1), "red")]
        + crosswise(disc(1.4, 6.6, 9.4, "dark")),
        # Hinge in the middle of the block, the plate lies behind it.
        "catapult_arm": crosswise(disc(1.3, 1.2, 14.8, "brass")) + [bar((2, 7.4, -4.6), (14, 8.6, 7), "plate", uv=face_uv), bar((2, 8.6, -4.6), (3.2, 9.4, 7), "yellow"),
                                                                    bar((12.8, 8.6, -4.6), (14, 9.4, 7), "yellow"), bar((3.2, 8.6, 5.8), (12.8, 9.4, 7), "yellow"),
                                                                    bar((5, 6.4, -3), (6.2, 7.4, 7), "steel"), bar((9.8, 6.4, -3), (11, 7.4, 7), "steel")],
        "drive_wheel": cylinder(7.2, 5.2, 10.8, "tyre", axis="x", sides=16)
        + [bar((4.9, 2.4, 2.4), (11.1, 13.6, 13.6), "wheel", uv=face_uv, skip=("up", "down", "north", "south")), bar((4.2, 6.6, 6.6), (11.8, 9.4, 9.4), "steel")],
        "bogie_frame": bogie_frame(),
        # Rolls around the middle of the block; the renderer hangs it below the frame.
        "rail_wheels": cylinder(0.9, 1.6, 14.4, "steel", axis="x") + [part for x in (2.4, 11.6) for part in cylinder(5, x, x + 2, "dark", axis="x", sides=16)]
        + [part for x in (4.4, 10.8) for part in cylinder(5.7, x, x + 0.8, "steel", axis="x", sides=16)]
        + [bar((2.2, 5.4, 7.2), (13.8, 10.6, 8.8), "brass"), bar((2.2, 7.2, 5.4), (13.8, 8.8, 10.6), "brass")],
    }


def bogie_frame():
    """Two side beams with springs and axle boxes, joined by a cross beam that carries the pivot."""
    result = disc(3.4, 2, 12.4, "steel") + [bar((3, -8, 5.4), (13, -3, 10.6), "frame"), bar((5, -3, 5), (11, 2, 11), "dark")]
    for x in (0.2, 13.4):
        result += [bar((x, -8, -3), (x + 2.4, -4.6, 19), "frame"), bar((x + 0.2, -4.6, 5), (x + 2.2, -2, 11), "yellow")]
        for z in (0, 12):
            result += [bar((x - 0.1, -12.6, z), (x + 2.5, -7.4, z + 4), "plate", uv=face_uv), bar((x + 0.5, -7.4, z + 1), (x + 1.9, -4.4, z + 3), "copper")]
    return result


def bogie():
    """The floor plate of the car above the pivot."""
    return [bar((0, 12.4, 0), (16, 16, 16), "plate"), bar((0, 10.4, 0), (16, 12.4, 1.6), "frame"), bar((0, 10.4, 14.4), (16, 12.4, 16), "frame"),
            bar((0, 10.4, 1.6), (1.6, 12.4, 14.4), "frame"), bar((14.4, 10.4, 1.6), (16, 12.4, 14.4), "frame")]


def coupler():
    """Hook and buffers. They reach half a block beyond the front, where they meet those of the next car."""
    result = [bar((1, 3, 12.6), (15, 13, 16), "frame"), bar((6.2, 6.2, -5), (9.8, 9.8, 12.6), "steel"), bar((5.2, 4.8, -8), (10.8, 11.2, -5), "dark"),
              bar((7, 11.2, -7.4), (9, 12.6, -5.6), "red")]
    for x in (2.8, 13.2):
        result += cylinder(1, -6.6, 12.6, "steel", axis="z", centre=(x, 8)) + cylinder(1.8, 4, 11, "winding", axis="z", centre=(x, 8))
        result += cylinder(2.4, -8, -6.6, "plate", axis="z", centre=(x, 8))
    return result


def device(top):
    """The flat box all devices share, with their symbol on the lid."""
    return [bar((0, 0, 0), (16, 1.6, 16), "frame"), bar((1, 1.6, 1), (15, 4, 15), "plate", skip=("up",)),
            bar((1, 4, 1), (15, 4.4, 15), top, uv=face_uv)]


def lamp(on, x, z, wide=3.0):
    return [bar((x, 4.4, z), (x + wide, 5.2, z + 2), "lamp_on" if on else "lamp_off", uv=face_uv, emission=10 if on else 0)]


def output_lamp(on):
    return lamp(on, 2, 1.8) + lamp(on, 11, 1.8)


def input_lamp(on):
    return lamp(on, 2, 12.2) + lamp(on, 11, 12.2)


def antenna():
    result = [bar((10.6, 4.4, 10.6), (13.4, 6, 13.4), "brass"), bar((11.4, 6, 11.4), (12.6, 15.4, 12.6), "steel")]
    for y, size in ((8, 2.6), (10.4, 2.1), (12.8, 1.6)):
        result.append(bar((12 - size, y, 12 - size), (12 + size, y + 0.8, 12 + size), "copper"))
    return result + [bar((11, 15, 11), (13, 16, 13), "red")]


def dish():
    """A bowl that looks up to the front. Three plates of different size make its edge round."""
    tilt = ("x", -40, (12, 9, 11))
    result = [bar((10.6, 4.4, 10.6), (13.4, 6, 13.4), "brass"), bar((11.4, 6, 11.4), (12.6, 10, 12.6), "steel")]
    result += [bar((7.6, 9.4, 8), (16, 10.2, 14), "alloy", rotation=tilt), bar((8.6, 9.41, 6.8), (15, 10.19, 15.2), "alloy", rotation=tilt),
               bar((9.4, 9, 8.6), (14.2, 9.4, 13.4), "steel", rotation=tilt), bar((11.5, 10.2, 10.5), (12.5, 13.4, 11.5), "copper", rotation=tilt),
               bar((11, 13.2, 10), (13, 14.2, 12), "red", rotation=tilt)]
    return result


def display_board():
    result = [bar((1, 1, 13.2), (15, 15, 16), "screen", uv=face_uv)]
    for a, b in (((0, 0, 12.6), (16, 1.2, 16)), ((0, 14.8, 12.6), (16, 16, 16)), ((0, 1.2, 12.6), (1.2, 14.8, 16)), ((14.8, 1.2, 12.6), (16, 14.8, 16))):
        result.append(bar(a, b, "brass"))
    return result


def chute(closed):
    result = []
    for a, b in (((2, 0, 2), (14, 16, 3.2)), ((2, 0, 12.8), (14, 16, 14)), ((2, 0, 3.2), (3.2, 16, 12.8)), ((12.8, 0, 3.2), (14, 16, 12.8))):
        result.append(bar(a, b, "plate", uv=face_uv))
    for y in (0, 14.4):
        for a, b in (((1.6, y, 1.6), (14.4, y + 1.6, 2)), ((1.6, y, 14), (14.4, y + 1.6, 14.4)), ((1.6, y, 2), (2, y + 1.6, 14)), ((14, y, 2), (14.4, y + 1.6, 14))):
            result.append(bar(a, b, "copper"))
    # The flap and its axle. An open one hangs down beside the wall.
    result += [bar((1.2, 7.4, 7.4), (14.8, 8.6, 8.6), "dark")]
    if closed:
        result += [bar((3.2, 7.6, 3.2), (12.8, 8.4, 12.8), "red", uv=face_uv), bar((14.4, 7, 6), (15, 9, 10), "red")]
    else:
        result += [bar((3.2, 3.4, 7.6), (12.8, 8, 8.4), "steel", uv=face_uv), bar((14.4, 6, 7), (15, 10, 9), "green")]
    return result


def catapult():
    result = [bar((0, 0, 0), (16, 2.6, 16), "frame")]
    for x, bearing in ((0.6, 0), (13, 14.6)):
        result += [bar((x, 2.6, 3), (x + 2.4, 12, 13), "plate", uv=face_uv), bar((bearing, 3, 3), (bearing + 1.4, 13, 13), "bearing", uv=face_uv),
                   bar((x + 0.4, 2.6, 0.8), (x + 2, 15, 3.2), "frame")]
    # Two springs that pull at the plate, and the blocks on which it rests.
    result += cylinder(1.6, 3, 7.6, "winding", axis="x", centre=(6, 5)) + cylinder(1.6, 8.4, 13, "winding", axis="x", centre=(6, 5))
    result += [bar((3, 2.6, 12.8), (13, 13.2, 15.4), "timber_panel", uv=face_uv), bar((3.4, 7.2, 7.2), (12.6, 8.8, 8.8), "steel")]
    return result


def drive_wheel():
    """The arch above the tyre. The wheel itself moves."""
    return [bar((2.4, 15.2, 0.2), (13.6, 16, 15.8), "frame"), bar((2.4, 9.4, 0.2), (13.6, 15.2, 0.8), "plate"), bar((2.4, 9.4, 15.2), (13.6, 15.2, 15.8), "plate"),
            bar((2.4, 12.6, 0.8), (3, 15.2, 15.2), "plate"), bar((13, 12.6, 0.8), (13.6, 15.2, 15.2), "plate")]


STATIONS = {"stop": "cloth", "load": "green", "unload": "yellow"}
ITEM_MODELS = {name: f"{name}_item" for name in ("radio_link", "timer_relay", "toggle_latch", "smooth_lever", "catapult", "drive_wheel", "rail_bogie", "coupler")} | {"chute": "chute_open", "train_station": "station_stop_off"}


def block_models():
    parts = moving_parts()
    result = {f"moving/{name}": build(elements, next(iter(elements[0]["faces"].values()))["texture"][1:]) for name, elements in parts.items()}
    result |= {"relay_delay_body": build(device("relay_delay"), "frame"), "relay_clock_body": build(device("relay_clock"), "frame"),
               "latch_body": build(device("latch_top"), "frame"), "lever_body": build(device("lever_top"), "frame"),
               "radio_sender": build(device("radio_top") + antenna(), "frame"), "radio_receiver": build(device("radio_top") + dish(), "frame"),
               "radio_lamp_off": build(lamp(False, 2, 2, 4), "lamp_off"), "radio_lamp_on": build(lamp(True, 2, 2, 4), "lamp_on"),
               "lever_lamp_off": build(lamp(False, 2, 12), "lamp_off"), "lever_lamp_on": build(lamp(True, 2, 12), "lamp_on")}
    for state in ("off", "on"):
        result[f"output_lamp_{state}"] = build(output_lamp(state == "on"), f"lamp_{state}")
        result[f"input_lamp_{state}"] = build(input_lamp(state == "on"), f"lamp_{state}")
    result |= {"display_board": build(display_board(), "brass"), "chute_open": build(chute(False), "plate"), "chute_closed": build(chute(True), "plate"),
               "catapult": build(catapult(), "frame"), "drive_wheel": build(drive_wheel(), "frame")}
    result["steel_container"] = {"parent": "minecraft:block/orientable", "textures": {
        "front": own("container_front"), "side": own("container_side"), "top": own("container_top")}}

    result |= {"rail_bogie": build(bogie(), "frame"), "coupler": build(coupler(), "frame")}
    for mode, ramp in STATIONS.items():
        for state, top in (("off", "station_top"), ("on", "station_top_on")):
            result[f"station_{mode}_{state}"] = {"parent": "minecraft:block/cube_bottom_top", "textures": {
                "top": own(top), "bottom": own("plate_steel"), "side": own(f"station_{ramp}")}}

    lamps = output_lamp(False) + input_lamp(False)
    result |= {"radio_link_item": build(device("radio_top") + antenna() + lamp(False, 2, 2, 4), "frame"),
               "timer_relay_item": build(device("relay_delay") + lamps, "frame"), "toggle_latch_item": build(device("latch_top") + lamps, "frame"),
               "smooth_lever_item": build(device("lever_top") + lamp(False, 2, 12) + moved(parts["smooth_handle"], 0, -4.5, 0), "frame"),
               "catapult_item": build(catapult() + crosswise(shaft("steel")) + back(moved(parts["catapult_arm"], 0, 6.5, 6)), "frame"),
               "rail_bogie_item": build(bogie() + parts["bogie_frame"] + [part for z in (-6, 6) for part in moved(parts["rail_wheels"], 0, -18, z)], "frame",
                                        {"gui": {"rotation": [30, 225, 0], "translation": [0, 5, 0], "scale": [0.42, 0.42, 0.42]}}),
               "coupler_item": build(coupler(), "frame", {"gui": {"rotation": [30, 225, 0], "translation": [-2, -1, 0], "scale": [0.5, 0.5, 0.5]}}),
               "drive_wheel_item": build(drive_wheel() + moved(parts["drive_wheel"], 0, -0.8, 0), "frame")}
    return result


FRONTS = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
ANY_POWER = "|".join(str(step) for step in range(1, 16))


def layers(*conditions):
    """A body and lamps that are chosen independently. Every entry is a condition and the model it shows."""
    return {"multipart": [{"when": {"facing": front} | condition, "apply": {"model": own(name)} | ({"y": y} if y else {})}
                          for condition, name in conditions for front, y in FRONTS]}


def block_state(name, states):
    lamps = [({"lit": "false"}, "output_lamp_off"), ({"lit": "true"}, "output_lamp_on"), ({"powered": "false"}, "input_lamp_off"), ({"powered": "true"}, "input_lamp_on")]
    if name == "timer_relay":
        return layers(({"inverted": "false"}, "relay_delay_body"), ({"inverted": "true"}, "relay_clock_body"), *lamps)
    if name == "toggle_latch":
        return layers(({}, "latch_body"), *lamps)
    if name == "radio_link":
        return layers(({"inverted": "false"}, "radio_sender"), ({"inverted": "true"}, "radio_receiver"), ({"power": "0"}, "radio_lamp_off"),
                      ({"power": ANY_POWER}, "radio_lamp_on"))
    if name == "smooth_lever":
        return layers(({}, "lever_body"), ({"power": "0"}, "lever_lamp_off"), ({"power": ANY_POWER}, "lever_lamp_on"))
    if name in ("display_board", "steel_container", "drive_wheel", "rail_bogie", "coupler"):
        return states.horizontal_state({"": name})
    if name == "catapult":
        return states.facing_state({"": name})
    if name == "train_station":
        return {"variants": {f"lit={lit},mode={mode}": {"model": own(f"station_{mode}_{'on' if lit == 'true' else 'off'}")} for mode in STATIONS for lit in ("false", "true")}}
    if name == "chute":
        return {"variants": {"powered=false": {"model": own("chute_open")}, "powered=true": {"model": own("chute_closed")}}}
    return None

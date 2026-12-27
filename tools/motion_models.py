"""Models of bearings, actuators, winches and lift panels (Phase 5). Fronts look north, moving parts point up."""
from kinetic_models import flange, shell
from machine_models import moved, side_flanges
from shapes import around, bar, build, crosswise, cylinder, disc, face_uv, north, shaft


def moving_parts():
    return {
        "bearing_plate": disc(7, 14.2, 16, "steel", sides=12) + disc(4, 16, 16.6, "brass") + around(6, (7.2, 15.9, 12), (8.8, 16.5, 13.6), "dark"),
        # One block long from the middle of the block; the renderer stretches it.
        "piston_rod": [bar((6, 8, 6), (10, 24, 10), "steel"), bar((5.6, 8, 7.4), (10.4, 24, 8.6), "dark"), bar((7.4, 8, 5.6), (8.6, 24, 10.4), "dark")],
        "pusher": [bar((2, 14, 2), (14, 16, 14), "frame"), bar((4.6, 12.4, 4.6), (11.4, 14, 11.4), "brass")],
        "rope": [bar((7, 8, 7), (9, 24, 9), "wire"), bar((6.7, 8, 7.6), (9.3, 24, 8.4), "dark")],
        "hook": [bar((5, 13.6, 5), (11, 15, 11), "brass"), bar((6.4, 12, 6.4), (9.6, 16, 9.6), "steel")],
    }


def rotary_bearing():
    result = [flange("south"), bar((1, 1, 6), (15, 15, 14.8), "plate", uv=face_uv), bar((0.4, 0.4, 9), (15.6, 15.6, 11), "frame")]
    return result + cylinder(6.4, 1.9, 6, "dark", axis="z", sides=12)


def linear_actuator():
    result = [bar((2, 2, 1), (14, 14, 15.6), "plate", uv=face_uv), bar((1, 1, 1.4), (15, 15, 3.4), "hazard"), bar((1, 1, 12.6), (15, 15, 15), "frame")]
    return result + side_flanges()


def winch():
    result = [bar((1, 13, 1), (15, 16, 15), "frame"), bar((1, 0, 3), (3, 13, 13), "plate"), bar((13, 0, 3), (15, 13, 13), "plate")]
    result += cylinder(4.6, 3, 13, "wire", axis="x") + cylinder(5.6, 3, 4.2, "brass", axis="x") + cylinder(5.6, 11.8, 13, "brass", axis="x")
    return result + side_flanges()


def lift_caller(powered):
    result = shell("brass_frame", "brass_plate", 0, 16)
    for y, colour in ((9.4, "green"), (3.6, "red")):
        result.append(bar((5.6, y, -0.4), (10.4, y + 3, 1), colour))
    return result + [bar((6.8, 13.2, -0.2), (9.2, 14.6, 0.6), "lamp_on" if powered else "lamp_off", uv=face_uv, emission=10 if powered else 0)]


ITEM_MODELS = {name: f"{name}_item" for name in ("rotary_bearing", "linear_actuator", "winch")}


def block_models():
    parts = moving_parts()
    result = {f"moving/{name}": build(elements, "steel" if name != "pusher" else "frame") if name != "rope" else build(elements, "wire")
              for name, elements in parts.items()}
    axle = crosswise(shaft("steel"))
    result |= {"rotary_bearing": build(rotary_bearing(), "plate"), "linear_actuator": build(linear_actuator(), "plate"),
               "winch": build(winch(), "plate"), "lift_caller": build(lift_caller(False), "brass_frame"),
               "lift_caller_on": build(lift_caller(True), "brass_frame"),
               "rotary_bearing_item": build(rotary_bearing() + north(parts["bearing_plate"]), "plate"),
               "linear_actuator_item": build(linear_actuator() + north(parts["pusher"]) + axle, "plate"),
               "winch_item": build(winch() + axle + [bar((7, -4, 7), (9, 4, 9), "wire")] + moved([bar((5, 3, 5), (11, 4.4, 11), "brass")], 0, -8, 0), "plate")}
    return result


def block_state(name, states):
    if name == "lift_caller":
        return states.horizontal_state({"powered=false": "lift_caller", "powered=true": "lift_caller_on"})
    return states.facing_state({"": name}) if name in ITEM_MODELS else None

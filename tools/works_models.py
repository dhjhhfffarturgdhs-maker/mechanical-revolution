"""Models of the sequencer, the filling machine, the content sensor and the building machine (Phase 11). Fronts look north."""
from aviation_models import back
from extras_models import device, layers, output_lamp
from kinetic_models import flange
from machine_models import moved, side_flanges
from shapes import COMMON, around, bar, build, crosswise, cylinder, disc, face_uv, north, shaft

COMMON |= {name: name for name in ("program_panel", "drum_pins", "sensor_more", "sensor_less", "blueprint_panel")}

# Height and angle of the pins on the program drum, one ring for every step.
PINS = ((3.6, 10), (3.6, 200), (5.4, 60), (5.4, 150), (7.2, 100), (7.2, 260), (9, 30), (9, 310), (10.8, 130), (10.8, 230), (12.2, 80), (12.2, 340))


def program_drum():
    result = cylinder(4.4, 2.6, 13.4, "drum_pins", axis="y", sides=12) + disc(4.9, 2, 2.8, "dark", sides=12) + disc(4.9, 13.2, 14, "dark", sides=12)
    for height, angle in PINS:
        result += around(1, (7.4, height - 0.5, 12), (8.6, height + 0.5, 13.6), "steel", offset=angle)
    return result


def nozzle():
    """Hangs from the tank and dips into the container below."""
    return [bar((6.8, 10.4, 6.8), (9.2, 13, 9.2), "copper"), bar((7.4, 8.9, 7.4), (8.6, 10.4, 8.6), "steel")] + disc(2, 10.2, 11, "brass")


def builder_head():
    """Turns around the middle of the block and looks south."""
    result = [bar((4.4, 5.8, 3.4), (11.6, 11.2, 9.6), "yellow"), bar((5.2, 6.4, 0.8), (10.8, 10.6, 3.4), "dark"), bar((3.4, 7, 6.2), (12.6, 9.4, 8.6), "steel"),
              bar((6.6, 11.2, 5), (9.4, 12.4, 8), "red")]
    result += cylinder(1.9, 9.6, 17, "steel", axis="z", centre=(8, 8.4)) + cylinder(2.7, 14.6, 16.4, "brass", axis="z", centre=(8, 8.4))
    return result


def moving_parts():
    return {"program_drum": program_drum(), "nozzle": nozzle(), "builder_head": builder_head()}


def sequencer(on):
    """Two side walls with the drum between them. It shows through the gap at the top."""
    result = [flange("north"), flange("south"), bar((1, 1, 1.4), (15, 3, 14.6), "frame")]
    for x, panel in ((1, 0.4), (12.8, 14.8)):
        result += [bar((x, 3, 1.8), (x + 2.2, 13.6, 14.2), "plate", uv=face_uv), bar((panel, 3.6, 3), (panel + 0.8, 12.6, 13), "program_panel", uv=face_uv)]
    for z in (1.4, 12.4):
        result += [bar((3.2, 3, z), (12.8, 11, z + 2.2), "plate"), bar((1, 11, z), (15, 12.6, z + 2.2), "brass")]
    lamp = "lamp_on" if on else "lamp_off"
    return result + [bar((6.4, 12.6, 1.6), (9.6, 13.6, 3.4), "frame"), bar((6.9, 13.6, 1.7), (9.1, 14.6, 3.3), lamp, uv=face_uv, emission=10 if on else 0)]


def filler():
    result = [bar((0.6, 0, 0.6), (15.4, 2.2, 15.4), "frame"), bar((4, 2.2, 4), (12, 2.8, 12), "vent", uv=face_uv)]
    for x in (0.8, 12.6):
        result += [bar((x, 2.2, 4), (x + 2.6, 10.6, 12), "plate", uv=face_uv)]
    result += [bar((0.6, 10.4, 1.6), (15.4, 12, 14.4), "frame"), bar((6.2, 9.6, 1.8), (9.8, 10.4, 14.2), "copper")]
    result += cylinder(5.4, 12, 15.4, "copper_plate", axis="y", sides=12) + cylinder(5.8, 12.6, 13.4, "brass", axis="y", sides=12) + cylinder(2, 15.4, 16, "brass", axis="y")
    result += [bar((5.8, 12.2, 1.6), (10.2, 15.8, 2.8), "dial_low", uv=face_uv)]
    for x in (0.8, 13):
        result += [bar((x, 12, 6.8), (x + 2.2, 14.6, 9.2), "copper")]
    return result + side_flanges()


def content_sensor(top):
    """The lens at the back looks at the container."""
    return device(top) + [bar((4.6, 4.4, 11.6), (11.4, 9.4, 15.4), "brass"), bar((5.6, 5.2, 15.4), (10.4, 8.6, 15.95), "blue", uv=face_uv), bar((5.4, 9.4, 12.4), (10.6, 10.2, 14.6), "dark")]


def builder():
    result = [bar((0.6, 0, 0.6), (15.4, 2.4, 15.4), "frame"), bar((1.6, 2.4, 1.6), (14.4, 10.4, 14.4), "plate", uv=face_uv), bar((0.6, 10.2, 0.6), (15.4, 11.6, 15.4), "hazard"),
              bar((2.4, 2.8, 0.7), (13.6, 10, 1.7), "blueprint_panel", uv=face_uv)]
    result += disc(5.6, 11.6, 12.6, "steel", sides=12) + disc(3, 12.6, 13.4, "brass")
    return result + side_flanges()


ITEM_MODELS = {name: f"{name}_item" for name in ("sequencer", "filler", "content_sensor", "builder")}


def block_models():
    parts = moving_parts()
    result = {f"moving/{name}": build(elements, next(iter(elements[0]["faces"].values()))["texture"][1:]) for name, elements in parts.items()}
    result |= {"sequencer": build(sequencer(False), "frame"), "sequencer_on": build(sequencer(True), "frame"), "filler": build(filler(), "frame"),
               "sensor_more_body": build(content_sensor("sensor_more"), "frame"), "sensor_less_body": build(content_sensor("sensor_less"), "frame"),
               "builder": build(builder(), "frame")}
    end = north(shaft("steel", 8, 16))
    result |= {"sequencer_item": build(sequencer(False) + crosswise(parts["program_drum"]) + end, "frame"),
               "filler_item": build(filler() + parts["nozzle"], "frame"),
               "content_sensor_item": build(content_sensor("sensor_more") + output_lamp(False), "frame"),
               "builder_item": build(builder() + back(moved(parts["builder_head"], 0, 8, 0)), "frame",
                                     {"gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.52, 0.52, 0.52]}})}
    return result


def block_state(name, states):
    if name == "sequencer":
        return states.facing_state({"lit=false": "sequencer", "lit=true": "sequencer_on"})
    if name in ("filler", "builder"):
        return states.facing_state({"": name})
    if name == "content_sensor":
        return layers(({"inverted": "false"}, "sensor_more_body"), ({"inverted": "true"}, "sensor_less_body"), ({"lit": "false"}, "output_lamp_off"),
                      ({"lit": "true"}, "output_lamp_on"))
    return None

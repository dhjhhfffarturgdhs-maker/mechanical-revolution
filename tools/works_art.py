"""Textures of programs, plans and timetables (Phase 11). Uses the toolkit from pixelart.py."""
import math

from extras_art import board, track
from pixelart import Sprite


def program_panel():
    """Six lines with sliders, one for every step of the program."""
    sprite = Sprite("program_panel")
    sprite.grain(0, 0, 15, 15, "steel", (3, 3, 4, 3), run=5)
    sprite.bevel(0, 0, 15, 15, "steel", 5, 1)
    sprite.fill(2, 2, 13, 13, "carbon", 1)
    for line, place in enumerate((8, 5, 11, 7, 4, 10)):
        y = 3 + 2 * line - (line > 2) + (line > 2)
        if y > 13:
            continue
        for x in range(3, 13):
            sprite.set(x, y, "carbon", 4)
        sprite.set(place, y, "brass", 6)
        sprite.set(place + 1, y, "brass", 4)
        sprite.set(place, y + 1, "brass", 2)
    return sprite.image


def drum_pins():
    """Polished brass with fine grooves, the skin of the program drum."""
    sprite = Sprite("drum_pins")
    for y in range(16):
        shade = (5, 4, 3, 4)[y % 4]
        for x in range(16):
            sprite.set(x, y, "brass", shade - (sprite.random.random() < 0.08))
    return sprite.image


def gauge(name, level, less):
    """Lid of the content sensor: a container with its level and an arrow to the rule it follows."""
    sprite = board(name)
    track(sprite, [(7, y) for y in (1, 2)])
    for x, y in ((6, 2), (5, 3), (9, 2), (10, 3)):
        sprite.set(x, y, "copper", 4)
    sprite.fill(4, 5, 11, 13, "carbon", 0)
    sprite.fill(5, 5, 10, 12, "carbon", 2)
    for y in range(13 - level, 13):
        for x in range(5, 11):
            sprite.set(x, y, "blue", 5 if y == 13 - level else 3)
    # The mark on the wall shows the limit.
    for x in (3, 4, 11, 12):
        sprite.set(x, 9, "red", 5)
    tip = 7 if less else 11
    for x, y in ((13, tip), (13, 9)):
        sprite.set(x, y, "red", 3)
    return sprite.image


BLUE = "blue"
HOUSE = [*((x, 12) for x in range(3, 13)), *((3, y) for y in range(7, 12)), *((12, y) for y in range(7, 12)), (4, 6), (5, 5), (6, 4), (7, 3), (8, 3), (9, 4), (10, 5), (11, 6),
         (7, 9), (8, 9), (7, 10), (7, 11), (8, 10), (8, 11)]


def blueprint_panel():
    """White lines on blue paper behind glass."""
    sprite = Sprite("blueprint_panel")
    for y in range(16):
        for x in range(16):
            sprite.set(x, y, BLUE, 3 if x % 4 == 1 or y % 4 == 1 else 2)
    for x, y in HOUSE:
        sprite.set(x, y, "cloth", 6)
    sprite.bevel(0, 0, 15, 15, "steel", 5, 2)
    return sprite.image


BLOCKS = {"program_panel": program_panel, "drum_pins": drum_pins, "sensor_more": lambda: gauge("sensor_more", 6, False),
          "sensor_less": lambda: gauge("sensor_less", 2, True), "blueprint_panel": blueprint_panel}


# ------------------------------------------------------------------------------------------------------- items

def blueprint():
    """A blue sheet with a drawing. Its lower edge is rolled up."""
    sprite = Sprite("blueprint")
    sprite.fill(1, 1, 14, 12, BLUE, 1)
    sprite.fill(2, 2, 13, 11, BLUE, 3)
    for x in range(2, 14):
        for y in range(2, 12):
            if x % 4 == 2 or y % 4 == 3:
                sprite.set(x, y, BLUE, 4)
    for x, y in [*((x, 10) for x in range(4, 12)), *((4, y) for y in range(6, 10)), *((11, y) for y in range(6, 10)), (5, 5), (6, 4), (7, 3), (8, 3), (9, 4), (10, 5), (7, 8),
                 (8, 8), (7, 9), (8, 9)]:
        sprite.set(x, y, "cloth", 6)
    for x in range(1, 15):
        sprite.set(x, 12, BLUE, 6)
        sprite.set(x, 13, BLUE, 5)
        sprite.set(x, 14, BLUE, 2)
        sprite.set(x, 15, BLUE, 0)
    for y in range(12, 16):
        sprite.set(0, y, BLUE, 1)
        sprite.set(15, y, BLUE, 0)
    sprite.set(0, 13, BLUE, 4)
    return sprite.image


def timetable():
    """A clipboard with a small clock and four lines."""
    sprite = Sprite("timetable")
    sprite.fill(2, 1, 13, 15, "timber", 0)
    sprite.fill(3, 2, 12, 14, "timber", 3)
    sprite.fill(4, 3, 11, 13, "cloth", 6)
    for x in range(4, 12):
        sprite.set(x, 13, "cloth", 4)
    sprite.fill(5, 0, 10, 2, "steel", 2)
    sprite.fill(5, 0, 9, 1, "steel", 5)
    sprite.fill(7, 0, 8, 0, "brass", 5)
    for y in (6, 8, 10, 12):
        sprite.set(5, y, "red", 3)
        for x in range(7, 11 if y % 4 else 10):
            sprite.set(x, y, "carbon", 2)
    for x, y in ((5, 4), (6, 4), (7, 4), (8, 4)):
        sprite.set(x, y, "blue", 3)
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 11.5, y - 11.5)
            if distance < 2.7:
                sprite.set(x, y, "cloth", 6)
            elif distance < 3.7:
                sprite.set(x, y, "brass", 5 if x + y < 23 else 2)
            elif distance < 4.4:
                sprite.set(x, y, "carbon", 0)
    for x, y in ((11, 10), (11, 11), (12, 12)):
        sprite.set(x, y, "carbon", 0)
    return sprite.image


ITEMS = {"blueprint": blueprint, "timetable": timetable}

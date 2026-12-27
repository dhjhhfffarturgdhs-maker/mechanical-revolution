"""Textures of solar panels, insulators, lamps and electric machines (Phase 13). Uses the toolkit from pixelart.py."""
from pixelart import Sprite


def solar_cells():
    """Four dark blue cells with fine silver lines, held by a thin aluminium rim."""
    sprite = Sprite("solar_cells")
    for y in range(16):
        for x in range(16):
            # A diagonal sheen, like a sky that is mirrored in the glass.
            sheen = (x + y) % 16
            sprite.set(x, y, "blue", 2 if sheen in (4, 5, 6) else 1 if sheen in (3, 7, 8, 12) else 0)
    for i in range(1, 15):
        for line in (4, 11):
            sprite.set(line, i, "aluminium", 1)
        for x, y in ((i, 7), (i, 8), (7, i), (8, i)):
            sprite.set(x, y, "blue", 0)
    for x in (7, 8):
        for y in (7, 8):
            sprite.set(x, y, "aluminium", 3)
    # The corners of every cell are cut off.
    for x in (1, 6, 9, 14):
        for y in (1, 6, 9, 14):
            sprite.set(x, y, "aluminium", 1)
    sprite.bevel(0, 0, 15, 15, "aluminium", 4, 2)
    return sprite.image


def solar_edge():
    """Aluminium profile."""
    sprite = Sprite("solar_edge")
    sprite.grain(0, 0, 15, 15, "aluminium", (3, 4, 4, 3), run=6)
    for y in range(0, 16, 3):
        for x in range(16):
            sprite.set(x, y, "aluminium", 5)
    return sprite.image


def ceramic():
    """White porcelain with a glossy streak."""
    sprite = Sprite("ceramic")
    for x in range(16):
        for y in range(16):
            sprite.set(x, y, "zinc", (4, 5, 6, 6, 5, 5, 4, 4)[x % 8] - (y % 8 == 7))
    return sprite.image


def bulb(name, lit):
    """Frosted glass, seen from the front: a bright middle and a darker rim."""
    sprite = Sprite(name)
    for y in range(16):
        for x in range(16):
            distance = max(abs(x - 7.5), abs(y - 7.5))
            if lit:
                sprite.set(x, y, "glow", 6 if distance < 6 else 5)
            else:
                sprite.set(x, y, "aluminium", 5 if x + y < 9 else 4 if distance < 6 else 3)
    if not lit:
        for x, y in ((3, 3), (4, 3), (3, 4), (5, 3), (3, 5)):
            sprite.set(x, y, "aluminium", 6)
    return sprite.image


def lens():
    """The eye with which a lamp notices the night."""
    sprite = Sprite("lens")
    sprite.fill(0, 0, 15, 15, "carbon", 1)
    for y in range(16):
        for x in range(16):
            distance = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if distance < 6.5:
                sprite.set(x, y, "blue", 4 if x + y < 12 else 3 if distance < 4 else 2)
    sprite.fill(4, 4, 5, 5, "blue", 6)
    return sprite.image


def heater(name, lit):
    """Heating wires in front of white fire bricks."""
    sprite = Sprite(name)
    for y in range(16):
        for x in range(16):
            joint = y % 4 == 3 or (x + 4 * (y // 4 % 2)) % 8 == 7
            sprite.set(x, y, "glow" if lit else "cloth", (0 if joint else 1) if lit else (1 if joint else 2))
    for row in range(1, 15, 3):
        for x in range(16):
            y = row + (x // 2) % 2
            sprite.set(x, y, "glow" if lit else "carbon", 5 if lit else 4)
            sprite.set(x, y + 1, "glow" if lit else "carbon", 3 if lit else 2)
    return sprite.image


def signal(name, lit):
    """A small green lamp that says that everything is fine."""
    sprite = Sprite(name)
    for y in range(16):
        for x in range(16):
            distance = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            sprite.set(x, y, "green", (6 if distance < 3.5 else 5 if distance < 6.5 else 4) if lit else (2 if distance < 5 and x + y < 13 else 1))
    sprite.bevel(0, 0, 15, 15, "green", 4 if lit else 1, 3 if lit else 0)
    return sprite.image


TRIANGLE = ["......55......", "......55......", ".....5445.....", ".....5114.....", "....541144....", "....511444....", "...54111444...", "...54411444...",
            "..5444114444..", "..5441144444..", ".544411444444.", ".444444444444.", "44444444444443", "33333333333333"]


def bolt_plate():
    """Painted steel with the warning sign for electricity."""
    sprite = Sprite("bolt_plate")
    sprite.grain(0, 0, 15, 15, "steel", (4, 4, 5, 4), run=4)
    sprite.bevel(0, 0, 15, 15, "steel", 6, 2)
    for y, row in enumerate(TRIANGLE):
        for x, sign in enumerate(row):
            if sign == "1":
                sprite.set(1 + x, 1 + y, "carbon", 1)
            elif sign != ".":
                sprite.set(1 + x, 1 + y, "yellow", int(sign))
    return sprite.image


def dark_screen():
    """A screen without electricity: black glass with a weak reflection."""
    sprite = Sprite("dark_screen")
    for y in range(16):
        for x in range(16):
            sprite.set(x, y, "carbon", 2 if (x - y) % 16 in (3, 4, 5, 7) else 1)
    sprite.bevel(0, 0, 15, 15, "carbon", 3, 0)
    return sprite.image


def camera_shell():
    """Light metal with a brass line along the side."""
    sprite = Sprite("camera_shell")
    sprite.grain(0, 0, 15, 15, "aluminium", (4, 5, 5, 4), run=5)
    sprite.bevel(0, 0, 15, 15, "aluminium", 6, 2)
    for x in range(1, 15):
        sprite.set(x, 11, "brass", 4)
        sprite.set(x, 12, "brass", 2)
    for x in range(2, 7, 2):
        sprite.fill(x, 4, x, 7, "carbon", 2)
    return sprite.image


BARS = ("iron", "yellow", "water", "green", "purple", "red", "blue")


def test_picture():
    """What a monitor shows without a camera: bars of all colours around a gear."""
    sprite = Sprite("test_picture")
    for x in range(16):
        ramp = BARS[min(6, x * 7 // 16)]
        for y in range(16):
            sprite.set(x, y, ramp if y < 12 else "carbon", (4 if y % 2 else 3) if y < 12 else 1 + x // 4)
    for y in range(4, 12):
        for x in range(4, 12):
            distance = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if distance < 1.2:
                sprite.set(x, y, "carbon", 1)
            elif distance < 3.3:
                sprite.set(x, y, "brass", 5 if x + y < 14 else 3)
    for x, y in ((7, 3), (8, 3), (7, 12), (8, 12), (3, 7), (3, 8), (12, 7), (12, 8), (4, 4), (11, 4), (4, 11), (11, 11)):
        sprite.set(x, y, "brass", 4)
    return sprite.image


BLOCKS = {
    "camera_shell": camera_shell, "test_picture": test_picture, "solar_cells": solar_cells, "solar_edge": solar_edge, "ceramic": ceramic, "electric_bulb_on": lambda: bulb("electric_bulb_on", True),
    "electric_bulb_off": lambda: bulb("electric_bulb_off", False), "lens": lens, "heater_on": lambda: heater("heater_on", True),
    "heater_off": lambda: heater("heater_off", False), "bolt_plate": bolt_plate, "dark_screen": dark_screen,
    "signal_on": lambda: signal("signal_on", True), "signal_off": lambda: signal("signal_off", False),
}


def solar_cell():
    """One thin blue disc with cut corners and silver lines."""
    sprite = Sprite("solar_cell")
    for y in range(1, 15):
        for x in range(1, 15):
            corner = min(x - 1, 14 - x) + min(y - 1, 14 - y)
            if corner < 3:
                continue
            sheen = (x + y) % 15
            sprite.set(x, y, "blue", 3 if sheen in (8, 9) else 2 if sheen in (7, 10, 11) else 1)
            if corner == 3 or x in (1, 14) or y in (1, 14):
                sprite.set(x, y, "blue", 4 if x + y < 15 else 0)
    for x in (5, 10):
        for y in range(1, 15):
            sprite.set(x, y, "aluminium", 5 if y < 8 else 4)
    for y in (4, 7, 10):
        for x in range(2, 14):
            if x not in (5, 10):
                sprite.set(x, y, "blue", 5 if x < 8 else 4)
    return sprite.image


ITEMS = {"solar_cell": solar_cell}

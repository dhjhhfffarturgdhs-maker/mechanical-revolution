"""Textures of redstone devices, containers and equipment (Phase 9). Uses the toolkit from pixelart.py."""
import math

from PIL import Image

import decor_art  # noqa: F401  mixes the ramps of the sixteen dyes
from pixelart import RAMPS, Sprite, rgb


def board(name):
    """Circuit board on a steel plate, the ground for the symbols of all redstone devices."""
    sprite = Sprite(name)
    sprite.grain(0, 0, 15, 15, "steel", (3, 3, 4, 3), run=5)
    sprite.bevel(0, 0, 15, 15, "steel", 5, 1)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        sprite.set(x, y, "steel", 6)
    return sprite


def track(sprite, points):
    """A copper line with an arrow head at the top edge."""
    for x, y in points:
        sprite.set(x, y, "copper", 5)
        sprite.set(x + 1, y, "copper", 3)


def dial_face(sprite, cx, cy, radius):
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - cx, y - cy)
            if distance < radius - 1:
                sprite.set(x, y, "cloth", 6)
            elif distance < radius:
                sprite.set(x, y, "brass", 5 if x + y < cx + cy else 2)


def relay(name, symbol):
    sprite = board(name)
    track(sprite, [(7, y) for y in (1, 2, 12, 13, 14)])
    for x, y in ((6, 2), (5, 3), (9, 2), (10, 3)):
        sprite.set(x, y, "copper", 4)
    dial_face(sprite, 7.5, 7.5, 4.6)
    for x, y in symbol:
        sprite.set(x, y, "carbon", 1)
    return sprite.image


HOURGLASS = [(5, 5), (6, 5), (7, 5), (8, 5), (9, 5), (10, 5), (6, 6), (9, 6), (7, 7), (8, 7), (7, 8), (8, 8), (6, 9), (7, 9), (8, 9), (9, 9), (5, 10), (6, 10),
             (7, 10), (8, 10), (9, 10), (10, 10)]
CLOCK = [(7, 4), (7, 5), (7, 6), (7, 7), (8, 7), (9, 8), (10, 8)]


def latch_top():
    """A big switch with a dark and a red half."""
    sprite = board("latch_top")
    track(sprite, [(7, y) for y in (1, 2, 12, 13, 14)])
    for x, y in ((6, 2), (5, 3), (9, 2), (10, 3)):
        sprite.set(x, y, "copper", 4)
    sprite.fill(3, 5, 12, 10, "carbon", 0)
    sprite.fill(4, 6, 7, 9, "red", 4)
    sprite.fill(8, 6, 11, 9, "carbon", 3)
    for x in range(4, 12):
        sprite.set(x, 6, "red" if x < 8 else "carbon", 5)
    sprite.fill(5, 7, 5, 8, "cloth", 6)
    for x, y in ((9, 7), (10, 7), (9, 8), (10, 8)):
        sprite.set(x, y, "carbon", 5)
    return sprite.image


def lever_top():
    """A slot from front to back with sixteen marks beside it."""
    sprite = board("lever_top")
    sprite.fill(7, 2, 8, 13, "carbon", 0)
    for y in range(2, 14):
        sprite.set(6, y, "brass", 3)
        sprite.set(9, y, "brass", 5)
    for step in range(5):
        y = 13 - round(step * 11 / 4)
        for x in range(10, 13 if step % 2 else 14):
            sprite.set(x, y, "red" if step == 4 else "cloth", 4 if step == 4 else 6)
    return sprite.image


def radio_top():
    """Waves that spread from the antenna."""
    sprite = board("radio_top")
    for y in range(2, 14):
        for x in range(2, 14):
            distance = math.hypot(x - 12, y - 12)
            if any(abs(distance - radius) < 0.55 for radius in (3.6, 6.4, 9.2)):
                sprite.set(x, y, "copper", 5)
    return sprite.image


def screen():
    """Dark glass with fine lines and a reflection in the corner."""
    sprite = Sprite("screen")
    for y in range(16):
        for x in range(16):
            sprite.set(x, y, "carbon", 1 if y % 2 else 0)
    for x, y in ((1, 3), (2, 2), (3, 1), (1, 4), (2, 3), (3, 2), (4, 1)):
        sprite.set(x, y, "carbon", 2)
    return sprite.image


def container_side():
    """Pressed steel sheet with deep vertical folds."""
    ramp = "dye_cyan"
    sprite = Sprite("container_side")
    for x in range(16):
        shade = (4, 3, 1, 2)[x % 4]
        for y in range(16):
            sprite.set(x, y, ramp, shade + (sprite.random.random() < 0.06))
    for x in range(16):
        for y, shade in ((0, 5), (1, 3), (14, 3), (15, 1)):
            sprite.set(x, y, ramp, shade)
    return sprite.image


def container_front():
    """Two doors with four bars and their handles."""
    ramp = "dye_cyan"
    sprite = Sprite("container_front")
    sprite.grain(0, 0, 15, 15, ramp, (3, 3, 4, 3), run=5)
    sprite.bevel(0, 0, 15, 15, ramp, 5, 1)
    for y in range(1, 15):
        sprite.set(7, y, ramp, 1)
        sprite.set(8, y, ramp, 5)
    for x in (3, 5, 10, 12):
        for y in range(1, 15):
            sprite.set(x, y, "zinc", 5 if y % 5 else 2)
    for x0 in (3, 10):
        for x in range(x0, x0 + 3):
            sprite.set(x, 9, "steel", 6)
            sprite.set(x, 10, "steel", 2)
    for x in range(10, 14):
        sprite.set(x, 3, "cloth", 6)
        sprite.set(x, 4, "cloth", 5 if x % 2 else 2)
    return sprite.image


def container_top():
    ramp = "dye_cyan"
    sprite = Sprite("container_top")
    sprite.grain(0, 0, 15, 15, ramp, (3, 3, 4, 3), run=5)
    for y in range(3, 13, 3):
        for x in range(2, 14):
            sprite.set(x, y, ramp, 5)
            sprite.set(x, y + 1, ramp, 1)
    sprite.bevel(0, 0, 15, 15, ramp, 5, 1)
    for x, y in ((0, 0), (14, 0), (0, 14), (14, 14)):
        sprite.fill(x, y, x + 1, y + 1, "steel", 4)
        sprite.set(x + 1, y + 1, "carbon", 1)
    return sprite.image


def station_side(ramp):
    """Riveted steel with a coloured band: white for stopping, green for loading and orange for unloading."""
    sprite = Sprite(f"station_{ramp}")
    sprite.grain(0, 0, 15, 15, "steel", (3, 3, 4, 3), run=5)
    sprite.bevel(0, 0, 15, 15, "steel", 5, 1)
    sprite.fill(1, 5, 14, 10, ramp, 3)
    for x in range(1, 15):
        sprite.set(x, 5, ramp, 5)
        sprite.set(x, 10, ramp, 1)
    up = ((7, 6), (8, 6), *((x, 7) for x in range(6, 10)), *((x, 8) for x in range(5, 11)), (7, 9), (8, 9))
    marks = {"cloth": (), "green": up, "yellow": [(x, 15 - y) for x, y in up]}[ramp]
    for x, y in marks:
        sprite.set(x, y, "carbon", 1)
    if not marks:
        sprite.fill(4, 7, 11, 8, "carbon", 1)
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
        sprite.rivet(x, y, "steel", 3)
    return sprite.image


def station_top(lit):
    """Two bearings for the rails and a lamp in the middle."""
    sprite = Sprite("station_top")
    sprite.grain(0, 0, 15, 15, "steel", (2, 3, 3, 3), run=5)
    sprite.bevel(0, 0, 15, 15, "steel", 5, 1)
    for i in range(16):
        for band in (2, 13):
            sprite.set(i, band, "yellow", 4 if i // 2 % 2 else 0)
            sprite.set(band, i, "yellow", 4 if i // 2 % 2 else 0)
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 7.5, y - 7.5)
            if distance < 2.6:
                sprite.set(x, y, "glow" if lit else "carbon", 5 if lit else 3 if x + y < 15 else 2)
            elif distance < 3.6:
                sprite.set(x, y, "brass", 4 if x + y < 15 else 2)
    return sprite.image


BLOCKS = {**{f"station_{ramp}": (lambda ramp=ramp: station_side(ramp)) for ramp in ("cloth", "green", "yellow")},
          "station_top": lambda: station_top(False), "station_top_on": lambda: station_top(True), "relay_delay": lambda: relay("relay_delay", HOURGLASS), "relay_clock": lambda: relay("relay_clock", CLOCK), "latch_top": latch_top,
          "lever_top": lever_top, "radio_top": radio_top, "screen": screen, "container_side": container_side, "container_front": container_front,
          "container_top": container_top}


# ------------------------------------------------------------------------------------------------------- items

def goggles():
    """Two round lenses in brass on a leather strap."""
    sprite = Sprite("goggles")
    for y, shade in ((5, 4), (6, 3), (7, 3), (8, 1)):
        for x in (0, 1, 14, 15):
            sprite.set(x, y, "timber", shade)
    for cx in (4, 11):
        for y in range(16):
            for x in range(16):
                distance = math.hypot(x - cx - 0.0, y - 7)
                light = 1 if x - cx + y - 7 < 0 else -1
                if distance < 2.3:
                    sprite.set(x, y, "blue", 4 + light)
                elif distance < 3.3:
                    sprite.set(x, y, "brass", 4 + light)
                elif distance < 4.2:
                    sprite.set(x, y, "brass", 0)
        sprite.set(cx - 1, 6, "cloth", 6)
    sprite.fill(7, 6, 8, 7, "brass", 5)
    sprite.fill(7, 8, 8, 8, "brass", 1)
    return sprite.image


def reach_extender():
    """A long rod with a claw at one end and a grip at the other."""
    sprite = Sprite("reach_extender")
    for i in range(10):
        x, y = 3 + i, 12 - i
        ramp = "timber" if i < 3 else "steel" if i < 7 else "brass"
        sprite.set(x, y, ramp, 4)
        sprite.set(x + 1, y, ramp, 2)
        sprite.set(x, y - 1, ramp, 5)
        sprite.set(x - 1, y - 1, ramp, 0)
        sprite.set(x + 1, y + 1, ramp, 0)
    for x, y, shade in ((11, 1, 5), (10, 1, 5), (9, 0, 4), (12, 1, 3), (14, 4, 4), (14, 5, 4), (15, 6, 3), (14, 3, 5), (13, 2, 6), (12, 2, 5), (13, 3, 4)):
        sprite.set(x, y, "brass", shade)
    for x, y in ((2, 13), (1, 14), (2, 14), (3, 13)):
        sprite.set(x, y, "timber", 1 if (x, y) != (2, 13) else 4)
    sprite.fill(7, 7, 8, 8, "copper", 4)
    sprite.set(8, 8, "copper", 2)
    return sprite.image


def radio_remote():
    """A small box with an antenna, a red button and a brass grille."""
    sprite = Sprite("radio_remote")
    for x, y in ((11, 0), (11, 1), (11, 2), (11, 3), (11, 4)):
        sprite.set(x, y, "steel", 6)
        sprite.set(x + 1, y, "steel", 3)
    sprite.fill(3, 4, 13, 15, "carbon", 0)
    sprite.fill(4, 5, 12, 14, "steel", 3)
    sprite.bevel(4, 5, 12, 14, "steel", 5, 1)
    sprite.fill(6, 10, 10, 13, "red", 1)
    sprite.fill(6, 10, 9, 12, "red", 4)
    sprite.fill(6, 10, 8, 10, "red", 6)
    for x in (6, 8, 10):
        for y in (7, 8):
            sprite.set(x, y, "brass", 5)
            sprite.set(x + 1 if x < 10 else x, y, "carbon", 1 if x < 10 else 2)
    sprite.set(5, 6, "green", 5)
    sprite.fill(11, 1, 11, 1, "red", 5)
    return sprite.image


ITEMS = {"goggles": goggles, "reach_extender": reach_extender, "radio_remote": radio_remote}


# --------------------------------------------------------------------------------------------------- equipment

def worn_goggles():
    """The same goggles on a head, laid out like all helmets: the face lies at 8..16, the other sides to its left and right."""
    image = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    pixels = image.load()

    def put(x, y, ramp, shade):
        pixels[x, y] = rgb(RAMPS[ramp][shade])

    for x in range(32):
        for y, shade in ((11, 4), (12, 2)):
            put(x, y, "timber", shade if x % 5 else shade - 1)
    for x in range(27, 29):
        for y in range(10, 14):
            put(x, y, "brass", 5 if y < 12 else 3)
    for x0 in (8, 12):
        for x in range(4):
            for y in range(4):
                corner = x in (0, 3) and y in (0, 3)
                inside = x in (1, 2) and y in (1, 2)
                if not corner:
                    put(x0 + x, 10 + y, "blue" if inside else "brass", 5 if x + y < 3 else 3)
        put(x0 + 1, 11, "cloth", 6)
    return image


EQUIPMENT = {"goggles": worn_goggles}

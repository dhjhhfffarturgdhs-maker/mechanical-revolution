"""Sprites of tools and items that were added after the first phase. Uses the toolkit from pixelart.py."""
import math

from pixelart import Sprite


def disc(sprite, cx, cy, radius, ramp, light=5, dark=2, outline=0):
    """A shaded round plate with an outline."""
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - cx, y - cy)
            if distance < radius:
                slope = (x - cx + y - cy) / (2 * radius)
                sprite.set(x, y, ramp, round(light - (slope + 0.7) * (light - dark) / 1.4))
            elif distance < radius + 1:
                sprite.set(x, y, ramp, outline)


def tachometer():
    sprite = Sprite("tachometer")
    for i in range(5):
        for w in range(-1, 2):
            sprite.set(10 + i + w, 10 + i - w, "timber", (0, 4, 0)[w + 1])
            sprite.set(11 + i + w, 10 + i - w, "timber", (0, 3, 0)[w + 1])
    disc(sprite, 6.5, 6.5, 6, "brass")
    disc(sprite, 6.5, 6.5, 4, "cloth", 6, 5, 3)
    for x, y in ((3, 6), (4, 4), (6, 3), (9, 4)):
        sprite.set(x, y, "carbon", 1)
    sprite.set(10, 6, "red", 3)
    for x, y in ((7, 6), (8, 5), (9, 5)):
        sprite.set(x, y, "red", 3)
    sprite.set(6, 7, "carbon", 0)
    sprite.set(7, 7, "carbon", 1)
    return sprite.image


def sail():
    sprite = Sprite("sail")
    for i in range(16):
        sprite.set(i, 15 - i, "timber", 3)
        sprite.set(i, 14 - i, "timber", 5)
        sprite.set(i + 1, 15 - i, "timber", 1)
    for i in range(2, 13):
        for w in range(1, 6):
            x, y = i + w, 14 - i + w - 1
            if 0 <= y < 16 and x < 16:
                sprite.set(x, y, "timber" if i in (2, 7, 12) or w == 5 else "cloth", (4 if w < 5 else 2) if i in (2, 7, 12) or w == 5
                           else 5 - (i + w) % 2)
    return sprite.image


def bucket(ramp):
    """A steel pail with a wire handle, filled to the brim."""
    sprite = Sprite(f"bucket_{ramp}")
    for y in range(6, 15):
        inset = (y - 6) // 3
        for x in range(2 + inset, 14 - inset):
            edge = x in (2 + inset, 13 - inset) or y == 14
            sprite.set(x, y, "steel", 0 if edge else 5 if x < 5 + inset else 4 if x < 9 else 3)
    for x in range(3, 13):
        sprite.set(x, 9, "steel", 2)
    for x in range(2, 14):
        sprite.set(x, 5, "steel", 0 if x in (2, 13) else 6)
        sprite.set(x, 6, ramp, 0 if x in (2, 13) else 5 if x < 7 else 4)
        sprite.set(x, 7, ramp, 0 if x in (2, 13) else 3)
    for x, y in ((2, 4), (3, 3), (4, 2), (5, 1), (6, 1), (7, 1), (8, 1), (9, 1), (10, 1), (11, 2), (12, 3), (13, 4)):
        sprite.set(x, y, "steel", 4 if x < 8 else 2)
    return sprite.image


def draw(name, rows, *ramps):
    return Sprite(name).draw(rows.split(), *ramps).image


CRUSHED = """
................
................
................
................
......0..00.....
.....05000540...
....0564055430..
...0554300443p0.
..054320540320..
.05430p0564300..
.0432054054320..
0543005430p43p0.
0432054320543200
.0p0043p00432p40
..0..0000.00000.
................""".replace("p", "2")

POWDER = """
................
................
................
................
.......00.......
......0660......
.....066560.....
....06656550....
...0665655550...
..066565655440..
.06656555554430.
0665655554544430
0555554545444330
0445444444333320
.00000000000000.
................"""

WIRE = """
................
....0000000.....
...055555550....
..05500000550...
.055044444055...
.0504400044050..
.050400000405050
.050400.00405050
.050400000405.50
.0504400044050.0
.05504444405500.
..0550000055050.
...05555555.050.
....0000000.050.
............050.
.............0.."""

PIPE = """
................
...........000..
..........05640.
.........0564430
........05643220
.......056432p20
......0564320220
.....056432000..
....056432p0....
...056432p0.....
..056432p0......
.05643220.......
.0432p20........
.043220.........
..0000..........
................""".replace("p", "1")

RUBBER = """
................
................
................
.....000000.....
...0045555400...
..045555554430..
.04555445544330.
.05554004443320.
.05550..0443220.
.045550054433p0.
.04455555443320.
..0444444333p0..
...00333322000..
.....000000.....
................
................""".replace("p", "2")

PULP = """
................
................
......00........
....005500......
...05554d500....
..055d55555400..
..05555d555d440.
.0555d5555455430
.05555555d554430
.0d555555554d430
.05554d55544430.
..04555554443p0.
..004d4444330...
....00000000....
................
................""".replace("p", "2")

BLADE = """
......0..00.....
...00050050..0..
..0550555550050.
..055555555550..
.0.5555445555550
055554333345555.
.05553300334550.
005543000034550.
.05543000034550.
.05553300334555.
055554333345550.
.0555554455555..
0.055555555550..
..05505555505500
...00.0550.0.0..
.......00......."""

BIT = """
.............00.
............050.
..........00540.
.........0544p0.
........0654430.
.......055443p0.
......0a5443300.
.....05ba43300..
....065cb4300...
....0554ba00....
...0dd54430.....
..0deed4300.....
.0deed00........
0deed0..........
0ded0...........
.000............""".replace("p", "2")

def welder():
    """Torch with a copper nozzle, a hose and a small blue flame."""
    sprite = Sprite("welder")
    for i in range(7):
        for w in range(-1, 2):
            sprite.set(3 + i + w, 12 - i + w, "red", (0, 4, 0)[w + 1] if 0 < i < 6 else 0)
            sprite.set(4 + i + w, 12 - i + w, "red", (0, 3, 0)[w + 1] if 0 < i < 6 else 0)
    for i in range(3):
        sprite.set(10 + i, 5 - i, "copper", 5)
        sprite.set(11 + i, 5 - i, "copper", 3)
        sprite.set(10 + i, 4 - i, "copper", 1)
        sprite.set(11 + i, 6 - i, "copper", 0)
    for x, y, shade in ((13, 2, 5), (14, 1, 6), (14, 2, 4), (13, 1, 4), (15, 0, 6), (15, 1, 3), (14, 0, 3)):
        sprite.set(x, y, "blue", shade)
    for x, y in ((2, 13), (1, 13), (1, 14), (2, 15), (3, 15), (4, 14), (5, 15), (6, 15)):
        sprite.set(x, y, "rubber", 3)
    sprite.fill(6, 11, 7, 12, "brass", 4)
    sprite.set(7, 12, "brass", 1)
    return sprite.image


def guide_book():
    """Thick book with a copper gear on its cover and a blue ribbon."""
    sprite = Sprite("guide_book")
    sprite.fill(3, 1, 13, 14, "steel", 0)
    sprite.fill(4, 2, 12, 12, "steel", 2)
    for y in range(2, 13):
        sprite.set(4, y, "steel", 4)
        sprite.set(5, y, "steel", 1)
    for x in range(4, 13):
        sprite.set(x, 2, "steel", 4)
        sprite.set(x, 13, "cloth", 5 if x % 2 else 4)
        sprite.set(x, 14, "steel", 1)
    for x, y in ((8, 4), (10, 4), (6, 6), (12, 6), (6, 8), (12, 8), (8, 10), (10, 10), (9, 4), (9, 10), (6, 7), (12, 7)):
        sprite.set(x, y, "copper", 3)
    sprite.fill(7, 5, 11, 9, "copper", 4)
    for x in range(7, 12):
        sprite.set(x, 5, "copper", 5)
        sprite.set(x, 9, "copper", 2)
    sprite.fill(8, 6, 10, 8, "steel", 1)
    sprite.set(9, 7, "copper", 5)
    for y in (12, 13, 14, 15):
        sprite.set(7, y, "blue", 4 if y < 15 else 2)
    return sprite.image


def control_unit():
    """Circuit board with a chip, a crystal and copper tracks."""
    sprite = Sprite("control_unit")
    sprite.fill(1, 2, 14, 13, "green", 0)
    sprite.fill(2, 3, 13, 12, "green", 2)
    sprite.grain(2, 3, 13, 12, "green", (2, 2, 3), run=5)
    for x in range(2, 14):
        sprite.set(x, 3, "green", 4)
    for y in (5, 8, 11):
        for x in range(3, 13):
            sprite.set(x, y, "copper", 4)
    for x, y in ((3, 6), (3, 7), (12, 6), (12, 7), (12, 9), (12, 10), (7, 9), (7, 10)):
        sprite.set(x, y, "copper", 4)
    sprite.fill(4, 4, 8, 7, "carbon", 0)
    sprite.fill(5, 5, 7, 6, "carbon", 2)
    sprite.fill(10, 4, 11, 6, "red", 4)
    sprite.fill(9, 9, 11, 11, "glass", 5)
    sprite.fill(4, 9, 5, 11, "brass", 4)
    for x in range(2, 14, 2):
        sprite.set(x, 13, "brass", 5)
        sprite.set(x, 14, "brass", 2)
    return sprite.image


def precision_mechanism():
    """Two small gears on a brass plate around a crystal."""
    sprite = Sprite("precision_mechanism")
    disc(sprite, 7.5, 7.5, 6.6, "brass", 5, 2)
    disc(sprite, 7.5, 7.5, 4.6, "brass", 3, 2, 1)
    for cx, cy, ramp in ((5, 6, "steel"), (10, 9, "copper")):
        for dx, dy in ((-2, 0), (2, 0), (0, -2), (0, 2), (-1, -1), (1, 1), (-1, 1), (1, -1), (0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)):
            sprite.set(cx + dx, cy + dy, ramp, 5 if dx + dy < 0 else 3)
        sprite.set(cx, cy, "carbon", 0)
    sprite.set(9, 5, "red", 5)
    sprite.set(10, 5, "red", 3)
    sprite.set(9, 6, "red", 3)
    return sprite.image


ITEMS = {
    **{f"crushed_{metal}": (lambda m=metal: draw(f"crushed_{m}", CRUSHED, m)) for metal in ("iron", "copper", "zinc", "bauxite")},
    "crushed_gold": lambda: draw("crushed_gold", CRUSHED, "yellow"),
    "alumina": lambda: draw("alumina", POWDER, "aluminium"),
    "copper_wire": lambda: draw("copper_wire", WIRE, "copper"),
    "steel_pipe": lambda: draw("steel_pipe", PIPE, "steel"),
    "rubber": lambda: draw("rubber", RUBBER, "rubber"),
    "pulp": lambda: draw("pulp", PULP, "green", "timber"),
    "saw_blade": lambda: draw("saw_blade", BLADE, "steel"),
    "drill_bit": lambda: draw("drill_bit", BIT, "steel", "brass"),
    "welder": welder,
    "guide_book": guide_book,
    "control_unit": control_unit,
    "precision_mechanism": precision_mechanism,
    "tachometer": tachometer,
    "sail": sail,
    "biofuel_bucket": lambda: bucket("green"),
    "lubricant_bucket": lambda: bucket("yellow"),
}

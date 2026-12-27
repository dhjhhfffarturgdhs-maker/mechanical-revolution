"""Textures of warehouses and assembly lines (Phase 12). Uses the toolkit from pixelart.py."""
from item_art import disc
from pixelart import Sprite


def cardboard(name):
    """Brown paper with the fine lines of its corrugated core."""
    sprite = Sprite(name)
    for y in range(16):
        for x in range(16):
            shade = 4 - (x % 3 == 1)
            sprite.set(x, y, "cardboard", shade + (sprite.random.random() < 0.08) - (sprite.random.random() < 0.08))
    return sprite


def parcel_top():
    """Two flaps that meet in the middle, closed with a strip of tape."""
    sprite = cardboard("parcel_top")
    sprite.bevel(0, 0, 15, 15, "cardboard", 5, 2)
    for y in range(1, 15):
        sprite.set(7, y, "cardboard", 1)
    for y in range(16):
        for x, shade in ((6, 6), (7, 5), (8, 5), (9, 3)):
            sprite.set(x, y, "yellow", shade)
    # The label with the address.
    sprite.fill(1, 9, 5, 13, "cloth", 6)
    for y, end in ((10, 4), (11, 3), (12, 4)):
        for x in range(2, end + 1):
            sprite.set(x, y, "carbon", 3)
    return sprite.image


ARROW_UP = [(0, 2), (1, 1), (2, 0), (3, 1), (4, 2), (2, 1), (2, 2), (2, 3), (2, 4)]


def parcel_side():
    """The end of the tape and the sign that says which side is up."""
    sprite = cardboard("parcel_side")
    sprite.bevel(0, 0, 15, 15, "cardboard", 5, 1)
    for y in range(5):
        for x, shade in ((6, 6), (7, 5), (8, 5), (9, 3)):
            sprite.set(x, y, "yellow", shade - (y == 4))
    for left in (9,):
        for x, y in ARROW_UP:
            sprite.set(left + x, 8 + y, "cardboard", 0)
    for x in range(9, 14):
        sprite.set(x, 14, "cardboard", 0)
    # A stamp of a gear.
    for x, y in ((3, 8), (4, 8), (2, 9), (5, 9), (2, 10), (5, 10), (3, 11), (4, 11), (1, 9), (6, 10), (3, 7), (4, 12)):
        sprite.set(x, y, "red", 3)
    return sprite.image


def curtain():
    """Rubber strips that hang in front of the tunnel."""
    sprite = Sprite("curtain")
    for x in range(16):
        for y in range(16):
            sprite.set(x, y, "rubber", (5, 4, 3, 1)[x % 4] - (y > 12))
    return sprite.image


BOX_CLOSED = ["1111111", "1555551", "1444441", "1444441", "1333331", "1111111"]
BOX_OPEN = ["1.....1", "51...15", "1111111", "1444441", "1333331", "1111111"]


def packer_board(name, unpacks):
    """Lid of the packer: a parcel on its way out, or an open one that has come in. The top edge is the front."""
    sprite = Sprite(name)
    sprite.grain(0, 0, 15, 15, "steel", (3, 3, 4, 3), run=5)
    sprite.bevel(0, 0, 15, 15, "steel", 5, 1)
    sprite.fill(2, 2, 13, 13, "carbon", 1)
    top = 8 if unpacks else 7
    for y, row in enumerate(BOX_OPEN if unpacks else BOX_CLOSED):
        for x, sign in enumerate(row):
            if sign != ".":
                sprite.set(4 + x, top + y, "cardboard", int(sign))
    if not unpacks:
        for y in range(1, 5):
            sprite.set(7, top + y, "yellow", 5)
    colour = "blue" if unpacks else "green"
    arrow = [(7, 2), (8, 2), (7, 3), (8, 3), (7, 4), (8, 4)]
    tips = [(5, 4), (6, 4), (9, 4), (10, 4), (6, 5), (7, 5), (8, 5), (9, 5), (7, 6), (8, 6)] if unpacks else \
        [(7, 1), (8, 1), (6, 2), (9, 2), (5, 3), (6, 3), (9, 3), (10, 3)]
    for x, y in arrow + tips:
        sprite.set(x, y + (0 if unpacks else 1), colour, 5 if x < 8 else 4)
    return sprite.image


def packer_side():
    """Steel plate with a stencilled parcel."""
    sprite = Sprite("packer_side")
    sprite.grain(0, 0, 15, 15, "steel", (3, 4, 4, 3), run=4)
    sprite.bevel(0, 0, 15, 15, "steel", 6, 1)
    for x in (1, 13):
        for y in (1, 13):
            sprite.rivet(x, y, "steel", 4)
    for x in range(4, 12):
        for y in (5, 11):
            sprite.set(x, y, "yellow", 4)
    for y in range(5, 12):
        for x in (4, 11):
            sprite.set(x, y, "yellow", 4)
    for y in range(5, 9):
        sprite.set(7, y, "yellow", 5)
        sprite.set(8, y, "yellow", 3)
    return sprite.image


SCREEN_ITEMS = ((3, 3, "copper"), (7, 3, "brass"), (11, 3, "zinc"), (3, 7, "red"), (7, 7, "green"), (11, 7, "timber"))


def stock_screen():
    """A list of goods: six pictures with bars, and the green button below."""
    sprite = Sprite("stock_screen")
    sprite.fill(0, 0, 15, 15, "blue", 0)
    for y in range(0, 16, 2):
        for x in range(16):
            sprite.set(x, y, "blue", 1)
    sprite.bevel(0, 0, 15, 15, "carbon", 2, 0)
    for x, y, ramp in SCREEN_ITEMS:
        sprite.fill(x - 1, y - 1, x + 1, y + 1, "blue", 2)
        sprite.set(x, y - 1, ramp, 5)
        sprite.set(x - 1, y, ramp, 4)
        sprite.set(x, y, ramp, 4)
        sprite.set(x + 1, y, ramp, 3)
        sprite.set(x, y + 1, ramp, 3)
    for x in range(2, 9):
        sprite.set(x, 11, "water", 5)
    for x in range(2, 7):
        sprite.set(x, 13, "water", 4)
    sprite.fill(10, 11, 13, 13, "green", 4)
    for x in range(10, 14):
        sprite.set(x, 11, "green", 5)
    return sprite.image


def stock_keys():
    """Three rows of keys, one of them green."""
    sprite = Sprite("stock_keys")
    sprite.fill(0, 0, 15, 15, "carbon", 2)
    sprite.bevel(0, 0, 15, 15, "carbon", 4, 0)
    for y in (2, 6, 10):
        for x in range(1 + (y == 6), 14, 3):
            sprite.fill(x, y, x + 1, y + 2, "zinc", 3)
            sprite.set(x, y, "zinc", 6)
            sprite.set(x + 1, y, "zinc", 5)
    sprite.fill(11, 10, 14, 13, "green", 3)
    sprite.fill(11, 10, 14, 10, "green", 5)
    sprite.fill(4, 14, 10, 14, "zinc", 4)
    return sprite.image


def assembly_table():
    """Steel plate with crossed slots and a round mark in the middle where the work lies."""
    sprite = Sprite("assembly_table")
    sprite.grain(0, 0, 15, 15, "steel", (4, 4, 5, 4), run=4)
    sprite.bevel(0, 0, 15, 15, "steel", 6, 1)
    for i in range(1, 15):
        for line in (3, 12):
            sprite.set(i, line, "steel", 1)
            sprite.set(line, i, "steel", 1)
            sprite.set(i, line + 1, "steel", 5)
    for y in range(16):
        for x in range(16):
            distance = (x - 7.5) ** 2 + (y - 7.5) ** 2
            if 9 < distance < 16:
                sprite.set(x, y, "brass", 5 if x + y < 15 else 3)
    return sprite.image


def tool_rack():
    """Handles of three screwdrivers in front of a dark board."""
    sprite = Sprite("tool_rack")
    sprite.fill(0, 0, 15, 15, "carbon", 1)
    sprite.bevel(0, 0, 15, 15, "carbon", 3, 0)
    for left, ramp in ((2, "red"), (7, "yellow"), (11, "blue")):
        sprite.fill(left, 2, left + 2, 8, ramp, 3)
        for y in range(2, 9):
            sprite.set(left, y, ramp, 5)
            sprite.set(left + 2, y, ramp, 2)
        sprite.fill(left + 1, 9, left + 1, 14, "zinc", 5)
    sprite.fill(1, 10, 14, 10, "brass", 3)
    return sprite.image


BLOCKS = {"parcel_top": parcel_top, "parcel_side": parcel_side, "curtain": curtain, "packer_out": lambda: packer_board("packer_out", False),
          "packer_in": lambda: packer_board("packer_in", True), "packer_side": packer_side, "stock_screen": stock_screen, "stock_keys": stock_keys,
          "assembly_table": assembly_table, "tool_rack": tool_rack}


# -------------------------------------------------------------------------------------------- unfinished items

CROSS = ((-2, 0), (2, 0), (0, -2), (0, 2), (-1, -1), (1, 1), (-1, 1), (1, -1), (0, 0), (-1, 0), (1, 0), (0, -1), (0, 1))


def small_gear(sprite, cx, cy, ramp):
    for dx, dy in CROSS:
        sprite.set(cx + dx, cy + dy, ramp, 5 if dx + dy < 0 else 3)
    sprite.set(cx, cy, "carbon", 0)


def unfinished_mechanism(step):
    """Plate and gear, then the axle, then the wire, then the oil."""
    sprite = Sprite("unfinished_mechanism")
    disc(sprite, 7.5, 7.5, 6.6, "brass", 5, 2)
    disc(sprite, 7.5, 7.5, 4.6, "brass", 2, 1, 1)
    small_gear(sprite, 10, 9, "copper")
    if step >= 2:
        for i in range(5):
            sprite.set(3 + i, 7 - i, "steel", 6 if i % 2 else 5)
            sprite.set(4 + i, 7 - i, "steel", 3)
    if step >= 3:
        for x, y in ((4, 9), (4, 10), (5, 11), (6, 12), (7, 12), (8, 12), (5, 9), (6, 10), (6, 11)):
            sprite.set(x, y, "copper", 5 if (x + y) % 2 else 3)
    if step >= 4:
        for x, y in ((9, 4), (9, 5), (8, 5), (10, 5), (9, 6), (6, 8), (12, 10)):
            sprite.set(x, y, "yellow", 5 if y < 6 else 4)
    return sprite.image


def unfinished_control_unit(step):
    """The board grows from the tracks to the crystal. Washing makes it bright."""
    sprite = Sprite("unfinished_control_unit")
    clean = step >= 4
    sprite.fill(1, 2, 14, 13, "green", 0)
    sprite.grain(2, 3, 13, 12, "green", (2, 2, 3) if clean else (1, 1, 2), run=5)
    if clean:
        for x in range(2, 14):
            sprite.set(x, 3, "green", 4)
    for y in (5, 8, 11):
        for x in range(3, 13):
            sprite.set(x, y, "copper", 4 if clean else 3)
    for x, y in ((3, 6), (3, 7), (12, 6), (12, 7), (12, 9), (12, 10), (7, 9), (7, 10)):
        sprite.set(x, y, "copper", 4 if clean else 3)
    if step >= 2:
        sprite.fill(10, 4, 11, 6, "red", 4)
        sprite.set(10, 4, "red", 5)
    if step >= 3:
        sprite.fill(9, 9, 11, 11, "glass", 5)
        sprite.set(9, 9, "glass", 6)
    for x in range(2, 14, 2):
        sprite.set(x, 13, "brass", 5 if clean else 3)
    return sprite.image


def unfinished_engine(step):
    """Crankcase with two cylinders. Cover, shaft, rubber feet, oil and coil follow one after the other."""
    sprite = Sprite("unfinished_engine")
    sprite.fill(3, 5, 12, 12, "steel", 0)
    sprite.grain(4, 6, 11, 11, "steel", (3, 3, 4), run=4)
    for left in (4, 9):
        sprite.fill(left - 1, 1, left + 3, 5, "steel", 0)
        for y in (1, 3, 5):
            for x in range(left - 1, left + 4):
                sprite.set(x, y, "steel", 5 if y == 1 else 4)
    # The cover.
    sprite.fill(5, 7, 10, 11, "duralumin", 4)
    sprite.bevel(5, 7, 10, 11, "duralumin", 6, 2)
    if step >= 2:
        for x in range(12, 16):
            sprite.set(x, 8, "zinc", 6)
            sprite.set(x, 9, "zinc", 3)
    if step >= 3:
        for left in (3, 10):
            sprite.fill(left, 13, left + 2, 14, "rubber", 3)
            sprite.fill(left, 13, left + 2, 13, "rubber", 5)
    if step >= 4:
        for x, y in ((7, 8), (8, 8), (7, 9), (8, 9), (7, 10), (8, 10)):
            sprite.set(x, y, "yellow", 5 if y == 8 else 3)
    if step >= 5:
        for y in range(6, 12):
            for x in range(0, 3):
                sprite.set(x, y, "copper", 5 if y % 2 else 2)
    return sprite.image


# Name of the item: (painter, number of looks). The last step makes something else of it.
UNFINISHED = {"unfinished_control_unit": (unfinished_control_unit, 4), "unfinished_mechanism": (unfinished_mechanism, 4), "unfinished_engine": (unfinished_engine, 5)}
ITEMS = {f"{name}_{step}": (lambda painter=painter, step=step: painter(step)) for name, (painter, looks) in UNFINISHED.items() for step in range(1, looks + 1)}

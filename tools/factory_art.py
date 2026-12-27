"""Textures of warehouses and assembly lines (Phase 12). Uses the toolkit from pixelart.py."""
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


BLOCKS = {"parcel_top": parcel_top, "parcel_side": parcel_side, "curtain": curtain, "packer_out": lambda: packer_board("packer_out", False),
          "packer_in": lambda: packer_board("packer_in", True), "packer_side": packer_side, "stock_screen": stock_screen, "stock_keys": stock_keys}
ITEMS = {}

"""Textures of all decoration: painted hulls, bricks, tiles, glass and ironwork. Uses the toolkit from pixelart.py."""
from PIL import Image

import aviation_art
import pixelart
from content_decor import COLOURS, OLD_ENVELOPES
from pixelart import Sprite


def _mix(first, second, share):
    return "#" + "".join(f"{round(int(first[i:i + 2], 16) * (1 - share) + int(second[i:i + 2], 16) * share):02x}" for i in (1, 3, 5))


for _name, (_base, *_) in COLOURS.items():
    pixelart.RAMPS[f"dye_{_name}"] = [_mix(_base, "#0e1014", 0.72), _mix(_base, "#0e1014", 0.5), _mix(_base, "#101318", 0.25), _base,
                                      _mix(_base, "#ffffff", 0.16), _mix(_base, "#ffffff", 0.36), _mix(_base, "#ffffff", 0.62)]


def painted(name):
    """Sheets of the hull under a coat of paint: seams and rivets still show."""
    ramp = f"dye_{name}"
    sprite = Sprite(f"{name}_airframe")
    sprite.grain(0, 0, 15, 15, ramp, (3, 3, 3, 4, 3), run=7)
    for i in range(16):
        sprite.set(i, 0, ramp, 5)
        sprite.set(i, 15, ramp, 1)
        sprite.set(0, i, ramp, 4)
        sprite.set(15, i, ramp, 1)
    for i in range(1, 15, 3):
        for y in (2, 13):
            sprite.set(i, y, ramp, 1)
            sprite.set(i, y - 1, ramp, 5)
    return sprite.image


def bricks(name, ramp, mortar, shades):
    sprite = Sprite(name)
    sprite.fill(0, 0, 15, 15, mortar, 1)
    for row in range(4):
        shift = 0 if row % 2 else 4
        for column in range(-1, 3):
            x0 = column * 8 + shift
            shade = sprite.random.choice(shades)
            for y in range(row * 4, row * 4 + 3):
                for x in range(x0, x0 + 7):
                    light = 1 if y == row * 4 else -1 if y == row * 4 + 2 else 0
                    sprite.set(x, y, ramp, shade + light + (sprite.random.random() < 0.15))
    return sprite


def industrial_bricks():
    sprite = bricks("industrial_bricks", "bauxite", "carbon", (2, 2, 3, 3))
    for x, y in ((3, 3), (11, 7), (3, 11), (11, 15)):
        sprite.set(x, y, "steel", 5)
        sprite.set(x + 1, y, "steel", 3)
    return sprite.image


def sooty_bricks():
    return bricks("sooty_bricks", "carbon", "rubber", (2, 3, 3, 4)).image


def concrete(sprite, x0, y0, x1, y1):
    sprite.grain(x0, y0, x1, y1, "zinc", (3, 3, 4, 3, 3), run=4)
    sprite.bevel(x0, y0, x1, y1, "zinc", 5, 2)


def concrete_panel():
    sprite = Sprite("concrete_panel")
    concrete(sprite, 0, 0, 15, 15)
    for x, y in ((3, 3), (11, 3), (3, 11), (11, 11)):
        sprite.fill(x, y, x + 1, y + 1, "zinc", 1)
        sprite.set(x + 1, y + 1, "zinc", 2)
        sprite.set(x + 2, y + 2, "zinc", 5)
    return sprite.image


def concrete_tiles():
    sprite = Sprite("concrete_tiles")
    for x in (0, 8):
        for y in (0, 8):
            concrete(sprite, x, y, x + 7, y + 7)
    return sprite.image


def checker_plate():
    """Raised lozenges that point into two directions in turn."""
    sprite = Sprite("checker_plate")
    sprite.grain(0, 0, 15, 15, "steel", (3, 3, 4, 3), run=5)
    for row in range(4):
        for column in range(4):
            x, y = column * 4, row * 4
            slope = (row + column) % 2
            for step in range(3):
                px = x + step if slope else x + 2 - step
                sprite.set(px, y + step, "steel", 6)
                sprite.set(px + 1, y + step, "steel", 1)
    return sprite.image


def rusted_steel():
    sprite = Sprite("rusted_steel")
    sprite.grain(0, 0, 15, 15, "bauxite", (1, 2, 2, 3, 2), run=3)
    for _ in range(5):
        cx, cy = sprite.random.randrange(16), sprite.random.randrange(16)
        for x in range(16):
            for y in range(16):
                near = min(abs(x - cx), 16 - abs(x - cx)) + min(abs(y - cy), 16 - abs(y - cy))
                if near < 3 or near == 3 and sprite.random.random() < 0.5:
                    sprite.set(x, y, "steel", sprite.random.choice((2, 3, 3)))
    for x in (1, 13):
        for y in (1, 13):
            sprite.rivet(x, y, "bauxite", 2)
    return sprite.image


def tiles(name, ramp):
    """Scales that overlap like on a roof."""
    sprite = Sprite(name)
    for row in range(4):
        shift = 0 if row % 2 else 2
        for column in range(-1, 5):
            x0 = column * 4 + shift
            shade = 3 + (sprite.random.random() < 0.3)
            for y in range(4):
                for x in range(4):
                    edge = y == 3 or x == 3
                    sprite.set(x0 + x, row * 4 + y, ramp, 1 if edge else shade + 1 if y == 0 or x == 0 else shade)
            sprite.set(x0, row * 4 + 3, ramp, 0)
    return sprite.image


def glass(name, ramp):
    sprite = Sprite(name)
    for i in range(16):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            sprite.set(x, y, ramp, 5 if (x == 0 or y == 0) and x < 15 and y < 15 else 2)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        sprite.set(x, y, ramp, 4)
    for x, y in ((3, 7), (4, 6), (5, 5), (6, 4), (7, 3), (4, 8), (5, 7), (10, 12), (11, 11), (12, 10)):
        sprite.pixels[x, y] = (226, 240, 246, 255)
    return sprite.image


def edge(name, ramp):
    """The narrow side of panes. Only the middle is ever seen."""
    sprite = Sprite(name)
    for y in range(16):
        for x in range(6, 10):
            sprite.set(x, y, ramp, (2, 5, 4, 2)[x - 6])
    return sprite.image


def steel_bars():
    sprite = Sprite("steel_bars")
    for x in (1, 5, 9, 13):
        for y in range(16):
            sprite.set(x, y, "steel", 5)
            sprite.set(x + 1, y, "steel", 2)
    for y in (2, 13):
        for x in range(16):
            sprite.set(x, y, "steel", 6)
            sprite.set(x, y + 1, "steel", 2)
    return sprite.image


def mesh_fence():
    sprite = Sprite("mesh_fence")
    for x in range(16):
        for y in range(16):
            if (x + y) % 4 == 0:
                sprite.set(x, y, "zinc", 5)
            elif (x - y) % 4 == 0:
                sprite.set(x, y, "zinc", 3)
    for x in range(16):
        sprite.set(x, 0, "steel", 6)
        sprite.set(x, 1, "steel", 2)
    return sprite.image


def steel_ladder():
    sprite = Sprite("steel_ladder")
    for x in (2, 12):
        for y in range(16):
            sprite.set(x, y, "steel", 5)
            sprite.set(x + 1, y, "steel", 2)
    for y in (2, 6, 10, 14):
        for x in range(4, 12):
            sprite.set(x, y, "steel", 6)
            sprite.set(x, y + 1, "steel", 3)
    return sprite.image


def door(top):
    sprite = Sprite(f"steel_door_{'top' if top else 'bottom'}")
    sprite.grain(0, 0, 15, 15, "steel", (3, 3, 4, 3), run=5)
    sprite.bevel(0, 0 if top else -1, 15, 16 if top else 15, "steel", 5, 1)
    if top:
        # A round window with a cross.
        for x in range(4, 12):
            for y in range(3, 11):
                away = (x - 7.5) ** 2 + (y - 6.5) ** 2
                if away < 8:
                    sprite.pixels[x, y] = (0, 0, 0, 0)
                elif away < 15:
                    sprite.set(x, y, "brass", 4 if x + y < 14 else 2)
        for i in range(5, 11):
            sprite.set(i, 6, "brass", 3)
    else:
        sprite.fill(3, 4, 12, 11, "steel", 2)
        sprite.bevel(3, 4, 12, 11, "steel", 1, 5)
        for x in range(4, 12, 2):
            sprite.set(x, 7, "yellow", 4)
            sprite.set(x + 1, 8, "yellow", 4)
    for y in ((13, 14) if top else (1, 2)):
        for x in (12, 13):
            sprite.set(x, y, "brass", 5 if x == 12 else 3)
    for x, y in ((1, 2), (1, 12)):
        sprite.set(x, y, "steel", 6)
        sprite.set(x + 1, y + 1, "steel", 1)
    return sprite.image


def trapdoor():
    sprite = Sprite("steel_trapdoor")
    sprite.grain(0, 0, 15, 15, "steel", (3, 3, 4, 3), run=5)
    sprite.bevel(0, 0, 15, 15, "steel", 5, 1)
    for y in (4, 7, 10):
        for x in range(3, 13):
            sprite.pixels[x, y] = (0, 0, 0, 0)
            sprite.set(x, y + 1, "steel", 6)
            sprite.set(x, y - 1, "steel", 1)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        sprite.rivet(x, y, "steel", 3)
    return sprite.image


def door_item():
    """The whole door, made narrower for the inventory."""
    whole = Image.new("RGBA", (16, 32))
    whole.paste(door(True), (0, 0))
    whole.paste(door(False), (0, 16))
    result = Image.new("RGBA", (16, 16))
    result.paste(whole.resize((8, 16), Image.BOX), (4, 0))
    pixels = result.load()
    for x in range(16):
        for y in range(16):
            r, g, b, a = pixels[x, y]
            pixels[x, y] = (r, g, b, 255) if a > 127 else (0, 0, 0, 0)
    return result


TEXTURES = {
    "industrial_bricks": industrial_bricks, "sooty_bricks": sooty_bricks, "concrete_panel": concrete_panel, "concrete_tiles": concrete_tiles,
    "checker_plate": checker_plate, "rusted_steel": rusted_steel,
    **{f"{metal}_tiles": (lambda metal=metal: tiles(f"{metal}_tiles", metal)) for metal in ("steel", "copper", "brass", "zinc")},
    "industrial_glass": lambda: glass("industrial_glass", "steel"), "brass_glass": lambda: glass("brass_glass", "brass"),
    "steel_edge": lambda: edge("steel_edge", "steel"), "brass_edge": lambda: edge("brass_edge", "brass"),
    "steel_bars": steel_bars, "mesh_fence": mesh_fence, "steel_ladder": steel_ladder,
    "steel_door_top": lambda: door(True), "steel_door_bottom": lambda: door(False), "steel_trapdoor": trapdoor, "steel_door_item": door_item,
    **{f"{name}_airframe": (lambda name=name: painted(name)) for name in COLOURS},
    **{f"{name}_envelope": (lambda name=name: aviation_art.envelope(f"{name}_envelope", f"dye_{name}")) for name in COLOURS if name not in OLD_ENVELOPES},
}

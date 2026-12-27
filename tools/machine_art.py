"""Textures of machines, shafts and everything else that moves. Uses the toolkit from pixelart.py."""
import math

from pixelart import RAMPS, Sprite


def beam(ramp, base=3):
    """Brushed bar with a light upper edge. Used for shafts, frames and rods in any material."""
    sprite = Sprite(f"beam_{ramp}")
    sprite.grain(0, 0, 15, 15, ramp, (base, base, base, base - 1, base + 1), run=5)
    for x in range(16):
        sprite.set(x, 0, ramp, base + 2)
        sprite.set(x, 15, ramp, base - 2)
    return sprite.image


def plate(ramp, base=3):
    """Flat sheet with a bevelled edge and a rivet in every corner."""
    sprite = Sprite(f"plate_{ramp}")
    sprite.grain(0, 0, 15, 15, ramp, (base, base, base, base + 1, base - 1), run=4)
    sprite.bevel(0, 0, 15, 15, ramp, base + 2, base - 2)
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
        sprite.rivet(x, y, ramp, base)
    return sprite.image


def planks():
    """Weathered boards with visible joints."""
    sprite = Sprite("planks")
    for board in range(4):
        y = board * 4
        sprite.grain(0, y, 15, y + 3, "timber", (3, 3, 4, 3, 2), run=6)
        for x in range(16):
            sprite.set(x, y, "timber", 5 if sprite.random.random() < 0.7 else 4)
            sprite.set(x, y + 3, "timber", 1)
        joint = (3, 11, 6, 14)[board]
        for dy in range(3):
            sprite.set(joint, y + dy, "timber", 1)
        sprite.set((joint + 2) % 16, y + 1, "steel", 2)
        sprite.set((joint + 13) % 16, y + 1, "steel", 2)
    return sprite.image


def fins(ramp):
    """Cooling fins: alternating ridges and deep gaps."""
    sprite = Sprite(f"fins_{ramp}")
    for y in range(16):
        shade = (5, 3, 0, 1)[y % 4]
        sprite.grain(0, y, 15, y, ramp, (shade, shade, max(0, shade - 1)), run=6)
    for y in range(16):
        sprite.set(0, y, ramp, 4)
        sprite.set(15, y, ramp, 2)
    return sprite.image


def vent(ramp):
    """Ventilation slots in a sheet."""
    sprite = Sprite(f"vent_{ramp}")
    sprite.grain(0, 0, 15, 15, ramp, (3, 3, 4), run=4)
    sprite.bevel(0, 0, 15, 15, ramp, 5, 1)
    for y in range(3, 13, 3):
        for x in range(3, 13):
            sprite.set(x, y, "carbon", 0)
            sprite.set(x, y + 1, ramp, 5)
    return sprite.image


def bearing(ramp):
    """A flange with a dark hole where the axle comes out."""
    sprite = Sprite(f"bearing_{ramp}")
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 7.5, y - 7.5)
            light = 1 if x + y < 14 else -1 if x + y > 16 else 0
            if distance < 3.4:
                sprite.set(x, y, "carbon", 0)
            elif distance < 4.6:
                sprite.set(x, y, "steel", 4 + light)
            elif distance < 7.9:
                sprite.set(x, y, ramp, 3 + light)
            else:
                sprite.set(x, y, ramp, 2)
    for angle in range(0, 360, 60):
        x = 7.5 + 6.1 * math.cos(math.radians(angle))
        y = 7.5 + 6.1 * math.sin(math.radians(angle))
        sprite.set(round(x), round(y), "steel", 6)
    return sprite.image


def dial(needle, warning=True):
    """Round instrument. The needle points to an angle in degrees, 0 is straight up."""
    sprite = Sprite(f"dial_{needle}")
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 7.5, y - 7.5)
            if distance < 5.6:
                sprite.set(x, y, "cloth", 6 if distance < 4.9 else 5)
            elif distance < 7.9:
                sprite.set(x, y, "brass", 5 if x + y < 13 else 3 if x + y < 19 else 2)
    for step in range(-4, 5):
        angle = math.radians(step * 30)
        ramp, shade = ("red", 3) if warning and step > 2 else ("carbon", 1)
        sprite.set(round(7.5 + 4.6 * math.sin(angle)), round(7.5 - 4.6 * math.cos(angle)), ramp, shade)
    for length in range(5):
        angle = math.radians(needle)
        sprite.set(round(7.5 + length * math.sin(angle)), round(7.5 - length * math.cos(angle)), "red", 2)
    sprite.fill(7, 7, 8, 8, "carbon", 2)
    return sprite.image


def winding():
    """Copper wire wound tightly around a core."""
    sprite = Sprite("winding")
    for x in range(16):
        for y in range(16):
            phase = (x + y // 5) % 3
            sprite.set(x, y, "copper", (5, 3, 1)[phase])
    return sprite.image


def firebox():
    """Cast iron door with a glowing grate."""
    sprite = Sprite("firebox")
    sprite.grain(0, 0, 15, 15, "carbon", (2, 2, 3), run=3)
    sprite.bevel(0, 0, 15, 15, "carbon", 5, 0)
    for y in range(4, 12):
        for x in range(3, 13):
            sprite.set(x, y, "glow", 1 + (y - 3) // 2 + sprite.random.randint(0, 1))
    for x in range(3, 13, 2):
        for y in range(4, 12):
            sprite.set(x, y, "carbon", 1)
    sprite.bevel(2, 3, 13, 12, "carbon", 4, 1)
    sprite.rivet(12, 13, "brass", 4)
    return sprite.image


def lamp(ramp, lit):
    """Small signal lamp in a metal ring."""
    sprite = Sprite(f"lamp_{ramp}")
    sprite.fill(0, 0, 15, 15, "steel", 2)
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 6.5, y - 6.5)
            if math.hypot(x - 7.5, y - 7.5) < 7:
                sprite.set(x, y, ramp, max(3, 6 - int(distance / 2.5)) if lit else max(0, 2 - int(distance / 5)))
    return sprite.image


def cloth():
    """Coarse canvas with a hem."""
    sprite = Sprite("cloth")
    for y in range(16):
        for x in range(16):
            sprite.set(x, y, "cloth", 4 + (1 if (x + y) % 2 else 0) - (1 if sprite.random.random() < 0.12 else 0))
    for i in range(16):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            sprite.set(x, y, "cloth", 2 if i % 3 else 3)
    return sprite.image


def wire():
    """Rubber insulation with a dull shine."""
    sprite = Sprite("wire")
    sprite.grain(0, 0, 15, 15, "rubber", (2, 2, 3, 2, 1), run=4)
    for x in range(16):
        sprite.set(x, 1, "rubber", 5)
        sprite.set(x, 9, "rubber", 4)
    return sprite.image


def cell():
    """Accumulator: dark case with a coloured charge strip."""
    sprite = Sprite("cell")
    sprite.grain(0, 0, 15, 15, "rubber", (3, 3, 4), run=4)
    sprite.bevel(0, 0, 15, 15, "rubber", 6, 1)
    sprite.fill(4, 3, 11, 12, "carbon", 0)
    for index, y in enumerate((11, 9, 7, 5)):
        for x in range(5, 11):
            sprite.set(x, y, "green", 5 - index // 2)
            sprite.set(x, y - 1, "green", 3)
    return sprite.image


def gear_selector():
    """Etched plate with six marks for the gears."""
    sprite = Sprite("gear_selector")
    sprite.grain(0, 0, 15, 15, "brass", (3, 3, 4), run=4)
    sprite.bevel(0, 0, 15, 15, "brass", 5, 1)
    for step in range(6):
        angle = math.radians(-75 + step * 30)
        x, y = round(7.5 + 5.2 * math.sin(angle)), round(8.5 - 5.2 * math.cos(angle))
        sprite.set(x, y, "carbon", 0)
    return sprite.image


def grindstone():
    """Coarse sandstone with embedded grains."""
    sprite = Sprite("grindstone")
    for y in range(16):
        for x in range(16):
            sprite.set(x, y, "cloth", sprite.random.choice((2, 2, 3, 3, 3, 4, 1)))
    for x in range(16):
        sprite.set(x, 0, "cloth", 4)
        sprite.set(x, 15, "cloth", 1)
    return sprite.image


def firebrick():
    """Dark heat-resistant bricks."""
    sprite = Sprite("firebrick")
    for y in range(16):
        for x in range(16):
            row = y // 4
            joint = y % 4 == 3 or (x + (4 if row % 2 else 0)) % 8 == 7
            if joint:
                sprite.set(x, y, "carbon", 1)
            else:
                shade = 3 + (1 if y % 4 == 0 else 0) - (1 if sprite.random.random() < 0.25 else 0)
                sprite.set(x, y, "bauxite", shade - 1)
    return sprite.image


def crafting_top():
    """Work surface with a three by three grid."""
    sprite = Sprite("crafting_top")
    sprite.grain(0, 0, 15, 15, "brass", (3, 3, 4, 3), run=4)
    sprite.bevel(0, 0, 15, 15, "brass", 5, 1)
    for i in range(3):
        for j in range(3):
            sprite.fill(2 + 4 * i, 2 + 4 * j, 5 + 4 * i - 1, 5 + 4 * j - 1, "carbon", 2)
            sprite.set(2 + 4 * i, 2 + 4 * j, "carbon", 1)
    return sprite.image


def slat():
    """Rubber strip with a grip pattern."""
    sprite = Sprite("slat")
    sprite.grain(0, 0, 15, 15, "rubber", (3, 3, 4), run=5)
    for x in range(16):
        for y in range(16):
            if (x + y) % 5 == 0:
                sprite.set(x, y, "rubber", 5)
            elif (x + y) % 5 == 1:
                sprite.set(x, y, "rubber", 1)
    return sprite.image


def tank_glass():
    """Clear pane with a metal edge, two reflections and marks for the filling level."""
    sprite = Sprite("tank_glass")
    for i in range(16):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            sprite.set(x, y, "steel", 5 if y == 0 or x == 0 else 2)
    for x, y in ((3, 4), (4, 3), (5, 2), (3, 5), (4, 4), (11, 13), (12, 12), (13, 11)):
        sprite.set(x, y, "duralumin", 6)
    for y in (4, 8, 12):
        sprite.set(13, y, "brass", 4)
        sprite.set(14, y, "brass", 4)
    return sprite.image


def liquid(ramp):
    """Calm surface with soft waves."""
    sprite = Sprite(f"liquid_{ramp}")
    for y in range(16):
        for x in range(16):
            wave = math.sin(x * math.pi / 4 + 2 * math.sin(y * math.pi / 8)) + math.sin(y * math.pi / 4 + x * math.pi / 8)
            sprite.set(x, y, ramp, 3 + (1 if wave > 0.9 else 0) + (1 if wave > 1.6 else 0) - (1 if wave < -1.1 else 0))
    return sprite.image


def arrow(ramp, turns):
    """Plate with one arrow for every direction in which items can leave: 0 is straight on, 1 right and 3 left."""
    sprite = Sprite(f"arrow_{ramp}")
    sprite.grain(0, 0, 15, 15, ramp, (3, 3, 2, 3), run=4)
    sprite.bevel(0, 0, 15, 15, ramp, 5, 1)
    head = [(0, -5), (-1, -4), (0, -4), (1, -4), (-2, -3), (-1, -3), (0, -3), (1, -3), (2, -3), (0, -2), (0, -1)]
    for turn in turns:
        for x, y in head:
            for _ in range(turn):
                x, y = -y, x
            sprite.fill(7 + x + (1 if x > 0 else 0), 7 + y + (1 if y > 0 else 0), 8 + x + (1 if x > 0 else 0), 8 + y + (1 if y > 0 else 0), "cloth", 6)
    sprite.fill(7, 7, 8, 8, "cloth", 6)
    return sprite.image


BLOCKS = {
    "slat": slat,
    "tank_glass": tank_glass,
    **{f"liquid_{ramp}": (lambda r=ramp: liquid(r)) for ramp in ("water", "glow", "green", "yellow", "zinc")},
    "arrow_split": lambda: arrow("blue", (0, 1, 3)),
    "arrow_merge": lambda: arrow("green", (0,)),
    "arrow_sort": lambda: arrow("brass", (0, 1, 3)),
    "arrow_flow": lambda: arrow("copper", (0,)),
    "grindstone": grindstone,
    "firebrick": firebrick,
    "crafting_top": crafting_top,
    **{f"beam_{ramp}": (lambda r=ramp: beam(r)) for ramp in ("timber", "brass", "copper", "carbon", "duralumin", "yellow")},
    **{f"plate_{ramp}": (lambda r=ramp: plate(r)) for ramp in ("steel", "copper", "brass", "carbon", "red", "blue", "green",
                                                               "purple")},
    "planks": planks,
    "fins_steel": lambda: fins("steel"),
    "vent_steel": lambda: vent("steel"),
    "bearing_brass": lambda: bearing("brass"),
    "bearing_timber": lambda: bearing("timber"),
    "dial_low": lambda: dial(-75),
    "dial_mid": lambda: dial(20),
    "winding": winding,
    "firebox": firebox,
    "lamp_red_on": lambda: lamp("red", True),
    "lamp_red_off": lambda: lamp("red", False),
    "cloth": cloth,
    "wire": wire,
    "cell": cell,
    "gear_selector": gear_selector,
}
assert all(len(ramp) == 7 for ramp in RAMPS.values())

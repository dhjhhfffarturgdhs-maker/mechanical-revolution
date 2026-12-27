"""Pixel art toolkit and all hand-drawn sprites of Mechanical Revolution.

Every texture is 16x16. Blocks are painted by small functions, items are drawn as character maps in which a
digit picks a shade from a colour ramp (0 = outline, 6 = highlight) and a dot is transparent. Light always comes
from the top left.
"""
import random
import zlib

from PIL import Image

RAMPS = {
    "steel": ["#1b2027", "#2e353f", "#454e5a", "#5f6a77", "#7e8a97", "#a6b1bc", "#d3dbe2"],
    "iron": ["#3a3a3c", "#5a5a5c", "#7d7d80", "#a0a0a2", "#c0c0c2", "#dcdcdd", "#f6f6f6"],
    "brass": ["#39230e", "#6b4518", "#966a26", "#be9138", "#dab553", "#f1d67f", "#fcf0bd"],
    "copper": ["#3c1a14", "#6d2f20", "#98482d", "#bd643f", "#d98358", "#efa981", "#fbd6b8"],
    "zinc": ["#27343a", "#42545c", "#5f757d", "#82999f", "#a9bdc1", "#cddadb", "#eff6f5"],
    "aluminium": ["#3f444c", "#626973", "#868e98", "#a9b0b9", "#c8cdd4", "#e2e6ea", "#fbfcfd"],
    "duralumin": ["#2f3b4d", "#4b5b72", "#6b7f98", "#8fa3ba", "#b3c4d6", "#d3e0ec", "#f5fafe"],
    "timber": ["#25160c", "#452a17", "#63401f", "#835a30", "#a07645", "#bd955f", "#d9b885"],
    "bauxite": ["#3a1810", "#67291a", "#8f4025", "#b45d35", "#d08256", "#e6aa82", "#f6d3b8"],
    "carbon": ["#0f1013", "#1a1c21", "#282b32", "#383d46", "#4d535e", "#6a717d", "#8f97a3"],
    "yellow": ["#5a3d06", "#8f630c", "#c78c14", "#eab427", "#f9d24e", "#fde58c", "#fff5cf"],
    "glow": ["#7a3f0a", "#b8661a", "#e8952f", "#fcc251", "#ffe08a", "#fff1bf", "#fffdf0"],
    "glass": ["#3b3a31", "#57564a", "#75735f", "#959279", "#b3b096", "#cfccb6", "#ebe9da"],
    "red": ["#2e0d0c", "#571714", "#84241d", "#b13629", "#cf5440", "#e58168", "#f7bda8"],
    "blue": ["#0f1c33", "#1b3257", "#284d80", "#3a6ca8", "#5b8fc8", "#8db6de", "#c9def0"],
    "green": ["#11240f", "#1f4019", "#336327", "#4c8839", "#6fab55", "#9ccb82", "#d0eabf"],
    "purple": ["#1f1230", "#38215a", "#573485", "#7a4eae", "#9d74cd", "#c2a4e2", "#e6d7f4"],
    "cloth": ["#6b5b45", "#8d7b60", "#ac9a7c", "#c8b898", "#dccfb3", "#ebe1cb", "#f8f3e6"],
    "rubber": ["#0d0e10", "#16181b", "#202327", "#2b2f35", "#383d44", "#484e57", "#5d646e"],
    "water": ["#12304a", "#1b4668", "#275f8a", "#3a7dad", "#5c9dc9", "#8bbfe0", "#c6e2f3"],
    "cardboard": ["#46301d", "#6b4b2e", "#8d6841", "#ab8456", "#c49f6f", "#d8ba8d", "#ecd6b2"],
}


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


class Sprite:
    """A 16x16 canvas with a repeatable random generator."""

    def __init__(self, name, fill=None):
        self.image = Image.new("RGBA", (16, 16), fill or (0, 0, 0, 0))
        self.pixels = self.image.load()
        self.random = random.Random(zlib.crc32(name.encode()))

    def set(self, x, y, ramp, shade):
        if 0 <= x < 16 and 0 <= y < 16:
            self.pixels[x, y] = rgb(RAMPS[ramp][max(0, min(6, shade))])

    def fill(self, x0, y0, x1, y1, ramp, shade):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, ramp, shade)

    def grain(self, x0, y0, x1, y1, ramp, shades, run=3):
        """Short horizontal strokes, like brushed metal."""
        for y in range(y0, y1 + 1):
            x = x0
            while x <= x1:
                shade = self.random.choice(shades)
                for _ in range(self.random.randint(1, run)):
                    if x <= x1:
                        self.set(x, y, ramp, shade)
                        x += 1

    def bevel(self, x0, y0, x1, y1, ramp, light, dark):
        """Raised edge: light at the top and left, dark at the bottom and right."""
        for x in range(x0, x1 + 1):
            self.set(x, y0, ramp, light)
            self.set(x, y1, ramp, dark)
        for y in range(y0, y1 + 1):
            self.set(x0, y, ramp, light)
            self.set(x1, y, ramp, dark)
        self.set(x1, y0, ramp, (light + dark) // 2)
        self.set(x0, y1, ramp, (light + dark) // 2)

    def rivet(self, x, y, ramp, base):
        """A 2x2 rivet head with a highlight and a shadow."""
        self.set(x, y, ramp, base + 2)
        self.set(x + 1, y, ramp, base + 1)
        self.set(x, y + 1, ramp, base + 1)
        self.set(x + 1, y + 1, ramp, base - 2)

    def draw(self, rows, *ramps):
        """Draws a character map. Digits use the first ramp, letters a-g the second and A-G the third."""
        for y, row in enumerate(rows):
            for x, char in enumerate(row):
                if char.isdigit():
                    self.set(x, y, ramps[0], int(char))
                elif "a" <= char <= "g":
                    self.set(x, y, ramps[1], ord(char) - ord("a"))
                elif "A" <= char <= "G":
                    self.set(x, y, ramps[2], ord(char) - ord("A"))
        return self


# ---------------------------------------------------------------------------------------------------- blocks

def ore_overlay(name, ramp, spots):
    sprite = Sprite(name)
    for x, y, shape in spots:
        for dy, row in enumerate(shape):
            for dx, char in enumerate(row):
                if char != ".":
                    sprite.set(x + dx, y + dy, ramp, int(char))
    return sprite.image


CRYSTAL = ["..5..", ".563.", "54432", ".321.", "..1.."]
SMALL_CRYSTAL = [".5.", "643", ".2."]
NODULE = [".44.", "4553", "4432", ".22."]
SMALL_NODULE = ["54", "42"]


def zinc_ore_overlay():
    return ore_overlay("zinc_ore", "zinc", [(1, 1, CRYSTAL), (9, 3, SMALL_CRYSTAL), (11, 8, CRYSTAL), (4, 9, CRYSTAL),
                                            (1, 13, SMALL_CRYSTAL), (12, 0, ["5.", "43"]), (8, 13, ["54", "32"])])


def bauxite_ore_overlay():
    return ore_overlay("bauxite_ore", "bauxite", [(2, 1, NODULE), (9, 2, NODULE), (6, 6, SMALL_NODULE), (1, 8, NODULE),
                                                  (11, 9, NODULE), (6, 11, NODULE), (13, 5, SMALL_NODULE),
                                                  (3, 13, SMALL_NODULE), (13, 14, SMALL_NODULE), (6, 0, ["54"])])


def raw_block(name, ramp):
    """Loosely packed chunks of raw material."""
    sprite = Sprite(name)
    sprite.fill(0, 0, 15, 15, ramp, 1)
    centres = [(2, 2), (7, 1), (12, 2), (4, 6), (10, 6), (15, 6), (1, 10), (7, 10), (13, 11), (4, 14), (10, 15), (15, 15)]
    for cx, cy in centres:
        cx += sprite.random.randint(0, 1)
        for y in range(-3, 4):
            for x in range(-3, 4):
                distance = (x * x + y * y) ** 0.5 * 1.25
                if distance < 3.6:
                    shade = 4 - (x + y + 3) // 3 + (1 if distance < 1.2 else 0)
                    sprite.set((cx + x) % 16, (cy + y) % 16, ramp, max(2, min(5, shade)))
                elif distance < 4.2 and sprite.random.random() < 0.5:
                    sprite.set((cx + x) % 16, (cy + y) % 16, ramp, 1)
    return sprite.image


def zinc_block():
    """Cast slab with the crystalline 'spangle' of galvanised metal."""
    sprite = Sprite("zinc_block")
    sprite.fill(0, 0, 15, 15, "zinc", 4)
    for _ in range(16):
        x, y = sprite.random.randint(1, 13), sprite.random.randint(1, 13)
        shade = sprite.random.choice([3, 5])
        for dx, dy in sprite.random.choice([((0, 0), (1, 0), (0, 1)), ((0, 0), (1, 1), (1, 0)), ((0, 0), (0, 1), (-1, 1))]):
            sprite.set(x + dx, y + dy, "zinc", shade)
    sprite.bevel(0, 0, 15, 15, "zinc", 6, 1)
    sprite.bevel(1, 1, 14, 14, "zinc", 5, 2)
    return sprite.image


def brass_block():
    """Polished plate with an engraved diamond."""
    sprite = Sprite("brass_block")
    sprite.grain(0, 0, 15, 15, "brass", [4, 4, 4, 4, 3], run=2)
    sprite.bevel(0, 0, 15, 15, "brass", 6, 1)
    sprite.bevel(1, 1, 14, 14, "brass", 5, 2)
    for i in range(5):
        sprite.set(7 - i, 3 + i, "brass", 2)
        sprite.set(8 + i, 3 + i, "brass", 2)
        sprite.set(3 + i, 8 + i, "brass", 6)
        sprite.set(12 - i, 8 + i, "brass", 6)
    for y in range(5, 11):
        reach = min(y - 4, 11 - y)
        for x in range(8 - reach, 8 + reach):
            sprite.set(x, y, "brass", 5 if y < 8 else 4)
    sprite.rivet(7, 7, "brass", 3)
    return sprite.image


def steel_block():
    """Heavy armour plate with four bolts."""
    sprite = Sprite("steel_block")
    sprite.grain(0, 0, 15, 15, "steel", [3, 3, 4, 3])
    sprite.bevel(0, 0, 15, 15, "steel", 5, 1)
    sprite.bevel(3, 3, 12, 12, "steel", 2, 5)
    sprite.grain(4, 4, 11, 11, "steel", [4, 4, 3, 4])
    for x in (1, 13):
        for y in (1, 13):
            sprite.rivet(x, y, "steel", 4)
    return sprite.image


def duralumin_block():
    """Anodised light metal with a diagonal sheen."""
    sprite = Sprite("duralumin_block")
    for y in range(16):
        for x in range(16):
            band = (x + y) % 16
            shade = 5 if band in (3, 4, 5) else 4 if band in (2, 6, 7, 11) else 3
            sprite.set(x, y, "duralumin", shade)
    sprite.bevel(0, 0, 15, 15, "duralumin", 6, 1)
    sprite.bevel(1, 1, 14, 14, "duralumin", 5, 2)
    return sprite.image


def casing_frame(ramp):
    """Beams of a machine casing."""
    sprite = Sprite("frame_" + ramp)
    if ramp == "timber":
        for y in range(16):
            shade = [4, 5, 4, 3, 4, 4, 3, 4, 5, 4, 3, 4, 4, 3, 4, 3][y]
            for x in range(16):
                sprite.set(x, y, ramp, shade - (1 if sprite.random.random() < 0.12 else 0))
        sprite.bevel(0, 0, 15, 15, ramp, 5, 1)
    else:
        sprite.grain(0, 0, 15, 15, ramp, [3, 4, 4])
        sprite.bevel(0, 0, 15, 15, ramp, 6, 1)
    for x in (0, 14):
        for y in (0, 14):
            sprite.rivet(x, y, "steel" if ramp in ("timber", "steel") else ramp, 4)
    return sprite.image


def casing_panel(ramp):
    """Recessed panel between the beams; each tier has its own pattern."""
    sprite = Sprite("panel_" + ramp)
    if ramp == "timber":
        for board in range(4):
            x0 = board * 4
            for y in range(16):
                for x in range(4):
                    shade = 3 if (y + board * 5) % 7 else 2
                    if sprite.random.random() < 0.18:
                        shade -= 1
                    sprite.set(x0 + x, y, ramp, [shade + 1, shade, shade, 1][x])
        return sprite.image

    if ramp == "copper":
        # Sheet with pressed crosswise beads, which keep thin metal from buckling.
        sprite.fill(0, 0, 15, 15, ramp, 3)
        for i in range(2, 14):
            for x in (i, 15 - i):
                sprite.set(x, i, ramp, 5)
                sprite.set(x, i + 1, ramp, 1)
        for x, y in ((7, 3), (7, 11), (3, 7), (11, 7)):
            sprite.rivet(x, y, ramp, 3)
        return sprite.image

    sprite.grain(0, 0, 15, 15, ramp, [2, 3, 3, 3])
    if ramp == "steel":
        # Cooling louvres.
        for y in range(4, 13, 3):
            sprite.fill(4, y, 11, y, ramp, 0)
            sprite.fill(4, y + 1, 11, y + 1, ramp, 5)
    else:
        # Engraved cogwheel.
        gear = gear_mask(6.4, 5.0, 8, 1.9)
        for y in range(16):
            for x in range(16):
                if gear[y][x]:
                    inside_light = not gear[y - 1][x] or not gear[y][x - 1]
                    inside_dark = not gear[min(15, y + 1)][x] or not gear[y][min(15, x + 1)]
                    sprite.set(x, y, ramp, 1 if inside_light else 5 if inside_dark else 4)
    return sprite.image


def gear_mask(outer, root, teeth, hole, phase=0.0):
    """Which pixels of a 16x16 grid are covered by a cogwheel."""
    import math
    mask = [[False] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            covered = 0
            for sy in range(4):
                for sx in range(4):
                    dx, dy = x + (sx + 0.5) / 4 - 8, y + (sy + 0.5) / 4 - 8
                    radius = math.hypot(dx, dy)
                    angle = (math.atan2(dy, dx) / (2 * math.pi) * teeth + phase) % 1.0
                    limit = outer if angle < 0.5 else root
                    covered += hole < radius < limit
            mask[y][x] = covered >= 8
    return mask


def riveted_steel():
    """Hull plates laid like bricks, one rivet in every corner."""
    sprite = Sprite("riveted_steel")
    for x0, y0, x1, y1 in ((0, 0, 7, 7), (8, 0, 15, 7), (-4, 8, 3, 15), (4, 8, 11, 15), (12, 8, 19, 15)):
        tone = sprite.random.choice([3, 4])
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                shade = tone if sprite.random.random() < 0.9 else 7 - tone
                if y == y0 or x == x0:
                    shade = 5
                if y == y1 or x == x1:
                    shade = 1
                sprite.set(x, y, "steel", shade)
        for x in (x0 + 2, x1 - 2):
            for y in (y0 + 2, y1 - 2):
                sprite.set(x, y, "steel", 6)
                sprite.set(x, y + 1, "steel", 1)
    return sprite.image


def corrugated_steel():
    """Wavy galvanised sheet, seen from the side."""
    sprite = Sprite("corrugated_steel")
    wave = [2, 3, 5, 6, 5, 4, 3, 2]
    for y in range(16):
        for x in range(16):
            shade = wave[x % 8]
            if sprite.random.random() < 0.05:
                shade -= 1
            sprite.set(x, y, "zinc" if y % 16 else "steel", shade)
    for x in range(16):
        sprite.set(x, 0, "zinc", min(6, wave[x % 8] + 1))
        sprite.set(x, 15, "zinc", max(0, wave[x % 8] - 2))
    return sprite.image


def corrugated_steel_end():
    """The wavy edge of the sheet seen from above."""
    sprite = Sprite("corrugated_steel_end")
    sprite.fill(0, 0, 15, 15, "steel", 1)
    height = [0, 1, 2, 2, 2, 1, 0, 0]
    for band in range(0, 16, 4):
        for x in range(16):
            y = band + 2 - height[x % 8]
            sprite.set(x, y % 16, "zinc", 5)
            sprite.set(x, (y + 1) % 16, "zinc", 3)
    return sprite.image


def hazard_block():
    sprite = Sprite("hazard_block")
    for y in range(16):
        for x in range(16):
            stripe = (x + y) % 16
            if stripe < 8:
                shade = [3, 4, 4, 4, 4, 4, 3, 2][stripe]
                if sprite.random.random() < 0.08:
                    shade -= 1
                sprite.set(x, y, "yellow", shade)
            else:
                sprite.set(x, y, "carbon", 2 if sprite.random.random() < 0.8 else 3)
    for x in range(16):
        for y, shade in ((0, 5), (15, 1)):
            ramp = "yellow" if (x + y) % 16 < 8 else "carbon"
            sprite.set(x, y, ramp, shade if ramp == "yellow" else shade // 2 + 1)
    for x in (2, 12):
        for y in (2, 12):
            sprite.rivet(x, y, "steel", 4)
    return sprite.image


def duralumin_panel():
    """Aircraft skin: overlapping sheets with flush rivets."""
    sprite = Sprite("duralumin_panel")
    sprite.grain(0, 0, 15, 15, "duralumin", [4, 4, 5, 4], run=5)
    for x in range(16):
        sprite.set(x, 0, "duralumin", 6)
        sprite.set(x, 15, "duralumin", 2)
        sprite.set(x, 14, "duralumin", 3)
    for y in range(16):
        sprite.set(15, y, "duralumin", 2)
        sprite.set(0, y, "duralumin", 5)
    for x in range(2, 15, 3):
        sprite.set(x, 2, "duralumin", 2)
        sprite.set(x, 12, "duralumin", 2)
    for y in (5, 9):
        sprite.set(2, y, "duralumin", 2)
        sprite.set(13, y, "duralumin", 2)
    return sprite.image


def steel_beam():
    """Material of grates, trusses and lamp cages. Thin bars use its top left corner, which carries the lit edge."""
    sprite = Sprite("steel_beam")
    sprite.fill(0, 0, 15, 15, "steel", 3)
    for _ in range(26):
        sprite.set(sprite.random.randint(1, 15), sprite.random.randint(1, 15), "steel", sprite.random.choice([2, 4]))
    for i in range(16):
        sprite.set(i, 0, "steel", 5)
        sprite.set(0, i, "steel", 5)
    return sprite.image


def lamp_glass(lit):
    sprite = Sprite("lamp_glass")
    ramp = "glow" if lit else "glass"
    for y in range(16):
        for x in range(16):
            distance = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            shade = (6 if distance < 3 else 5 if distance < 5.5 else 4 if distance < 8 else 3) - (0 if lit else 2)
            if not lit and x + y in (6, 7) and distance < 7:
                shade += 2
            sprite.set(x, y, ramp, shade)
    return sprite.image


BLOCKS = {
    "zinc_ore_overlay": zinc_ore_overlay,
    "bauxite_ore_overlay": bauxite_ore_overlay,
    "raw_zinc_block": lambda: raw_block("raw_zinc_block", "zinc"),
    "raw_bauxite_block": lambda: raw_block("raw_bauxite_block", "bauxite"),
    "zinc_block": zinc_block,
    "brass_block": brass_block,
    "steel_block": steel_block,
    "duralumin_block": duralumin_block,
    **{f"{tier}_casing_frame": (lambda t=tier: casing_frame(t)) for tier in ("timber", "copper", "steel", "brass")},
    **{f"{tier}_casing_panel": (lambda t=tier: casing_panel(t)) for tier in ("timber", "copper", "steel", "brass")},
    "riveted_steel": riveted_steel,
    "corrugated_steel": corrugated_steel,
    "corrugated_steel_end": corrugated_steel_end,
    "hazard_block": hazard_block,
    "duralumin_panel": duralumin_panel,
    "steel_beam": steel_beam,
    "industrial_lamp_off": lambda: lamp_glass(False),
    "industrial_lamp_on": lambda: lamp_glass(True),
}


# ----------------------------------------------------------------------------------------------------- items

INGOT = """
................
................
................
................
...0000000000...
..055555555550..
..056666666640..
.05533333333440.
.05532222225440.
0445555555555430
0322222222222220
0333333333332210
0322222222222110
.00000000000000.
................
................""".split()

NUGGET = """
................
................
................
................
................
......0000......
.....056640.....
....05655430....
....04554320....
....03443210....
.....032210.....
......0000......
................
................
................
................""".split()

PLATE = """
................
................
................
.....0000000000.
....06666666650.
....06155551540.
...06555555540..
...06555555540..
..06555555540...
..06155551540...
.04444444430....
.02222222210....
.00000000000....
................
................
................""".split()

DUST = """
................
................
................
................
......000.......
....0055400.....
...055c55540....
..05d555554500..
..0555c5555d540.
.0545555d555430.
.05d555455c4430.
0555c5554554d320
045555d544c33210
0334455443322210
.00000000000000.
................""".split()

WOODEN_GEAR = """
......000.......
..00.05540.00...
.0540054400540..
.05550555055430.
..055566555430..
.00566444455400.
0555544002445540
0554640..0245430
0444440..0234430
0033442002344300
..055444444430..
.05444044304430.
.0330.04430.030.
..00..03320..0..
......0000......
................""".split()

RAW_ZINC = """
................
.......00.......
......0560......
......0564000...
...0000553560...
..056005435640..
..05640543554300
.0055430435443p0
.05054304354320.
05640430434320..
0564303234320...
.0553022343200..
..04430234320...
...033202330....
....000.000.....
................""".replace("p", "2").split()

RAW_BAUXITE = """
................
................
.....0000.......
....056650000...
...0565543566400
...0555432655430
..0055432555432.
.0560443p2443p0.
0565400320332200
0555430055000...
.0443p0566504000
.00432055430560.
..0p000443p05430
...0..00p2004320
........00..000.
................""".replace("p", "2").split()

ROD = """
................
.............00.
............0540
...........05430
..........05430.
.........05430..
........05430...
.......05430....
......05430.....
.....05430......
....05430.......
...05430........
..05430.........
.05430..........
.0330...........
..00............""".split()

RIVETS = """
................
................
...000..........
..05640..000....
..04430.05640...
...030..04430...
...030...030....
...020...030....
....0....020....
.....000..0.....
....05640...000.
....04430..05640
.....030...04430
.....030....030.
.....020....020.
......0......0..""".split()

COIL = """
................
.............gg.
............gfe.
.........00gfe..
........0540e...
.......056430...
......05430540..
.....05430056430
....0543005430..
...0540056430...
...03005430.....
....05643000....
...efe430.......
..gfe000........
.gfe............
.ee.............""".split()

HAMMER = """
................
......00........
.....0540.......
....056540......
...05665540.....
..0566555430....
.056655554320...
.0455554443200..
..04554432d0....
...04443cd0b....
....0332bcab....
.....00.abcb....
.........abcb...
..........abcb..
...........abcb.
............aba.""".split()

WRENCH = """
................
.........000....
........0560....
.......0560.....
.......0550..00.
.......055400560
.......055555550
........05555540
.......055444300
......055400000.
.....0554cb.....
....0554cba.....
...dfccba.......
..dfccba........
.dfccba.........
..bba...........""".split()


def metal_gear(ramp, hub):
    """A cogwheel with eight teeth, a turned ring and a bushing of another metal."""
    sprite = Sprite("gear")
    gear = gear_mask(7.35, 5.3, 8, 0.0, phase=0.25)
    for y in range(16):
        for x in range(16):
            if gear[y][x]:
                sprite.set(x, y, ramp, 5 if x + y < 11 else 4 if x + y < 19 else 3)
            elif any(0 <= x + dx < 16 and 0 <= y + dy < 16 and gear[y + dy][x + dx]
                     for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                sprite.set(x, y, ramp, 0)
    for y in range(16):
        for x in range(16):
            distance = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 3.3 < distance < 4.2:
                sprite.set(x, y, ramp, 2 if x + y < 15 else 6)
            elif distance < 2.4:
                sprite.set(x, y, ramp, 0)
    sprite.rivet(7, 7, hub, 4)
    return sprite.image


def item(rows, *ramps):
    return Sprite("item").draw(rows, *ramps).image


ITEMS = {
    "raw_zinc": lambda: item(RAW_ZINC, "zinc"),
    "raw_bauxite": lambda: item(RAW_BAUXITE, "bauxite"),
    **{f"{metal}_ingot": (lambda m=metal: item(INGOT, m)) for metal in
       ("zinc", "aluminium", "brass", "steel", "duralumin")},
    **{f"{metal}_nugget": (lambda m=metal: item(NUGGET, m)) for metal in ("zinc", "brass", "steel")},
    **{f"{metal}_plate": (lambda m=metal: item(PLATE, m)) for metal in
       ("iron", "copper", "brass", "steel", "duralumin")},
    "brass_blend": lambda: item(DUST, "copper", "zinc"),
    "steel_blend": lambda: item(DUST, "carbon", "iron"),
    "duralumin_blend": lambda: item(DUST, "aluminium", "copper"),
    "wooden_gear": lambda: item(WOODEN_GEAR, "timber"),
    "brass_gear": lambda: metal_gear("brass", "steel"),
    "steel_gear": lambda: metal_gear("steel", "brass"),
    "steel_rod": lambda: item(ROD, "steel"),
    "rivets": lambda: item(RIVETS, "steel"),
    "copper_coil": lambda: item(COIL, "copper", "steel"),
    "forge_hammer": lambda: item(HAMMER, "steel", "timber"),
    "wrench": lambda: item(WRENCH, "steel", "bauxite"),
}


def check():
    """Every character map has to be exactly 16x16."""
    for name, rows in globals().items():
        if name.isupper() and isinstance(rows, list) and rows and isinstance(rows[0], str) and len(rows) > 8:
            assert len(rows) == 16, f"{name} has {len(rows)} rows"
            for index, row in enumerate(rows):
                assert len(row) == 16, f"{name} row {index} has {len(row)} columns: {row}"


check()

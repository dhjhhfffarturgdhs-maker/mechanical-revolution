"""Textures of aircraft parts. Uses the toolkit from pixelart.py."""
import math

from pixelart import Sprite

ENVELOPES = {"envelope": "cloth", "red_envelope": "red", "yellow_envelope": "yellow", "blue_envelope": "blue"}


def airframe(stripe=True):
    """Light alloy sheets with a rivet line along every seam and a painted stripe at the sides."""
    sprite = Sprite("airframe")
    sprite.grain(0, 0, 15, 15, "duralumin", (4, 4, 4, 5, 3), run=6)
    for i in range(16):
        sprite.set(i, 0, "duralumin", 6)
        sprite.set(i, 15, "duralumin", 2)
        sprite.set(0, i, "duralumin", 5)
        sprite.set(15, i, "duralumin", 2)
    for i in range(1, 15, 3):
        sprite.set(i, 2, "duralumin", 2)
        sprite.set(i, 1, "duralumin", 6)
        sprite.set(i, 13, "duralumin", 2)
    for x in range(16 if stripe else 0):
        sprite.set(x, 7, "red", 3)
        sprite.set(x, 8, "red", 2)
    return sprite.image


def wing_skin():
    """Painted wing: pale sheets, the ribs below show as fine lines of rivets."""
    sprite = Sprite("wing_skin")
    sprite.grain(0, 0, 15, 15, "aluminium", (5, 5, 5, 6, 4), run=5)
    for y in range(16):
        sprite.set(0, y, "aluminium", 3)
        sprite.set(15, y, "aluminium", 4)
        if y % 3 == 1:
            sprite.set(4, y, "aluminium", 2)
            sprite.set(11, y, "aluminium", 2)
    for x in range(16):
        sprite.set(x, 0, "aluminium", 6)
        sprite.set(x, 15, "aluminium", 3)
    return sprite.image


def flap_skin():
    """Movable surfaces carry a red stripe, so that everybody keeps their fingers away."""
    sprite = Sprite("flap_skin")
    sprite.grain(0, 0, 15, 15, "aluminium", (4, 5, 5, 5, 4), run=5)
    for x in range(16):
        for y in (3, 4):
            sprite.set(x, y, "red", 4 if (x + y) % 7 else 3)
        sprite.set(x, 0, "aluminium", 3)
        sprite.set(x, 15, "aluminium", 2)
        if x % 4 == 2:
            sprite.set(x, 9, "aluminium", 2)
    return sprite.image


def window():
    """Clear canopy glass in a light frame."""
    sprite = Sprite("aircraft_window")
    for i in range(16):
        for x, y, shade in ((i, 0, 6), (i, 15, 2), (0, i, 5), (15, i, 2)):
            sprite.set(x, y, "duralumin", shade)
    for x, y in ((3, 6), (4, 5), (5, 4), (6, 3), (3, 7), (4, 6), (10, 13), (11, 12), (12, 11), (13, 10)):
        sprite.set(x, y, "duralumin", 6)
    return sprite.image


def instruments():
    """Three round instruments, a row of lamps and switches."""
    sprite = Sprite("instruments")
    sprite.grain(0, 0, 15, 15, "carbon", (2, 2, 3), run=3)
    sprite.bevel(0, 0, 15, 15, "carbon", 5, 0)
    for index, (cx, needle) in enumerate(((3, 40), (8, -60), (13, 150))):
        for y in range(16):
            for x in range(16):
                distance = math.hypot(x - cx, y - 5)
                if distance < 2.1:
                    sprite.set(x, y, "carbon", 0)
                elif distance < 2.9:
                    sprite.set(x, y, "aluminium", 4)
        sprite.set(cx, 5, "cloth", 6)
        sprite.set(round(cx + 1.4 * math.sin(math.radians(needle))), round(5 - 1.4 * math.cos(math.radians(needle))), "cloth", 6)
    for x, ramp, shade in ((2, "green", 5), (4, "green", 5), (6, "yellow", 4), (8, "red", 4), (10, "carbon", 5), (12, "carbon", 5)):
        sprite.set(x, 10, ramp, shade)
    for x in range(2, 14, 2):
        sprite.set(x, 12, "aluminium", 5)
        sprite.set(x, 13, "aluminium", 2)
    return sprite.image


def leather():
    """Seat cushion with seams and buttons."""
    sprite = Sprite("leather")
    sprite.grain(0, 0, 15, 15, "timber", (3, 3, 2, 3), run=3)
    sprite.bevel(0, 0, 15, 15, "timber", 4, 1)
    for i in range(1, 15):
        sprite.set(5, i, "timber", 1)
        sprite.set(10, i, "timber", 1)
    for y in (4, 11):
        for x in (3, 8, 12):
            sprite.set(x, y, "timber", 5)
            sprite.set(x, y + 1, "timber", 1)
    return sprite.image


def tyre():
    """Profile of a rubber tyre."""
    sprite = Sprite("tyre")
    for y in range(16):
        for x in range(16):
            sprite.set(x, y, "rubber", 1 if y % 4 == 0 or (x + (y // 4 % 2) * 4) % 8 == 0 else 3)
    return sprite.image


def wheel_side():
    """Tyre with an alloy rim."""
    sprite = Sprite("wheel_side")
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 7.5, y - 7.5)
            light = 1 if x + y < 14 else -1 if x + y > 16 else 0
            if distance < 1.6:
                sprite.set(x, y, "carbon", 1)
            elif distance < 4.4:
                sprite.set(x, y, "aluminium", 4 + light)
            else:
                sprite.set(x, y, "rubber", 2 if distance < 6.8 else 3 + light)
    for angle in range(0, 360, 72):
        sprite.set(round(7.5 + 3 * math.cos(math.radians(angle))), round(7.5 + 3 * math.sin(math.radians(angle))), "carbon", 1)
    return sprite.image


def turbine_front():
    """Air intake with fan blades around a cone."""
    sprite = Sprite("turbine_front")
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            distance = math.hypot(dx, dy)
            if distance < 2.2:
                sprite.set(x, y, "aluminium", 5 if x + y < 15 else 3)
            elif distance < 6.8:
                phase = (math.degrees(math.atan2(dy, dx)) + distance * 9) % 36
                sprite.set(x, y, "steel", 4 if phase < 14 else 1)
            else:
                sprite.set(x, y, "duralumin", 5 if x + y < 14 else 3)
    return sprite.image


def turbine_back():
    """Hot exhaust nozzle."""
    sprite = Sprite("turbine_back")
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 7.5, y - 7.5)
            if distance < 3:
                sprite.set(x, y, "carbon", 0)
            elif distance < 4.4:
                sprite.set(x, y, "glow", 1)
            elif distance < 6.8:
                sprite.set(x, y, "carbon", 2 + (int(distance * 3) % 2))
            else:
                sprite.set(x, y, "steel", 3)
    return sprite.image


def blade():
    """Dark blade with a light leading edge."""
    sprite = Sprite("blade")
    sprite.grain(0, 0, 15, 15, "carbon", (2, 2, 3, 2), run=6)
    for i in range(16):
        sprite.set(i, 0, "carbon", 5)
        sprite.set(i, 15, "carbon", 1)
        sprite.set(0, i, "carbon", 4)
    return sprite.image


def cowling():
    """Engine cover with slots for the cooling air."""
    sprite = Sprite("cowling")
    sprite.grain(0, 0, 15, 15, "duralumin", (4, 4, 3, 5), run=5)
    sprite.bevel(0, 0, 15, 15, "duralumin", 6, 2)
    for y in (4, 7, 10):
        for x in range(4, 12):
            sprite.set(x, y, "carbon", 1)
            sprite.set(x, y + 1, "duralumin", 6)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        sprite.set(x, y, "duralumin", 2)
    return sprite.image


def fuel_tank():
    """Red drum with a white field and a black drop."""
    sprite = Sprite("fuel_tank")
    sprite.grain(0, 0, 15, 15, "red", (3, 3, 4, 3), run=5)
    for x in range(16):
        sprite.set(x, 0, "red", 5)
        sprite.set(x, 15, "red", 1)
    sprite.fill(5, 3, 10, 12, "cloth", 6)
    for y, (a, b) in enumerate(((7, 8), (7, 8), (6, 9), (6, 9), (6, 9), (7, 8))):
        for x in range(a, b + 1):
            sprite.set(x, y + 5, "carbon", 1)
    return sprite.image


def envelope(name, ramp):
    """Rubberised cloth: two seams with stitches and soft folds."""
    sprite = Sprite(name)
    sprite.grain(0, 0, 15, 15, ramp, (4, 4, 4, 5, 3) if ramp != "cloth" else (5, 5, 5, 6, 4), run=4)
    low = 2 if ramp != "cloth" else 3
    for i in range(16):
        sprite.set(i, 0, ramp, low + 3)
        sprite.set(i, 15, ramp, low)
        sprite.set(0, i, ramp, low + 2)
        sprite.set(15, i, ramp, low)
        if i % 3 == 1:
            sprite.set(i, 13, ramp, low)
            sprite.set(13, i, ramp, low)
    return sprite.image


BLOCKS = {"airframe": airframe, "airframe_top": lambda: airframe(False), "wing_skin": wing_skin, "flap_skin": flap_skin, "aircraft_window": window, "instruments": instruments,
          "leather": leather, "tyre": tyre, "wheel_side": wheel_side, "turbine_front": turbine_front, "turbine_back": turbine_back,
          "blade": blade, "cowling": cowling, "fuel_tank": fuel_tank,
          **{name: (lambda n=name, r=ramp: envelope(n, r)) for name, ramp in ENVELOPES.items()}}

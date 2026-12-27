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


ITEMS = {
    "tachometer": tachometer,
    "sail": sail,
    "biofuel_bucket": lambda: bucket("green"),
    "lubricant_bucket": lambda: bucket("yellow"),
}

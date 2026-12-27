"""Draws the background of the machine window and its small symbols on one 256x256 sheet."""
from PIL import Image

from pixelart import RAMPS, rgb


class Sheet:
    def __init__(self):
        self.image = Image.new("RGBA", (256, 256), (0, 0, 0, 0))

    def fill(self, x, y, width, height, ramp, shade):
        self.image.paste(rgb(RAMPS[ramp][shade]), (x, y, x + width, y + height))

    def frame(self, x, y, width, height, ramp, light, middle, dark):
        self.fill(x, y, width, height, ramp, middle)
        self.fill(x, y, width, 1, ramp, light)
        self.fill(x, y, 1, height, ramp, light)
        self.fill(x, y + height - 1, width, 1, ramp, dark)
        self.fill(x + width - 1, y, 1, height, ramp, dark)

    def slot(self, x, y, ramp, dark, inside, light):
        """A recess of 18 pixels: dark at the top and left, light at the bottom and right."""
        self.fill(x, y, 18, 18, ramp, light)
        self.fill(x, y, 17, 17, ramp, dark)
        self.fill(x + 1, y + 1, 16, 16, ramp, inside)

    def rivet(self, x, y):
        self.fill(x, y, 2, 2, "brass", 4)
        self.fill(x + 1, y + 1, 1, 1, "brass", 1)
        self.fill(x, y, 1, 1, "brass", 6)


def machine_window():
    sheet = Sheet()
    # Outer plate with rounded corners, brass strip below the title and a dark field for the machine.
    sheet.frame(0, 0, 176, 200, "steel", 6, 2, 0)
    sheet.frame(1, 1, 174, 198, "steel", 4, 2, 1)
    for x, y in ((0, 0), (175, 0), (0, 199), (175, 199)):
        sheet.image.putpixel((x, y), (0, 0, 0, 0))
    sheet.fill(4, 3, 168, 14, "steel", 1)
    sheet.fill(4, 17, 168, 1, "brass", 4)
    sheet.fill(4, 18, 168, 1, "brass", 2)
    sheet.frame(4, 19, 168, 60, "steel", 0, 1, 3)
    # Field for speed, torque and load
    sheet.frame(7, 81, 162, 33, "carbon", 0, 0, 3)
    sheet.fill(4, 115, 168, 1, "brass", 3)
    for row in range(3):
        for column in range(9):
            sheet.slot(7 + 18 * column, 117 + 18 * row, "steel", 0, 3, 5)
    for column in range(9):
        sheet.slot(7 + 18 * column, 175, "steel", 0, 3, 5)
    for x, y in ((2, 2), (172, 2), (2, 196), (172, 196)):
        sheet.rivet(x, y)

    # Slots by role: input, output, fuel and template
    sheet.slot(0, 200, "steel", 0, 3, 5)
    sheet.slot(18, 200, "brass", 0, 2, 5)
    sheet.slot(36, 200, "copper", 0, 1, 4)
    sheet.slot(54, 200, "blue", 0, 2, 4)
    for i in range(0, 16, 4):
        sheet.fill(55 + i, 201, 1, 16, "blue", 3)
        sheet.fill(55, 201 + i, 16, 1, "blue", 3)

    flame = ["......1.......", ".....11.......", ".....121......", "....1221...1..", "...12221..11..", "...122321.121.",
             "..1223321.121.", ".122233321221.", ".122334332221.", "1223344333221.", "12234554332221", ".1234665433221", ".122356654321.",
             "..1123443211.."]
    for y, row in enumerate(flame):
        for x, char in enumerate(row):
            if char != ".":
                sheet.fill(72 + x, 200 + y, 1, 1, "carbon", min(4, 1 + int(char) // 2))
                sheet.fill(86 + x, 200 + y, 1, 1, "glow", int(char))

    for origin, ramp, low in ((104, "carbon", 2), (128, "brass", 4)):
        for y in range(16):
            distance = abs(y - 7.5)
            if distance < 3:
                sheet.fill(origin, 200 + y, 13, 1, ramp, low + (1 if y < 7 else 0))
            if distance < 8:
                sheet.fill(origin + 13, 200 + y, int(8.6 - distance), 1, ramp, low + (1 if y < 7 else 0))

    # Tank: a frame with marks and a clear window
    # An empty and a full battery for electric machines.
    for origin, ramp, low in ((152, "carbon", 1), (166, "green", 3)):
        sheet.fill(origin + 5, 200, 4, 1, "steel", 5)
        sheet.frame(origin + 2, 201, 10, 13, "steel", 1, 5, 4)
        for bar in range(4):
            sheet.fill(origin + 4, 203 + 3 * bar - (1 if bar == 3 else 0), 6, 2, ramp, low + (1 if bar % 2 else 0))

    sheet.frame(176, 0, 16, 54, "brass", 5, 3, 1)
    sheet.image.paste((0, 0, 0, 0), (177, 1, 191, 53))
    for step in range(1, 4):
        sheet.fill(177, 13 * step + 1, 6, 1, "brass", 4)
    return sheet.image

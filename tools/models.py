"""3D block models of Mechanical Revolution, described as lists of boxes."""

DIRECTIONS = ("down", "up", "north", "south", "west", "east")


def box(start, end, texture, skip=(), cull=True, rotation=None, uv=None, emission=0, shade=None):
    """A cuboid from corner to corner in sixteenths of a block. Faces on the block boundary are culled."""
    faces = {}
    limits = {"down": (1, start, 0), "up": (1, end, 16), "north": (2, start, 0), "south": (2, end, 16),
              "west": (0, start, 0), "east": (0, end, 16)}
    for name in DIRECTIONS:
        if name in skip:
            continue
        axis, corner, limit = limits[name]
        face = {"texture": "#" + texture}
        if uv:
            face["uv"] = uv(name, start, end)
        if cull and rotation is None and corner[axis] == limit:
            face["cullface"] = name
        faces[name] = face
    element = {"from": list(start), "to": list(end), "faces": faces}
    if rotation:
        axis, angle, origin = rotation
        element["rotation"] = {"origin": list(origin), "axis": axis, "angle": angle}
    if emission:
        element["light_emission"] = emission
    if shade is not None:
        element["shade"] = shade
    return element


def strip_uv(name, start, end):
    """Lets thin bars use the brushed texture along their length without squeezing or overflowing it."""
    size = [abs(end[i] - start[i]) for i in range(3)]
    width, height = {"down": (size[0], size[2]), "up": (size[0], size[2]), "north": (size[0], size[1]),
                     "south": (size[0], size[1]), "west": (size[2], size[1]), "east": (size[2], size[1])}[name]
    return [0, 0, min(16, width), min(16, height)]


def model(textures, elements, parent="minecraft:block/block", **extra):
    return {"parent": parent, "textures": textures, **extra, "elements": elements}


def casing(namespace, tier):
    """Recessed panels held by a frame of twelve beams."""
    elements = [box((1, 1, 1), (15, 15, 15), "panel", cull=False)]
    for x in (0, 14):
        for z in (0, 14):
            elements.append(box((x, 0, z), (x + 2, 16, z + 2), "frame"))
    for y in (0, 14):
        for z in (0, 14):
            elements.append(box((2, y, z), (14, y + 2, z + 2), "frame", skip=("west", "east")))
        for x in (0, 14):
            elements.append(box((x, y, 2), (x + 2, y + 2, 14), "frame", skip=("north", "south")))
    return model({"particle": "#frame", "frame": f"{namespace}:block/{tier}_casing_frame",
                  "panel": f"{namespace}:block/{tier}_casing_panel"}, elements)


def grate(namespace, top):
    """Walkway grating, two pixels thick."""
    y = 14 if top else 0
    bars = [box((0, y, 0), (16, y + 2, 2), "beam", uv=strip_uv), box((0, y, 14), (16, y + 2, 16), "beam", uv=strip_uv),
            box((0, y, 2), (2, y + 2, 14), "beam", uv=strip_uv, skip=("north", "south")),
            box((14, y, 2), (16, y + 2, 14), "beam", uv=strip_uv, skip=("north", "south"))]
    for x in (4, 7.5, 11):
        bars.append(box((x, y + 0.25, 2), (x + 1, y + 1.75, 14), "beam", uv=strip_uv, skip=("north", "south")))
    for z in (4.5, 10.5):
        bars.append(box((2, y + 0.5, z), (14, y + 1.5, z + 1), "beam", uv=strip_uv, skip=("west", "east")))
    return model({"particle": "#beam", "beam": f"{namespace}:block/steel_beam"}, bars)


def truss(namespace):
    """Lattice girder: four corner posts with crossed braces on every side."""
    elements = []
    for x in (0, 14):
        for z in (0, 14):
            elements.append(box((x, 0, z), (x + 2, 16, z + 2), "beam", uv=strip_uv))
    for y in (0, 14.5):
        for z in (0.25, 14.25):
            elements.append(box((2, y, z), (14, y + 1.5, z + 1.5), "beam", uv=strip_uv, skip=("west", "east")))
        for x in (0.25, 14.25):
            elements.append(box((x, y, 2), (x + 1.5, y + 1.5, 14), "beam", uv=strip_uv, skip=("north", "south")))
    for side in (0.5, 14.5):
        for angle, offset in ((45, 0.0), (-45, 0.05)):
            elements.append(box((7.25, -0.4, side + offset), (8.75, 16.4, side + 1 - offset), "beam", uv=strip_uv,
                                skip=("down", "up"), rotation=("z", angle, (8, 8, side + 0.5))))
            elements.append(box((side + offset, -0.4, 7.25), (side + 1 - offset, 16.4, 8.75), "beam", uv=strip_uv,
                                skip=("down", "up"), rotation=("x", angle, (side + 0.5, 8, 8))))
    return model({"particle": "#beam", "beam": f"{namespace}:block/steel_beam"}, elements)


def lamp(namespace, lit):
    """Bulkhead lamp: base plate, glass dome and a protective cage. Points up; the block state turns it."""
    elements = [
        box((2, 0, 2), (14, 1.5, 14), "beam", uv=strip_uv),
        box((3.5, 1.5, 3.5), (12.5, 2.5, 12.5), "brass", uv=strip_uv, skip=("down",)),
        box((5, 2.5, 5), (11, 8, 11), "glass", skip=("down",), uv=lambda *_: [2, 2, 14, 14],
            emission=15 if lit else 0, shade=False if lit else None),
    ]
    for x, z in ((3.5, 7.5), (11.5, 7.5), (7.5, 3.5), (7.5, 11.5)):
        elements.append(box((x, 2.5, z), (x + 1, 9, z + 1), "beam", uv=strip_uv, skip=("down",)))
    elements.append(box((3.5, 9, 7.5), (12.5, 10, 8.5), "beam", uv=strip_uv))
    elements.append(box((7.5, 9.05, 3.5), (8.5, 10.05, 12.5), "beam", uv=strip_uv))
    return model({"particle": "#beam", "beam": f"{namespace}:block/steel_beam", "brass": f"{namespace}:block/brass_casing_frame",
                  "glass": f"{namespace}:block/industrial_lamp_{'on' if lit else 'off'}"}, elements)


def ore(namespace, stone, name):
    """Vanilla stone with our mineral drawn on top, so ores match every resource pack."""
    cube = [box((0, 0, 0), (16, 16, 16), "stone"), box((0, 0, 0), (16, 16, 16), "mineral")]
    return model({"particle": f"minecraft:block/{stone}", "stone": f"minecraft:block/{stone}",
                  "mineral": f"{namespace}:block/{name}_overlay"}, cube)

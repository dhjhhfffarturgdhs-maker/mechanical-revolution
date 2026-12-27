"""Draws block models without Minecraft, using the same view as the inventory. Used to check the art."""
import json
import math
import pathlib

import numpy as np
from PIL import Image

ASSETS = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets"
SHADES = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}
STAND_INS = {"stone": (127, 127, 127), "deepslate": (77, 77, 80)}


def load_texture(reference):
    namespace, path = reference.split(":")
    file = ASSETS / namespace / "textures" / f"{path}.png"
    if file.exists():
        return np.asarray(Image.open(file).convert("RGBA"), dtype=np.float64)
    # Vanilla textures are not part of this project; a speckled stand-in is enough to judge our overlays.
    base = np.array(STAND_INS[path.split("/")[-1]], dtype=np.float64)
    noise = np.random.default_rng(3).normal(0, 9, (16, 16, 1))
    return np.concatenate([np.clip(base + noise, 0, 255), np.full((16, 16, 1), 255.0)], axis=2)


def corners(face, a, b):
    """Corner positions in the order top-left, top-right, bottom-right, bottom-left of the texture."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    return {
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
    }[face]


def default_uv(face, a, b):
    (x0, y0, z0), (x1, y1, z1) = a, b
    return {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0], "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0],
            "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
            "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[face]


def axis_rotation(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return {"x": np.array([[1, 0, 0], [0, c, -s], [0, s, c]]), "y": np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]]),
            "z": np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])}[axis]


def resolve(textures, name):
    while name.startswith("#"):
        name = textures[name[1:]]
    return name


def boxes(*corners_of_boxes, sides=lambda face: "#all"):
    return [{"from": list(a), "to": list(b), "faces": {face: {"texture": sides(face)} for face in SHADES}} for a, b in corners_of_boxes]


def three_sides(face):
    return {"up": "#top", "down": "#bottom"}.get(face, "#side")


# Simple stand-ins for the shapes that Minecraft itself provides, keyed by the end of their path.
FULL, HALF = ((0, 0, 0), (16, 16, 16)), ((0, 0, 0), (16, 8, 16))
VANILLA_SHAPES = {
    "cube_all": lambda: boxes(FULL),
    "cube_column": lambda: boxes(FULL, sides=lambda face: "#end" if face in ("up", "down") else "#side"),
    "cube_bottom_top": lambda: boxes(FULL, sides=three_sides),
    "orientable": lambda: boxes(FULL, sides=lambda face: {"up": "#top", "down": "#top", "north": "#front"}.get(face, "#side")),
    "slab": lambda: boxes(HALF, sides=three_sides),
    "slab_top": lambda: boxes(((0, 8, 0), (16, 16, 16)), sides=three_sides),
    "stairs": lambda: boxes(HALF, ((8, 8, 0), (16, 16, 16)), sides=three_sides),
    "inner_stairs": lambda: boxes(HALF, ((8, 8, 0), (16, 16, 16)), ((0, 8, 8), (8, 16, 16)), sides=three_sides),
    "outer_stairs": lambda: boxes(HALF, ((8, 8, 8), (16, 16, 16)), sides=three_sides),
    "template_glass_pane_post": lambda: boxes(((7, 0, 7), (9, 16, 9)), sides=lambda face: "#edge"),
    "template_glass_pane_side": lambda: boxes(((7, 0, 0), (9, 16, 7)), sides=lambda face: "#pane" if face in ("west", "east") else "#edge"),
    "template_glass_pane_side_alt": lambda: boxes(((7, 0, 9), (9, 16, 16)), sides=lambda face: "#pane" if face in ("west", "east") else "#edge"),
    "template_glass_pane_noside": lambda: [],
    "template_glass_pane_noside_alt": lambda: [],
    "ladder": lambda: [{"from": [0, 0, 15.2], "to": [16, 16, 15.2], "faces": {"north": {"texture": "#texture"}, "south": {"texture": "#texture"}}}],
    "template_orientable_trapdoor_bottom": lambda: boxes(((0, 0, 0), (16, 3, 16)), sides=lambda face: "#texture"),
    "template_orientable_trapdoor_top": lambda: boxes(((0, 13, 0), (16, 16, 16)), sides=lambda face: "#texture"),
    "template_orientable_trapdoor_open": lambda: boxes(((0, 0, 13), (16, 16, 16)), sides=lambda face: "#texture"),
    **{f"door_{half}_{hinge}{way}": (lambda half=half: boxes(((0, 0, 0), (3, 16, 16)), sides=lambda face: f"#{half}"))
       for half in ("bottom", "top") for hinge in ("left", "right") for way in ("", "_open")},
    "generated": lambda: [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"north": {"texture": "#layer0"}, "south": {"texture": "#layer0"}}}],
}


def shape(model):
    """The boxes of a model, also when it only names one of the standard shapes."""
    return model["elements"] if "elements" in model else VANILLA_SHAPES[model["parent"].split("/")[-1]]()


def render(model, size=160, turn=0.0, zoom=0.62):
    """Renders a model from the same direction as the inventory."""
    textures = model["textures"]
    elements = shape(model)

    view = axis_rotation("x", 30) @ axis_rotation("y", 225 + turn)
    scale = size * zoom / 16
    colour = np.zeros((size, size, 4))
    depth = np.full((size, size), -1e9)
    cache = {}

    for element in elements:
        a, b = element["from"], element["to"]
        for face, data in element["faces"].items():
            points = np.array(corners(face, a, b), dtype=np.float64)
            rotation = element.get("rotation")
            if rotation:
                origin = np.array(rotation["origin"])
                points = (points - origin) @ axis_rotation(rotation["axis"], rotation["angle"]).T + origin
            points = (points - 8) @ view.T * scale
            screen = np.stack([points[:, 0] + size / 2, size / 2 - points[:, 1], points[:, 2]], axis=1)
            edge_u, edge_v = screen[1] - screen[0], screen[3] - screen[0]
            determinant = edge_u[0] * edge_v[1] - edge_u[1] * edge_v[0]
            if determinant <= 1e-9:
                continue  # facing away
            x0, y0 = np.floor(screen[:, :2].min(axis=0)).astype(int)
            x1, y1 = np.ceil(screen[:, :2].max(axis=0)).astype(int)
            xs, ys = np.meshgrid(np.arange(max(0, x0), min(size, x1 + 1)), np.arange(max(0, y0), min(size, y1 + 1)))
            dx, dy = xs + 0.5 - screen[0, 0], ys + 0.5 - screen[0, 1]
            u = (dx * edge_v[1] - dy * edge_v[0]) / determinant
            v = (dy * edge_u[0] - dx * edge_u[1]) / determinant
            inside = (u >= 0) & (u < 1) & (v >= 0) & (v < 1)
            z = screen[0, 2] + u * edge_u[2] + v * edge_v[2]
            name = resolve(textures, data["texture"])
            texture = cache.setdefault(name, load_texture(name))
            uv = data.get("uv") or default_uv(face, a, b)
            tx = np.clip((uv[0] + u * (uv[2] - uv[0])).astype(int), 0, 15)
            ty = np.clip((uv[1] + v * (uv[3] - uv[1])).astype(int), 0, 15)
            texel = texture[ty, tx]
            # Coplanar overlays win over what was drawn before, just like in the game.
            visible = inside & (texel[..., 3] > 25) & (z >= depth[ys, xs] - 1e-6)
            light = 1.0 if element.get("shade") is False else SHADES[face]
            target = colour[ys, xs]
            target[visible, :3] = texel[visible, :3] * light
            target[visible, 3] = 255
            colour[ys, xs] = target
            layer = depth[ys, xs]
            layer[visible] = z[visible]
            depth[ys, xs] = layer

    return Image.fromarray(np.clip(colour, 0, 255).astype(np.uint8), "RGBA")


def load_model(path):
    return json.loads(pathlib.Path(path).read_text())

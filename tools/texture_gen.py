#!/usr/bin/env python3
"""Regenerates the example textures in one flat style and packs their UVs without gaps between cubes.

Every cube becomes one UV unfold: its box-UV strip, or its per-face rectangles laid out as the same
up/down + east/north/west/south net Blockbench uses. Net corners stay transparent, and each face is painted
separately: the cube's base colour, a per-face brightness, a darker 1px outline, a 2x2 checker (+-12) and
per-pixel noise (+-5). Regions are skyline-packed edge to edge in
model order into the smallest power-of-two canvas, and the models' UVs and texture sizes are rewritten to match.
Block-atlas textures are kept square, since Minecraft reads non-square block textures as animation strips.

Base colours come from the current texture (average of the region being replaced), so re-running is stable;
pass explicit colours in JOBS to restyle.

Usage: python3 tools/texture_gen.py   (from the repository root; needs Pillow)
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "common/src/main/resources/assets/chaoslib"

CHECKER = 12
NOISE = 5
EDGE = -18  # darker 1px outline so every face reads as its own rectangle
# Per-face brightness, so the unfold reads like a lit cube: light top, dark bottom, sides in between.
FACE_SHADE = {"up": 22, "down": -30, "north": 8, "south": -4, "east": 0, "west": -12}
FACES = ("north", "south", "east", "west", "up", "down")

# (kind, model files relative to ASSETS, texture relative to ASSETS[, explicit RGB base colour])
JOBS = [
    ("geo", ["geo/example_animated_entity.geo.json"], "textures/entity/example_animated_entity.png"),
    ("geo", ["geo/example_multipart_entity.geo.json"], "textures/entity/example_multipart_entity.png"),
    ("geo", ["geo/example_dragon.geo.json"], "textures/entity/example_dragon.png"),
    ("geo", ["geo/example_retained_chest.geo.json"], "textures/block/example_retained_chest.png"),
    ("geo", ["geo/example_retained_chest_left.geo.json"], "textures/block/example_retained_chest_left.png"),
    ("geo", ["geo/example_retained_chest_right.geo.json"], "textures/block/example_retained_chest_right.png"),
    ("geo", ["geo/example_retained_lamp.geo.json"], "textures/block/example_retained_lamp.png"),
    ("geo", ["geo/example_retained_lamp.geo.json"], "textures/block/example_retained_white_lamp.png", (226, 228, 232)),
    ("block", [
        "models/block/example_item_pipe_core.json",
        "models/block/example_item_pipe_extract.json",
        "models/block/example_item_pipe_arm.json",
        "models/block/example_item_pipe_nozzle.json",
    ], "textures/block/example_item_pipe.png"),
    ("particle", [], "textures/block/example_retained_block.png"),
]


class Region:
    """One rectangle of texture: where it was, how big it is, and how to write its new position back."""

    def __init__(self, old_x, old_y, width, height, write_back):
        self.old_x, self.old_y = old_x, old_y
        self.width, self.height = width, height
        self.write_back = write_back
        self.x = self.y = 0
        self.color = None
        self.faces = [(0, 0, width, height, None)]  # (x, y, w, h, face name) inside the region
        self.sample = (old_x, old_y, width, height)  # old-texture area the base colour is taken from


# Net layout of one cube, same as Blockbench box UV: up/down on top, east/north/west/south below.
TOP_ROW = ("up", "down")
BOTTOM_ROW = ("east", "north", "west", "south")


def net_region(faces, color_source):
    """One region per cube: its faces laid out as a net, so each cube stays recognisable in the texture.

    ``faces`` maps a face name to ``(width, height, write(x, y))``; missing or empty faces are skipped.
    """
    offsets, x = {}, 0
    for name in BOTTOM_ROW:
        if name in faces:
            offsets[name] = [x, 0]
            x += faces[name][0]
    bottom_width = x
    x = faces["east"][0] if "east" in faces else 0
    top_height = max((faces[n][1] for n in TOP_ROW if n in faces), default=0)
    for name in TOP_ROW:
        if name in faces:
            offsets[name] = [x, 0]
            x += faces[name][0]
    for name in BOTTOM_ROW:
        if name in offsets:
            offsets[name][1] = top_height
    width = max(bottom_width, x)
    height = top_height + max((faces[n][1] for n in BOTTOM_ROW if n in faces), default=0)

    def write_back(r):
        for name, (ox, oy) in offsets.items():
            faces[name][2](r.x + ox, r.y + oy)
    region = Region(color_source[0], color_source[1], width, height, write_back)
    region.sample = color_source
    region.faces = [(ox, oy, faces[n][0], faces[n][1], n) for n, (ox, oy) in offsets.items()]
    return region


def geo_regions(model):
    regions = []
    for geometry in model["minecraft:geometry"]:
        for bone in geometry.get("bones", []):
            for cube in bone.get("cubes", []):
                w, h, d = (math.ceil(abs(s)) for s in cube["size"])
                uv = cube["uv"]
                if isinstance(uv, list):
                    def box_back(r, cube=cube):
                        cube["uv"] = [r.x, r.y]
                    region = Region(uv[0], uv[1], 2 * (d + w), d + h, box_back)
                    region.faces = [(d, 0, w, d, "up"), (d + w, 0, w, d, "down"), (0, d, d, h, "east"),
                                    (d, d, w, h, "north"), (d + w, d, d, h, "west"), (2 * d + w, d, w, h, "south")]
                    regions.append(region)
                    continue
                faces, source = {}, None
                for name, face in uv.items():
                    (u, v), (su, sv) = face["uv"], face["uv_size"]
                    if su == 0 or sv == 0:
                        continue

                    def face_back(x, y, face=face, su=su, sv=sv):
                        # Negative sizes read the rectangle backwards; keep the direction, move the anchor.
                        face["uv"] = [x + (abs(su) if su < 0 else 0), y + (abs(sv) if sv < 0 else 0)]
                    faces[name] = (abs(su), abs(sv), face_back)
                    source = source or (min(u, u + su), min(v, v + sv), abs(su), abs(sv))
                if faces:
                    regions.append(net_region(faces, source))
    return regions


def block_regions(model, old_size):
    regions = []
    scale = old_size / 16
    for element in model.get("elements", []):
        faces, source = {}, None
        for name, face in element["faces"].items():
            u0, v0, u1, v1 = face["uv"]
            width, height = round(abs(u1 - u0) * scale), round(abs(v1 - v0) * scale)
            if width == 0 or height == 0:
                continue

            def back(x, y, face=face, width=width, height=height, flip_u=u1 < u0, flip_v=v1 < v0):
                # Pixel coordinates here; rescaled to 0..16 once the canvas size is known.
                us, vs = [x, x + width], [y, y + height]
                if flip_u:
                    us.reverse()
                if flip_v:
                    vs.reverse()
                face["uv"] = [us[0], vs[0], us[1], vs[1]]
            faces[name] = (width, height, back)
            source = source or (min(u0, u1) * scale, min(v0, v1) * scale, width, height)
        if faces:
            regions.append(net_region(faces, source))
    return regions


def average_color(image, region):
    if image is None:
        return (128, 128, 128)
    px = image.load()
    total, count = [0, 0, 0], 0
    sx, sy, sw, sh = (int(c) for c in region.sample)
    for y in range(sy, sy + sh):
        for x in range(sx, sx + sw):
            if 0 <= x < image.width and 0 <= y < image.height and px[x, y][3] > 0:
                for i in range(3):
                    total[i] += px[x, y][i]
                count += 1
    return tuple(c // count for c in total) if count else (128, 128, 128)


def skyline_pack(ordered, width):
    """Bottom-left skyline placement in the given order; returns the used height."""
    heights = [0] * width
    for r in ordered:
        best_x, best_y = 0, None
        for x in range(width - r.width + 1):
            y = max(heights[x:x + r.width])
            if best_y is None or y < best_y:
                best_x, best_y = x, y
        r.x, r.y = best_x, best_y
        for x in range(best_x, best_x + r.width):
            heights[x] = best_y + r.height
    return max(heights)


def pack(regions, square):
    """Packs cube nets in model order, so bones read top to bottom in the texture; only the width is searched."""
    area = sum(r.width * r.height for r in regions)
    widest = max(r.width for r in regions)
    best = None
    for width in (2 ** i for i in range(2, 12)):
        if width < widest or width * width > 16 * area:
            continue
        used = skyline_pack(regions, width)
        height = 1 << max(used - 1, 0).bit_length()
        size = (max(width, height),) * 2 if square else (width, height)
        key = (size[0] * size[1], abs(size[0] - size[1]), used)
        if best is None or key < best[0]:
            best = (key, size, width)
    _, size, width = best
    skyline_pack(regions, width)  # re-apply the winning layout
    return size


def paint(size, regions, seed):
    rng = random.Random(seed)
    image = Image.new("RGBA", size, (0, 0, 0, 0))
    px = image.load()
    for r in regions:
        for fx, fy, fw, fh, name in r.faces:
            base = FACE_SHADE.get(name, 0)
            for y in range(r.y + fy, r.y + fy + fh):
                for x in range(r.x + fx, r.x + fx + fw):
                    edge = x in (r.x + fx, r.x + fx + fw - 1) or y in (r.y + fy, r.y + fy + fh - 1)
                    shade = base + (EDGE if edge else 0)
                    shade += (CHECKER if ((x // 2) + (y // 2)) % 2 else -CHECKER) + rng.randint(-NOISE, NOISE)
                    px[x, y] = tuple(max(0, min(255, c + shade)) for c in r.color) + (255,)
    return image


def run(kind, model_paths, texture_path, color=None):
    texture_file = ASSETS / texture_path
    old = Image.open(texture_file).convert("RGBA") if texture_file.exists() else None
    if kind == "particle":
        region = Region(0, 0, old.width if old else 16, old.height if old else 16, lambda r: None)
        region.color = average_color(old, region)
        region.width = region.height = 16
        paint((16, 16), [region], texture_path).save(texture_file)
        return
    models = {path: json.loads((ASSETS / path).read_text()) for path in model_paths}
    regions = []
    for model in models.values():
        found = geo_regions(model) if kind == "geo" else block_regions(model, old.width if old else 16)
        for r in found:
            r.color = color or average_color(old, r)
        regions += found
    width, height = pack(regions, square=kind == "block")
    for r in regions:
        r.write_back(r)
    for path, model in models.items():
        if kind == "geo":
            for geometry in model["minecraft:geometry"]:
                geometry["description"]["texture_width"] = width
                geometry["description"]["texture_height"] = height
        else:
            for element in model.get("elements", []):
                for face in element["faces"].values():
                    face["uv"] = [round(c * 16 / width, 4) for c in face["uv"]]
        (ASSETS / path).write_text(json.dumps(model, indent=2) + "\n")
    paint((width, height), regions, texture_path).save(texture_file)
    print(f"{texture_path}: {width}x{height}, {len(regions)} regions")


if __name__ == "__main__":
    for job in JOBS:
        run(*job)

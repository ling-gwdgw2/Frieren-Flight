# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Zoltraak: Cinematic Edition — Minecraft Pixel Art Studio Toolkit.

Zero-numpy pixel art authoring, AI-to-pixel conversion, automated Minecraft
texture QA inspection, zoomed multi-background visual preview sheets, and
animated .mcmeta strip packing. Requires only Python 3 stdlib + Pillow (PIL).

CLI subcommands:
  inspect   Audit PNG texture(s) for authentic 32x32 16-bit & 3D UV pixel art invariants
  preview   Render zoomed multi-background + alpha-leak + palette QA sheet
  compare   Render Before-vs-After remaster comparison board (1x/2x MC slot + zoomed QA)
  uvmap     Render 3D java_block UV face wireframe overlay directly from a model JSON
  pixelize  Convert a concept reference into a rough pixel blocking draft
  sheet     Pack square frames into a vertical animated strip + .png.mcmeta
  palette   List official Zoltraak 16-bit color ramps or export a swatch sheet

Python API:
  from tools.pixel_art_kit import PixelCanvas, PALETTES, hex_rgba, pack_sprite_strip, write_mcmeta
"""

from __future__ import annotations

import argparse
import collections
import json
import math
import os
import re
import sys
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Tuple, Union

from PIL import Image, ImageDraw

RGBA = Tuple[int, int, int, int]
ColorLike = Union[str, Tuple[int, int, int], RGBA]

# ==============================================================================
# 1. Color Utilities & Official Zoltraak Theme Palettes
# ==============================================================================


def hex_rgba(value: str, alpha: int = 255) -> RGBA:
    """Parse '#RGB', '#RRGGBB', or '#RRGGBBAA' into an (R, G, B, A) tuple."""
    s = value.strip().lstrip("#")
    if len(s) == 3:
        s = "".join(ch * 2 for ch in s)
    if len(s) == 6:
        return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), alpha)
    if len(s) == 8:
        return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), int(s[6:8], 16))
    raise ValueError(f"Invalid hex color: {value!r}")


def coerce_rgba(color: ColorLike) -> RGBA:
    if isinstance(color, str):
        return hex_rgba(color)
    if len(color) == 3:
        return (int(color[0]), int(color[1]), int(color[2]), 255)
    if len(color) == 4:
        return (int(color[0]), int(color[1]), int(color[2]), int(color[3]))
    raise ValueError(f"Unsupported color format: {color!r}")


def rgba_hex(color: RGBA, include_alpha: bool = False) -> str:
    if include_alpha:
        return f"#{color[0]:02X}{color[1]:02X}{color[2]:02X}{color[3]:02X}"
    return f"#{color[0]:02X}{color[1]:02X}{color[2]:02X}"


def color_dist_sq(c1: Sequence[int], c2: Sequence[int]) -> float:
    """Perceptual redmean weighted RGB squared distance."""
    r1, g1, b1 = c1[0], c1[1], c1[2]
    r2, g2, b2 = c2[0], c2[1], c2[2]
    rmean = (r1 + r2) * 0.5
    dr = r1 - r2
    dg = g1 - g2
    db = b1 - b2
    return (2.0 + rmean / 256.0) * dr * dr + 4.0 * dg * dg + (2.0 + (255.0 - rmean) / 256.0) * db * db


def color_luminance(c: Sequence[int]) -> float:
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def _ramp(entries: Dict[str, str]) -> Dict[str, RGBA]:
    return {k: hex_rgba(v) for k, v in entries.items()}


PALETTES: Dict[str, Dict[str, RGBA]] = {
    "zoltraak": _ramp({
        "ink": "#120F24",
        "cyan_deep": "#112A4C",
        "cyan_shadow": "#1D5A96",
        "cyan_mid": "#38B2EB",
        "cyan_light": "#9CEEFF",
        "cyan_glow": "#EEFFFF",
        "indigo_deep": "#120F24",
        "indigo_shadow": "#1F1D42",
        "indigo_mid": "#34366E",
        "indigo_light": "#565EA3",
        "gold_deep": "#4F2510",
        "gold_shadow": "#8F4B18",
        "gold_mid": "#D99626",
        "gold_light": "#F7CC52",
        "gold_glow": "#FFF4B3",
        "parchment_shadow": "#63422E",
        "parchment_mid": "#A8835B",
        "parchment_light": "#E3CBA0",
        "parchment_bright": "#FFF3D6",
    }),
    "corruption": _ramp({
        "ink": "#1B0E2B",
        "violet_deep": "#1B0E2B",
        "violet_shadow": "#3D1C5E",
        "violet_mid": "#7333A3",
        "violet_light": "#B262DB",
        "violet_rim": "#E5AEFF",
        "magenta_deep": "#2E081C",
        "magenta_shadow": "#75143D",
        "magenta_mid": "#C92460",
        "magenta_light": "#F75996",
        "magenta_glow": "#FFB3D1",
        "eye_shadow": "#7D14B8",
        "eye_mid": "#EB30FF",
        "eye_glow": "#FFD6FF",
        "bone_deep": "#4A423A",
        "bone_shadow": "#857A6B",
        "bone_mid": "#C4B9A7",
        "bone_light": "#EDE6D8",
        "bone_glow": "#FCFAF2",
    }),
    "gargantua": _ramp({
        "ink": "#0E091A",
        "horizon_black": "#080612",
        "horizon_shadow": "#17122E",
        "horizon_mid": "#2C2252",
        "horizon_light": "#4B3E80",
        "amber_deep": "#4D1908",
        "amber_shadow": "#A34210",
        "amber_mid": "#EB8B1E",
        "amber_light": "#FFD44D",
        "amber_glow": "#FFF9CC",
        "brass_deep": "#4A250E",
        "brass_shadow": "#8C5119",
        "brass_mid": "#D49831",
        "brass_light": "#F5CE67",
        "brass_glow": "#FFF5BA",
    }),
    "frieren_relic": _ramp({
        "ink": "#1A0D12",
        "wood_deep": "#240B0D",
        "wood_shadow": "#541B1C",
        "wood_mid": "#87332B",
        "wood_light": "#BA5845",
        "ruby_deep": "#3B0714",
        "ruby_shadow": "#8C122B",
        "ruby_mid": "#DB233E",
        "ruby_light": "#FF6B78",
        "ruby_glow": "#FFD6DA",
        "silver_deep": "#222A38",
        "silver_shadow": "#4A5B73",
        "silver_mid": "#859AB3",
        "silver_light": "#C2D5E6",
        "silver_glow": "#F2F9FF",
        "gold_deep": "#4F2510",
        "gold_shadow": "#8F4B18",
        "gold_mid": "#D99626",
        "gold_light": "#F7CC52",
        "gold_glow": "#FFF4B3",
    }),
    "sealing_stone": _ramp({
        "ink": "#151921",
        "slate_deep": "#1D2129",
        "slate_shadow": "#3A414F",
        "slate_mid": "#616B7D",
        "slate_light": "#919CAE",
        "slate_glow": "#C2CCD9",
        "rune_deep": "#113C52",
        "rune_mid": "#1E8FB5",
        "rune_light": "#6BE8FF",
        "rune_glow": "#E8FFFF",
    }),
}

BAYER_2X2 = (
    (0.0 / 4.0, 2.0 / 4.0),
    (3.0 / 4.0, 1.0 / 4.0),
)

BAYER_4X4 = (
    (0.0 / 16.0, 8.0 / 16.0, 2.0 / 16.0, 10.0 / 16.0),
    (12.0 / 16.0, 4.0 / 16.0, 14.0 / 16.0, 6.0 / 16.0),
    (3.0 / 16.0, 11.0 / 16.0, 1.0 / 16.0, 9.0 / 16.0),
    (15.0 / 16.0, 7.0 / 16.0, 13.0 / 16.0, 5.0 / 16.0),
)

# ==============================================================================
# 2. PixelCanvas — Crisp Zero-AA Pixel Art Authoring Library
# ==============================================================================


class PixelCanvas:
    """Pixel-perfect RGBA drawing canvas for Minecraft textures."""

    def __init__(self, width: int, height: int, bg: ColorLike = (0, 0, 0, 0)) -> None:
        self.width = int(width)
        self.height = int(height)
        self.img = Image.new("RGBA", (self.width, self.height), coerce_rgba(bg))

    @classmethod
    def from_image(
        cls,
        path_or_img: Union[str, Path, Image.Image],
        downsample_logical: Optional[int] = None,
    ) -> "PixelCanvas":
        if isinstance(path_or_img, Image.Image):
            im = path_or_img.convert("RGBA")
        else:
            im = Image.open(path_or_img).convert("RGBA")
        if downsample_logical is not None and (im.width != downsample_logical or im.height != downsample_logical):
            im = im.resize((downsample_logical, downsample_logical), Image.Resampling.NEAREST)
        canvas = cls(im.width, im.height)
        canvas.img = im
        return canvas

    @classmethod
    def from_grid(
        cls,
        rows: Union[str, Sequence[str]],
        legend: Dict[str, ColorLike],
    ) -> "PixelCanvas":
        """Build a hand-placed pixel sprite from a character grid and palette legend."""
        if isinstance(rows, str):
            parsed = [line.strip() for line in rows.splitlines() if line.strip()]
        else:
            parsed = [str(line) for line in rows]
        if not parsed:
            raise ValueError("Empty grid passed to PixelCanvas.from_grid")
        width = len(parsed[0])
        height = len(parsed)
        for idx, row in enumerate(parsed):
            if len(row) != width:
                raise ValueError(f"Grid row {idx} has length {len(row)}, expected {width}")
        resolved: Dict[str, RGBA] = {".": (0, 0, 0, 0), " ": (0, 0, 0, 0)}
        for k, v in legend.items():
            resolved[k] = coerce_rgba(v)
        canvas = cls(width, height)
        px = canvas.img.load()
        for y, row in enumerate(parsed):
            for x, ch in enumerate(row):
                if ch not in resolved:
                    raise ValueError(f"Unknown character {ch!r} at ({x}, {y}) in PixelCanvas.from_grid")
                px[x, y] = resolved[ch]
        return canvas

    def copy(self) -> "PixelCanvas":
        c = PixelCanvas(self.width, self.height)
        c.img = self.img.copy()
        return c

    def in_bounds(self, x: int, y: int) -> bool:
        return 0 <= x < self.width and 0 <= y < self.height

    def get(self, x: int, y: int) -> RGBA:
        if not self.in_bounds(x, y):
            return (0, 0, 0, 0)
        return self.img.getpixel((x, y))  # type: ignore[return-value]

    def px(self, x: int, y: int, color: ColorLike) -> "PixelCanvas":
        if self.in_bounds(x, y):
            self.img.putpixel((x, y), coerce_rgba(color))
        return self

    def blend_px(self, x: int, y: int, color: ColorLike) -> "PixelCanvas":
        """Alpha-composite color over destination pixel (for spell icons/glows)."""
        if not self.in_bounds(x, y):
            return self
        sr, sg, sb, sa = coerce_rgba(color)
        if sa == 0:
            return self
        if sa == 255:
            self.img.putpixel((x, y), (sr, sg, sb, 255))
            return self
        dr, dg, db, da = self.get(x, y)
        sa_f = sa / 255.0
        da_f = da / 255.0
        out_a = sa_f + da_f * (1.0 - sa_f)
        if out_a <= 1e-6:
            self.img.putpixel((x, y), (0, 0, 0, 0))
            return self
        out_r = int(round((sr * sa_f + dr * da_f * (1.0 - sa_f)) / out_a))
        out_g = int(round((sg * sa_f + dg * da_f * (1.0 - sa_f)) / out_a))
        out_b = int(round((sb * sa_f + db * da_f * (1.0 - sa_f)) / out_a))
        self.img.putpixel((x, y), (out_r, out_g, out_b, int(round(out_a * 255.0))))
        return self

    def fill_rect(self, x: int, y: int, w: int, h: int, color: ColorLike) -> "PixelCanvas":
        rgba = coerce_rgba(color)
        for py in range(y, y + h):
            for px_i in range(x, x + w):
                if self.in_bounds(px_i, py):
                    self.img.putpixel((px_i, py), rgba)
        return self

    def rect(self, x: int, y: int, w: int, h: int, color: ColorLike) -> "PixelCanvas":
        rgba = coerce_rgba(color)
        for px_i in range(x, x + w):
            self.px(px_i, y, rgba)
            self.px(px_i, y + h - 1, rgba)
        for py in range(y, y + h):
            self.px(x, py, rgba)
            self.px(x + w - 1, py, rgba)
        return self

    def line(self, x0: int, y0: int, x1: int, y1: int, color: ColorLike) -> "PixelCanvas":
        """Bresenham pixel-perfect 1px line."""
        rgba = coerce_rgba(color)
        dx = abs(x1 - x0)
        dy = -abs(y1 - y0)
        sx = 1 if x0 < x1 else -1
        sy = 1 if y0 < y1 else -1
        err = dx + dy
        x, y = x0, y0
        while True:
            self.px(x, y, rgba)
            if x == x1 and y == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x += sx
            if e2 <= dx:
                err += dx
                y += sy
        return self

    def fill_ellipse(self, cx: float, cy: float, rx: float, ry: float, color: ColorLike) -> "PixelCanvas":
        rgba = coerce_rgba(color)
        if rx <= 0 or ry <= 0:
            return self
        x0 = max(0, int(math.floor(cx - rx - 1)))
        x1 = min(self.width - 1, int(math.ceil(cx + rx + 1)))
        y0 = max(0, int(math.floor(cy - ry - 1)))
        y1 = min(self.height - 1, int(math.ceil(cy + ry + 1)))
        inv_rx2 = 1.0 / (rx * rx)
        inv_ry2 = 1.0 / (ry * ry)
        for y in range(y0, y1 + 1):
            dy = (y - cy)
            for x in range(x0, x1 + 1):
                dx = (x - cx)
                if dx * dx * inv_rx2 + dy * dy * inv_ry2 <= 1.0:
                    self.img.putpixel((x, y), rgba)
        return self

    def ellipse(self, cx: float, cy: float, rx: float, ry: float, color: ColorLike) -> "PixelCanvas":
        """Crisp 1px pixel-art ellipse perimeter without gaps."""
        rgba = coerce_rgba(color)
        if rx <= 0 or ry <= 0:
            return self
        steps = max(32, int(round(2.0 * math.pi * max(rx, ry) * 3.0)))
        pts = set()
        for i in range(steps):
            theta = (2.0 * math.pi * i) / steps
            x = int(round(cx + rx * math.cos(theta)))
            y = int(round(cy + ry * math.sin(theta)))
            pts.add((x, y))
        for x, y in pts:
            self.px(x, y, rgba)
        return self

    def circle(self, cx: float, cy: float, r: float, color: ColorLike) -> "PixelCanvas":
        return self.ellipse(cx, cy, r, r, color)

    def fill_circle(self, cx: float, cy: float, r: float, color: ColorLike) -> "PixelCanvas":
        return self.fill_ellipse(cx, cy, r, r, color)

    def polygon(
        self,
        points: Sequence[Tuple[int, int]],
        fill: Optional[ColorLike] = None,
        outline: Optional[ColorLike] = None,
    ) -> "PixelCanvas":
        draw = ImageDraw.Draw(self.img)
        draw.polygon(
            list(points),
            fill=coerce_rgba(fill) if fill is not None else None,
            outline=coerce_rgba(outline) if outline is not None else None,
        )
        return self

    def flood_fill(self, sx: int, sy: int, color: ColorLike, tolerance: int = 0) -> "PixelCanvas":
        if not self.in_bounds(sx, sy):
            return self
        target = self.get(sx, sy)
        replacement = coerce_rgba(color)
        if target == replacement:
            return self
        tol_sq = float(tolerance * tolerance) * 9.0
        px = self.img.load()
        q = collections.deque([(sx, sy)])
        visited = {(sx, sy)}
        while q:
            x, y = q.popleft()
            cur = px[x, y]
            if tolerance == 0:
                if cur != target:
                    continue
            else:
                if abs(cur[3] - target[3]) > tolerance or color_dist_sq(cur, target) > tol_sq:
                    continue
            px[x, y] = replacement
            for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if 0 <= nx < self.width and 0 <= ny < self.height and (nx, ny) not in visited:
                    visited.add((nx, ny))
                    q.append((nx, ny))
        return self

    def dither_rect(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        color_a: ColorLike,
        color_b: ColorLike,
        pattern: int = 2,
        bias: float = 0.5,
    ) -> "PixelCanvas":
        """Ordered Bayer dithering (pattern=2 for 2x2, pattern=4 for 4x4)."""
        ca = coerce_rgba(color_a)
        cb = coerce_rgba(color_b)
        mat = BAYER_4X4 if pattern == 4 else BAYER_2X2
        n = len(mat)
        for py in range(y, y + h):
            for px_i in range(x, x + w):
                if self.in_bounds(px_i, py):
                    threshold = mat[py % n][px_i % n]
                    self.img.putpixel((px_i, py), cb if bias > threshold else ca)
        return self

    def add_outline(
        self,
        color: ColorLike,
        diagonal: bool = False,
        alpha_threshold: int = 128,
    ) -> "PixelCanvas":
        """Add a crisp 1px outer pixel outline around opaque pixels."""
        rgba = coerce_rgba(color)
        px = self.img.load()
        offsets = [(-1, 0), (1, 0), (0, -1), (0, 1)]
        if diagonal:
            offsets += [(-1, -1), (1, -1), (-1, 1), (1, 1)]
        to_paint: List[Tuple[int, int]] = []
        for y in range(self.height):
            for x in range(self.width):
                if px[x, y][3] >= alpha_threshold:
                    continue
                for dx, dy in offsets:
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < self.width and 0 <= ny < self.height and px[nx, ny][3] >= alpha_threshold:
                        to_paint.append((x, y))
                        break
        for x, y in to_paint:
            px[x, y] = rgba
        return self

    def add_sel_out(
        self,
        darken: float = 0.36,
        cool_shift: bool = True,
        diagonal: bool = False,
        alpha_threshold: int = 128,
    ) -> "PixelCanvas":
        """Add selective hue-shifted outline tinted from adjacent opaque pixels."""
        px = self.img.load()
        offsets = [(-1, 0), (1, 0), (0, -1), (0, 1)]
        if diagonal:
            offsets += [(-1, -1), (1, -1), (-1, 1), (1, 1)]
        to_paint: List[Tuple[int, int, RGBA]] = []
        for y in range(self.height):
            for x in range(self.width):
                if px[x, y][3] >= alpha_threshold:
                    continue
                neighbors = []
                for dx, dy in offsets:
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < self.width and 0 <= ny < self.height and px[nx, ny][3] >= alpha_threshold:
                        neighbors.append(px[nx, ny])
                if not neighbors:
                    continue
                ar = sum(c[0] for c in neighbors) / len(neighbors)
                ag = sum(c[1] for c in neighbors) / len(neighbors)
                ab = sum(c[2] for c in neighbors) / len(neighbors)
                # Slightly lighter on top-left lit rim, darker on bottom-right shadow rim
                scale = max(0.12, min(0.85, darken))
                r = int(round(ar * scale * (0.88 if cool_shift else 1.0)))
                g = int(round(ag * scale * (0.92 if cool_shift else 1.0)))
                b = int(round(min(255.0, ab * scale * (1.18 if cool_shift else 1.0) + (10 if cool_shift else 0))))
                to_paint.append((x, y, (max(8, r), max(8, g), max(14 if cool_shift else 8, b), 255)))
        for x, y, rgba in to_paint:
            px[x, y] = rgba
        return self

    def clean_orphans(self, alpha_threshold: int = 128) -> int:
        """Delete isolated 1px opaque pixels with zero opaque 8-neighbors."""
        px = self.img.load()
        removed = 0
        orphans: List[Tuple[int, int]] = []
        for y in range(self.height):
            for x in range(self.width):
                if px[x, y][3] < alpha_threshold:
                    continue
                has_neighbor = False
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        if dx == 0 and dy == 0:
                            continue
                        nx, ny = x + dx, y + dy
                        if 0 <= nx < self.width and 0 <= ny < self.height and px[nx, ny][3] >= alpha_threshold:
                            has_neighbor = True
                            break
                    if has_neighbor:
                        break
                if not has_neighbor:
                    orphans.append((x, y))
        for x, y in orphans:
            px[x, y] = (0, 0, 0, 0)
            removed += 1
        return removed

    def binarize_alpha(self, threshold: int = 128) -> "PixelCanvas":
        """Snap alpha strictly to 0 or 255 and clear RGB of transparent pixels."""
        px = self.img.load()
        for y in range(self.height):
            for x in range(self.width):
                r, g, b, a = px[x, y]
                if a >= threshold:
                    px[x, y] = (r, g, b, 255)
                else:
                    px[x, y] = (0, 0, 0, 0)
        return self

    def quantize_to_palette(self, palette_colors: Sequence[ColorLike]) -> "PixelCanvas":
        """Snap every visible pixel to the perceptually closest palette entry."""
        pal = [coerce_rgba(c) for c in palette_colors]
        if not pal:
            return self
        px = self.img.load()
        cache: Dict[Tuple[int, int, int], RGBA] = {}
        for y in range(self.height):
            for x in range(self.width):
                r, g, b, a = px[x, y]
                if a == 0:
                    px[x, y] = (0, 0, 0, 0)
                    continue
                rgb = (r, g, b)
                best = cache.get(rgb)
                if best is None:
                    best = min(pal, key=lambda c: color_dist_sq(rgb, c))
                    cache[rgb] = best
                px[x, y] = (best[0], best[1], best[2], a)
        return self

    def mirror_x(self) -> "PixelCanvas":
        c = PixelCanvas(self.width, self.height)
        c.img = self.img.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        return c

    def mirror_y(self) -> "PixelCanvas":
        c = PixelCanvas(self.width, self.height)
        c.img = self.img.transpose(Image.Transpose.FLIP_TOP_BOTTOM)
        return c

    def rotate_90(self, k: int = 1) -> "PixelCanvas":
        k = k % 4
        im = self.img
        if k == 1:
            im = im.transpose(Image.Transpose.ROTATE_90)
        elif k == 2:
            im = im.transpose(Image.Transpose.ROTATE_180)
        elif k == 3:
            im = im.transpose(Image.Transpose.ROTATE_270)
        else:
            im = im.copy()
        c = PixelCanvas(im.width, im.height)
        c.img = im
        return c

    def shift_wrap(self, dx: int, dy: int) -> "PixelCanvas":
        """Toroidally wrap pixels for seamless repeating block texture authoring."""
        out = PixelCanvas(self.width, self.height)
        src = self.img.load()
        dst = out.img.load()
        for y in range(self.height):
            ny = (y + dy) % self.height
            for x in range(self.width):
                nx = (x + dx) % self.width
                dst[nx, ny] = src[x, y]
        return out

    def upscale_nearest(self, factor: int) -> "PixelCanvas":
        factor = int(factor)
        if factor <= 1:
            return self.copy()
        im = self.img.resize((self.width * factor, self.height * factor), Image.Resampling.NEAREST)
        c = PixelCanvas(im.width, im.height)
        c.img = im
        return c

    def to_image(self) -> Image.Image:
        return self.img.copy()

    def save(self, path: Union[str, Path]) -> Path:
        out_path = Path(path)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        self.img.save(out_path, format="PNG")
        return out_path


# ==============================================================================
# 3. Animated Strip & .mcmeta Helpers
# ==============================================================================


def pack_sprite_strip(
    frames: Sequence[Union[PixelCanvas, Image.Image, str, Path]],
    output_path: Union[str, Path],
) -> Tuple[int, int, int]:
    """Pack equal-size square frames vertically into a Minecraft animated strip."""
    if not frames:
        raise ValueError("No frames supplied to pack_sprite_strip")
    imgs: List[Image.Image] = []
    for item in frames:
        if isinstance(item, PixelCanvas):
            imgs.append(item.img.convert("RGBA"))
        elif isinstance(item, Image.Image):
            imgs.append(item.convert("RGBA"))
        else:
            imgs.append(Image.open(item).convert("RGBA"))
    w, h = imgs[0].size
    if w != h:
        raise ValueError(f"Animated Minecraft frames should be square, got {w}x{h}")
    for idx, im in enumerate(imgs[1:], start=1):
        if im.size != (w, h):
            raise ValueError(f"Frame {idx} size {im.size} does not match frame 0 size {(w, h)}")
    strip = Image.new("RGBA", (w, h * len(imgs)), (0, 0, 0, 0))
    for idx, im in enumerate(imgs):
        strip.paste(im, (0, idx * h))
    out = Path(output_path)
    out.parent.mkdir(parents=True, exist_ok=True)
    strip.save(out, format="PNG")
    return (w, h * len(imgs), len(imgs))


def write_mcmeta(
    png_path: Union[str, Path],
    frame_count: int,
    frametime: int = 2,
    interpolate: bool = False,
    custom_frames: Optional[Sequence[Union[int, Dict[str, int]]]] = None,
) -> Path:
    """Write a valid <png_path>.mcmeta animation definition file."""
    meta_path = Path(f"{png_path}.mcmeta")
    if custom_frames is not None:
        frames_payload = list(custom_frames)
    else:
        frames_payload = [{"index": i, "time": int(frametime)} for i in range(int(frame_count))]
    payload = {
        "animation": {
            "interpolate": bool(interpolate),
            "frames": frames_payload,
        }
    }
    meta_path.parent.mkdir(parents=True, exist_ok=True)
    meta_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    return meta_path


# ==============================================================================
# 4. Automated Minecraft Texture QA Inspector
# ==============================================================================


def _is_power_of_two(n: int) -> bool:
    return n > 0 and (n & (n - 1)) == 0


def _find_sibling_3d_model(png_path: Path) -> Optional[Path]:
    """Return sibling Minecraft 3D item/block model JSON if it defines 'elements'."""
    parts = list(png_path.parts)
    try:
        tex_idx = parts.index("textures")
    except ValueError:
        return None
    if tex_idx + 2 >= len(parts):
        return None
    sub_folder = parts[tex_idx + 1]  # 'item' or 'block'
    if sub_folder not in ("item", "block"):
        return None
    stem = png_path.stem
    models_root = Path(*parts[:tex_idx]) / "models" / sub_folder
    candidates = [models_root / f"{stem}.json"]
    if stem.endswith("_clean"):
        candidates.append(models_root / f"{stem[:-6]}.json")
    for cand in candidates:
        if cand.is_file():
            try:
                data = json.loads(cand.read_text(encoding="utf-8"))
                if "elements" in data:
                    return cand
            except Exception:
                pass
    return None


def _detect_model_is_3d(png_path: Path) -> bool:
    return _find_sibling_3d_model(png_path) is not None


def _extract_model_uv_info(model_path: Path, tex_w: int, tex_h: int) -> Dict[str, object]:
    """Parse 3D java_block model elements and convert normalized 0..16 UVs to pixel rects."""
    data = json.loads(model_path.read_text(encoding="utf-8"))
    elements = data.get("elements", [])
    declared_size = data.get("texture_size")
    face_count = 0
    oob_faces = 0
    unique_uvs: Dict[Tuple[float, float, float, float], Tuple[int, int, int, int]] = {}
    for elem in elements:
        for face in elem.get("faces", {}).values():
            uv = face.get("uv")
            if not uv or len(uv) != 4:
                continue
            face_count += 1
            u1, v1, u2, v2 = [float(v) for v in uv]
            if min(u1, u2) < -0.01 or max(u1, u2) > 16.01 or min(v1, v2) < -0.01 or max(v1, v2) > 16.01:
                oob_faces += 1
            x0 = max(0, min(tex_w, int(math.floor(min(u1, u2) * tex_w / 16.0))))
            y0 = max(0, min(tex_h, int(math.floor(min(v1, v2) * tex_h / 16.0))))
            x1 = max(0, min(tex_w, int(math.ceil(max(u1, u2) * tex_w / 16.0))))
            y1 = max(0, min(tex_h, int(math.ceil(max(v1, v2) * tex_h / 16.0))))
            key = (round(min(u1, u2), 3), round(min(v1, v2), 3), round(max(u1, u2), 3), round(max(v1, v2), 3))
            unique_uvs[key] = (x0, y0, x1, y1)
    return {
        "model_path": str(model_path),
        "elements": len(elements),
        "faces": face_count,
        "oob_faces": oob_faces,
        "declared_texture_size": declared_size,
        "unique_rects": list(unique_uvs.values()),
    }


def infer_category(png_path: Path) -> str:
    norm = png_path.as_posix().lower()
    name = png_path.name.lower()
    if name.endswith("_glowmask.png"):
        return "glowmask"
    if Path(f"{png_path}.mcmeta").is_file():
        return "animated"
    if "/spell_icons/" in norm or "/gui/" in norm:
        return "spell_icon"
    if "/mob_effect/" in norm:
        return "mob_effect"
    if "/entity/" in norm:
        return "entity"
    if "/effect/" in norm or "/spell/" in norm:
        return "effect"
    if "/block/" in norm:
        return "uv_atlas" if _detect_model_is_3d(png_path) else "block"
    if "/item/" in norm:
        return "uv_atlas" if _detect_model_is_3d(png_path) else "item"
    return "item"


def detect_logical_scale(img: Image.Image) -> int:
    """Detect the largest power-of-two exact block repeat factor (1, 2, 4, or 8)."""
    w, h = img.size
    px = img.load()
    for factor in (8, 4, 2):
        if w % factor != 0 or h % factor != 0:
            continue
        if w // factor < 8 or h // factor < 8:
            continue
        exact = True
        for by in range(0, h, factor):
            for bx in range(0, w, factor):
                ref = px[bx, by]
                for dy in range(factor):
                    for dx in range(factor):
                        if px[bx + dx, by + dy] != ref:
                            exact = False
                            break
                    if not exact:
                        break
                if not exact:
                    break
            if not exact:
                break
        if exact:
            return factor
    return 1


def count_orphans_on_frame(img: Image.Image, logical_scale: int = 1, alpha_threshold: int = 128) -> int:
    if logical_scale > 1:
        img = img.resize((img.width // logical_scale, img.height // logical_scale), Image.Resampling.NEAREST)
    w, h = img.size
    px = img.load()
    orphans = 0
    for y in range(h):
        for x in range(w):
            if px[x, y][3] < alpha_threshold:
                continue
            has_n = False
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    if dx == 0 and dy == 0:
                        continue
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < w and 0 <= ny < h and px[nx, ny][3] >= alpha_threshold:
                        has_n = True
                        break
                if has_n:
                    break
            if not has_n:
                orphans += 1
    return orphans


def compute_tile_seam_score(img: Image.Image) -> float:
    """Return average RGB edge delta across top-bottom and left-right tile seams (lower = smoother)."""
    w, h = img.size
    px = img.load()
    diffs = []
    for x in range(w):
        top = px[x, 0]
        bot = px[x, h - 1]
        diffs.append(math.sqrt(color_dist_sq(top, bot)) / 3.0)
    for y in range(h):
        left = px[0, y]
        right = px[w - 1, y]
        diffs.append(math.sqrt(color_dist_sq(left, right)) / 3.0)
    return sum(diffs) / max(1, len(diffs))


def inspect_texture(png_path: Path, category: str = "auto") -> Dict[str, object]:
    resolved_cat = infer_category(png_path) if category == "auto" else category
    errors: List[str] = []
    warnings: List[str] = []
    notes: List[str] = []

    im = Image.open(png_path).convert("RGBA")
    w, h = im.size
    px = im.load()

    # Check animated strip / mcmeta
    mcmeta_path = Path(f"{png_path}.mcmeta")
    is_strip = resolved_cat == "animated" or mcmeta_path.is_file()
    frame_count = 1
    if is_strip:
        if h % w != 0:
            errors.append(f"Animated strip height ({h}) is not a multiple of frame width ({w})")
        else:
            frame_count = h // w
            notes.append(f"Animated strip: {frame_count} frames of {w}x{w}")
        if not mcmeta_path.is_file():
            errors.append(f"Missing companion .mcmeta file: {mcmeta_path.name}")
        else:
            try:
                meta = json.loads(mcmeta_path.read_text(encoding="utf-8"))
                anim = meta.get("animation", {})
                if anim.get("interpolate", False):
                    warnings.append(".mcmeta uses interpolate=true (causes soft blur between crisp pixel art frames)")
                if "frametime" in anim:
                    ft = anim["frametime"]
                    if isinstance(ft, bool) or not isinstance(ft, int) or ft <= 0:
                        errors.append(f".mcmeta invalid frametime={ft!r} (must be positive integer >= 1)")
                for f_entry in anim.get("frames", []):
                    if isinstance(f_entry, dict):
                        f_idx = f_entry["index"]
                        if "time" in f_entry:
                            f_time = f_entry["time"]
                            if isinstance(f_time, bool) or not isinstance(f_time, int) or f_time <= 0:
                                errors.append(
                                    f".mcmeta invalid frame time={f_time!r} for index {f_idx} (must be positive integer >= 1)"
                                )
                    else:
                        f_idx = int(f_entry)
                    if f_idx < 0 or f_idx >= frame_count:
                        errors.append(f".mcmeta references out-of-range frame index {f_idx} (valid: 0..{frame_count - 1})")
            except Exception as exc:
                errors.append(f"Invalid .mcmeta JSON: {exc}")
    else:
        if not _is_power_of_two(w) or not _is_power_of_two(h):
            warnings.append(f"Non-power-of-two dimensions ({w}x{h}) — mipmapping may blur in Minecraft")
        if resolved_cat in ("item", "block", "spell_icon", "mob_effect") and w != h:
            errors.append(f"Category '{resolved_cat}' requires square texture, got {w}x{h}")

    # Alpha & Color Statistics
    opaque_px = 0
    trans_px = 0
    semi_px = 0
    unique_rgb: set[Tuple[int, int, int]] = set()
    dirty_trans_px = 0
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a == 0:
                trans_px += 1
                if r != 0 or g != 0 or b != 0:
                    dirty_trans_px += 1
            elif a == 255:
                opaque_px += 1
                unique_rgb.add((r, g, b))
            else:
                semi_px += 1
                unique_rgb.add((r, g, b))

    if semi_px > 0:
        if resolved_cat == "item":
            errors.append(
                f"Found {semi_px} semi-transparent pixels (0<a<255) on 2D item/generated sprite "
                f"— causes floating extruded 3D artifacts in Minecraft! Run binarize_alpha()."
            )
        elif resolved_cat in ("block", "uv_atlas"):
            warnings.append(f"Found {semi_px} semi-transparent pixels on '{resolved_cat}' texture")
        else:
            notes.append(f"Soft alpha pixels: {semi_px} (permitted for '{resolved_cat}')")

    if dirty_trans_px > 0:
        notes.append(f"{dirty_trans_px} transparent pixels carry non-zero RGB (clear to #00000000 to avoid mipmap halos)")

    # Logical grid scale & orphans (inspect first frame for strips)
    sample_frame = im.crop((0, 0, w, w)) if (is_strip and h >= w) else im
    logical_scale = detect_logical_scale(sample_frame) if sample_frame.width <= 128 and sample_frame.height <= 128 else 1
    logical_w = sample_frame.width // logical_scale
    logical_h = sample_frame.height // logical_scale
    if logical_scale > 1:
        notes.append(f"Clean {logical_scale}x nearest-neighbor grid detected (logical {logical_w}x{logical_h})")

    orphans = 0
    if resolved_cat in ("item", "animated"):
        if is_strip and frame_count > 1:
            frames_with_orphans: List[str] = []
            for fi in range(frame_count):
                fr = im.crop((0, fi * w, w, (fi + 1) * w))
                f_scale = detect_logical_scale(fr) if fr.width <= 128 and fr.height <= 128 else 1
                f_orph = count_orphans_on_frame(fr, logical_scale=f_scale)
                if f_orph > 0:
                    orphans += f_orph
                    frames_with_orphans.append(f"f{fi}:{f_orph}")
            if orphans > 0:
                warnings.append(
                    f"Detected {orphans} isolated 1px orphan pixel(s) across animated strip frames ({', '.join(frames_with_orphans)})"
                )
        else:
            orphans = count_orphans_on_frame(sample_frame, logical_scale=logical_scale)
            if orphans > 0:
                warnings.append(f"Detected {orphans} isolated 1px orphan pixel(s) on logical {logical_w}x{logical_h} grid")

    # Authentic 32x32 16-bit / 16x16 palette discipline & anti-compression checks
    num_colors = len(unique_rgb)
    if resolved_cat == "item":
        if logical_w <= 16:
            if num_colors > 32:
                errors.append(
                    f"Color count ({num_colors}) exceeds 16x16 authentic pixel art limit (max 32; ideal 8-16)"
                )
            elif num_colors > 16:
                warnings.append(
                    f"Color count ({num_colors}) above tight 8-16 color budget for 16x16 item"
                )
        elif logical_w <= 32:
            if num_colors > 48:
                errors.append(
                    f"Color count ({num_colors}) indicates compressed/blurry gradients on 32x32 sprite (max 48; ideal 12-24)"
                )
            elif num_colors > 24:
                warnings.append(f"Color count ({num_colors}) above tight 32x32 16-bit budget (ideal 12-24)")
        else:
            warnings.append(
                f"Legacy 2D item resolution ({w}x{h}) — authentic 32x32 16-bit pixel art is the project standard"
            )
            if num_colors > 64:
                errors.append(
                    f"Downscaled high-res illustration detected ({num_colors} colors on {w}x{h} 2D item) "
                    f"— remaster as crisp 32x32 16-bit pixel art (12-24 colors)"
                )
            elif num_colors > 32:
                warnings.append(f"High color count ({num_colors}) for a 2D pixel art item")
    elif resolved_cat == "block" and logical_w <= 32 and num_colors > 24:
        warnings.append(f"Color count ({num_colors}) above tight block palette budget (ideal 8-24)")

    # 3D java_block UV atlas audit (check sibling model JSON faces & transparent holes inside UV rects)
    if resolved_cat == "uv_atlas":
        model_path = _find_sibling_3d_model(png_path)
        if model_path is not None:
            uv_info = _extract_model_uv_info(model_path, w, h)
            if uv_info["oob_faces"]:
                errors.append(f"3D model {model_path.name} has {uv_info['oob_faces']} face(s) with UV coords outside [0, 16]")
            covered = bytearray(w * h)
            holes = 0
            for x0, y0, x1, y1 in uv_info["unique_rects"]:  # type: ignore[union-attr]
                for py in range(y0, y1):
                    for px_i in range(x0, x1):
                        idx = py * w + px_i
                        if not covered[idx]:
                            covered[idx] = 1
                            if px[px_i, py][3] == 0:
                                holes += 1
            cov_pct = (sum(covered) / max(1, w * h)) * 100.0
            notes.append(
                f"3D model {model_path.name}: {uv_info['elements']} elements, {uv_info['faces']} faces, "
                f"{len(uv_info['unique_rects'])} unique UV rects ({cov_pct:.1f}% atlas coverage)"
            )
            if holes > 0:
                notes.append(f"3D UV rects touch {holes} transparent pixel(s) (verify if intentional cutout or padding)")

    # Glowmask base alignment check
    if resolved_cat == "glowmask":
        base_name = png_path.name[:-len("_glowmask.png")] + ".png"
        base_path = png_path.with_name(base_name)
        if base_path.is_file():
            base_im = Image.open(base_path).convert("RGBA")
            if base_im.size != im.size:
                errors.append(f"Glowmask size {im.size} does not match base texture {base_path.name} ({base_im.size})")
            else:
                bpx = base_im.load()
                leak_px = 0
                for y in range(h):
                    for x in range(w):
                        if px[x, y][3] > 0 and bpx[x, y][3] == 0:
                            leak_px += 1
                if leak_px > 0:
                    warnings.append(f"{leak_px} glowmask pixel(s) illuminate transparent pixels of {base_path.name}")
                else:
                    notes.append(f"Aligned cleanly with base texture {base_path.name}")

    # Seamless tile check for flat repeating blocks
    if resolved_cat == "block" and w == h:
        seam = compute_tile_seam_score(im)
        notes.append(f"Seamless wrap edge delta: {seam:.1f} (lower = smoother tiling)")

    status = "FAIL" if errors else ("WARN" if warnings else "PASS")
    return {
        "path": str(png_path),
        "category": resolved_cat,
        "status": status,
        "width": w,
        "height": h,
        "logical_scale": logical_scale,
        "logical_size": f"{logical_w}x{logical_h}",
        "colors": num_colors,
        "opaque_pixels": opaque_px,
        "semi_transparent_pixels": semi_px,
        "transparent_pixels": trans_px,
        "orphan_pixels": orphans,
        "errors": errors,
        "warnings": warnings,
        "notes": notes,
    }


# ==============================================================================
# 5. Zoomed Multi-Background Visual QA Preview Sheet
# ==============================================================================


def _draw_checkerboard(img: Image.Image, x0: int, y0: int, w: int, h: int, cell: int = 8) -> None:
    draw = ImageDraw.Draw(img)
    c1 = (54, 58, 68, 255)
    c2 = (74, 79, 92, 255)
    for py in range(0, h, cell):
        for px in range(0, w, cell):
            col = c1 if ((px // cell) + (py // cell)) % 2 == 0 else c2
            draw.rectangle(
                [x0 + px, y0 + py, min(x0 + w - 1, x0 + px + cell - 1), min(y0 + h - 1, y0 + py + cell - 1)],
                fill=col,
            )


def _make_alpha_heatmap(frame: Image.Image) -> Image.Image:
    w, h = frame.size
    out = Image.new("RGBA", (w, h), (16, 16, 24, 255))
    src = frame.load()
    dst = out.load()
    for y in range(h):
        for x in range(w):
            a = src[x, y][3]
            if a == 0:
                dst[x, y] = (16, 16, 24, 255)
            elif a == 255:
                dst[x, y] = (64, 96, 128, 255)
            else:
                # Neon magenta screams any semi-transparent fringe leak
                dst[x, y] = (255, 0, 204, 255)
    return out


def _draw_pixel_grid(draw: ImageDraw.ImageDraw, x0: int, y0: int, w: int, h: int, step: int) -> None:
    if step < 4:
        return
    grid_col = (255, 255, 255, 36)
    for gx in range(step, w, step):
        draw.line([(x0 + gx, y0), (x0 + gx, y0 + h - 1)], fill=grid_col)
    for gy in range(step, h, step):
        draw.line([(x0, y0 + gy), (x0 + w - 1, y0 + gy)], fill=grid_col)


def generate_preview_sheet(
    input_path: Path,
    output_path: Path,
    scale: Optional[int] = None,
    show_grid: bool = False,
    frame_index: int = 0,
) -> Path:
    im = Image.open(input_path).convert("RGBA")
    w, h = im.size
    if h > w and h % w == 0:
        total_frames = h // w
        idx = max(0, min(total_frames - 1, frame_index))
        frame = im.crop((0, idx * w, w, (idx + 1) * w))
        frame_label = f"frame {idx}/{total_frames - 1}"
    else:
        frame = im
        frame_label = "single"

    fw, fh = frame.size
    if scale is None:
        max_dim = max(fw, fh)
        scale = max(1, min(16, 256 // max(1, max_dim)))

    panel_w = fw * scale
    panel_h = fh * scale
    pad = 16
    header_h = 54
    label_h = 20
    palette_h = 56
    # 4 zoomed panels on row 1 + 1x slot sidebar on top right
    cols = 4
    total_w = pad + cols * (panel_w + pad)
    total_h = header_h + label_h + panel_h + pad + palette_h + pad

    sheet = Image.new("RGBA", (total_w, total_h), (22, 24, 34, 255))
    draw = ImageDraw.Draw(sheet)

    report = inspect_texture(input_path)
    title = (
        f"ZOLTRAAK PIXEL QA | {input_path.name} ({w}x{h}, {frame_label}) "
        f"| logical={report['logical_size']} | colors={report['colors']} "
        f"| semiAlpha={report['semi_transparent_pixels']} | status={report['status']}"
    )
    draw.rectangle([0, 0, total_w, header_h - 4], fill=(30, 33, 48, 255))
    draw.text((pad, 10), title, fill=(235, 245, 255, 255))
    draw.text(
        (pad, 28),
        f"Scale: {scale}x | Category: {report['category']} | Magenta in Alpha Map = Semi-Transparent (0<a<255)",
        fill=(158, 174, 200, 255),
    )

    # 1x actual-size inventory slot badge in top-right header (when small enough)
    if fw <= 64 and fh <= 64:
        slot_s = min(40, max(20, fw))
        sx = total_w - pad - slot_s - 6
        sy = 5
        draw.rectangle([sx - 3, sy - 3, sx + slot_s + 2, sy + slot_s + 2], fill=(55, 55, 55, 255))
        draw.rectangle([sx - 1, sy - 1, sx + slot_s, sy + slot_s], fill=(139, 139, 139, 255))
        mini = frame.resize((slot_s, slot_s), Image.Resampling.NEAREST) if fw > slot_s else frame
        sheet.alpha_composite(mini, (sx + (slot_s - mini.width) // 2, sy + (slot_s - mini.height) // 2))

    zoomed = frame.resize((panel_w, panel_h), Image.Resampling.NEAREST)
    alpha_zoom = _make_alpha_heatmap(frame).resize((panel_w, panel_h), Image.Resampling.NEAREST)

    panels = [
        ("1. MC Inventory Grey (#8B8B8B)", "solid", (139, 139, 139, 255), zoomed),
        ("2. Dark Night / Void (#161622)", "solid", (22, 22, 34, 255), zoomed),
        ("3. Transparency Checkerboard", "checker", (0, 0, 0, 0), zoomed),
        ("4. Alpha-Leak Map (Pink=Semi)", "solid", (16, 16, 24, 255), alpha_zoom),
    ]

    logical_scale = int(report["logical_scale"])
    grid_step = scale * logical_scale

    y_panel = header_h + label_h
    for i, (label, mode, bg_col, fg_img) in enumerate(panels):
        x_panel = pad + i * (panel_w + pad)
        draw.text((x_panel, header_h + 2), label, fill=(208, 218, 235, 255))
        draw.rectangle([x_panel - 1, y_panel - 1, x_panel + panel_w, y_panel + panel_h], outline=(76, 84, 108, 255))
        if mode == "checker":
            _draw_checkerboard(sheet, x_panel, y_panel, panel_w, panel_h, cell=max(6, scale))
        else:
            draw.rectangle([x_panel, y_panel, x_panel + panel_w - 1, y_panel + panel_h - 1], fill=bg_col)
        sheet.alpha_composite(fg_img, (x_panel, y_panel))
        if show_grid and i < 3:
            overlay = Image.new("RGBA", (panel_w, panel_h), (0, 0, 0, 0))
            _draw_pixel_grid(ImageDraw.Draw(overlay), 0, 0, panel_w, panel_h, grid_step)
            sheet.alpha_composite(overlay, (x_panel, y_panel))

    # Bottom extracted palette swatch bar (top 24 opaque/visible colors by frequency, sorted by luminance)
    fpx = frame.load()
    counts: collections.Counter[Tuple[int, int, int]] = collections.Counter()
    for py in range(fh):
        for px_i in range(fw):
            r, g, b, a = fpx[px_i, py]
            if a > 0:
                counts[(r, g, b)] += 1
    top_colors = [c for c, _ in counts.most_common(24)]
    top_colors.sort(key=color_luminance)

    y_pal = y_panel + panel_h + pad
    draw.text(
        (pad, y_pal),
        f"Extracted Palette ({len(counts)} unique RGB; showing top {len(top_colors)} sorted dark -> bright):",
        fill=(185, 198, 222, 255),
    )
    if top_colors:
        swatch_y = y_pal + 18
        avail_w = total_w - 2 * pad
        sw_w = max(16, min(42, avail_w // len(top_colors)))
        for idx, rgb in enumerate(top_colors):
            sx = pad + idx * sw_w
            draw.rectangle([sx, swatch_y, sx + sw_w - 3, swatch_y + 28], fill=(rgb[0], rgb[1], rgb[2], 255), outline=(65, 72, 92, 255))

    output_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(output_path, format="PNG")
    return output_path


def _draw_mc_slot(sheet: Image.Image, draw: ImageDraw.ImageDraw, x: int, y: int, sprite: Image.Image, slot_px: int = 36) -> None:
    """Render a realistic beveled Minecraft GUI inventory slot containing the sprite."""
    # Outer dark top-left bevel, light bottom-right bevel, #8B8B8B interior
    draw.rectangle([x, y, x + slot_px - 1, y + slot_px - 1], fill=(139, 139, 139, 255))
    draw.line([(x, y), (x + slot_px - 2, y)], fill=(55, 55, 55, 255))
    draw.line([(x, y), (x, y + slot_px - 2)], fill=(55, 55, 55, 255))
    draw.line([(x + 1, y + slot_px - 1), (x + slot_px - 1, y + slot_px - 1)], fill=(255, 255, 255, 255))
    draw.line([(x + slot_px - 1, y + 1), (x + slot_px - 1, y + slot_px - 1)], fill=(255, 255, 255, 255))
    inner = slot_px - 4
    scaled = sprite.resize((inner, inner), Image.Resampling.NEAREST)
    sheet.alpha_composite(scaled, (x + 2, y + 2))


def generate_comparison_sheet(
    pairs: Sequence[Tuple[Path, Path]],
    output_path: Path,
    panel_size: int = 192,
    show_grid: bool = False,
) -> Path:
    """Render a studio Before-vs-After remaster comparison board for one or more texture pairs."""
    if not pairs:
        raise ValueError("No (before, after) pairs supplied to generate_comparison_sheet")

    pad = 16
    top_banner_h = 44
    row_header_h = 46
    label_h = 18
    swatch_h = 26
    row_gap = 18
    # 4 main panels per row: BEFORE (MC Grey) | BEFORE Alpha Map | AFTER (MC Grey) | AFTER (Dark Void)
    cols = 4
    total_w = pad + cols * (panel_size + pad)
    row_h = row_header_h + label_h + panel_size + 10 + swatch_h
    total_h = top_banner_h + len(pairs) * (row_h + row_gap) + pad

    board = Image.new("RGBA", (total_w, total_h), (20, 22, 32, 255))
    draw = ImageDraw.Draw(board)

    draw.rectangle([0, 0, total_w, top_banner_h - 2], fill=(28, 32, 48, 255))
    draw.text(
        (pad, 8),
        "ZOLTRAAK AUTHENTIC PIXEL ART REMASTER - BEFORE vs AFTER QA BOARD",
        fill=(240, 248, 255, 255),
    )
    draw.text(
        (pad, 25),
        "Panels normalized to 192x192 Nearest-Neighbor | Right header shows live Minecraft GUI slots (1x 16px & 2x 32px)",
        fill=(152, 170, 200, 255),
    )

    y_cursor = top_banner_h + 6
    for old_path, new_path in pairs:
        old_im = Image.open(old_path).convert("RGBA")
        new_im = Image.open(new_path).convert("RGBA")
        old_rep = inspect_texture(old_path, category="item")
        new_rep = inspect_texture(new_path, category="item")

        # Row header bar
        draw.rectangle([pad - 4, y_cursor, total_w - pad + 4, y_cursor + row_header_h - 4], fill=(32, 36, 54, 255))
        draw.text(
            (pad + 4, y_cursor + 5),
            f"{new_path.stem.upper()}",
            fill=(255, 232, 138, 255),
        )
        draw.text(
            (pad + 4, y_cursor + 22),
            f"OLD: {old_rep['width']}x{old_rep['height']} | {old_rep['colors']} colors | semiAlpha={old_rep['semi_transparent_pixels']} [{old_rep['status']}]"
            f"   --->   NEW: {new_rep['width']}x{new_rep['height']} | {new_rep['colors']} colors | semiAlpha={new_rep['semi_transparent_pixels']} [{new_rep['status']}]",
            fill=(206, 220, 240, 255),
        )

        # Live Minecraft inventory slot previews (Old 2x, New 2x, New 1x actual 16px)
        slot_y = y_cursor + 3
        sx_new_1x = total_w - pad - 22
        sx_new_2x = sx_new_1x - 42
        sx_old_2x = sx_new_2x - 44
        _draw_mc_slot(board, draw, sx_old_2x, slot_y, old_im, slot_px=36)
        _draw_mc_slot(board, draw, sx_new_2x, slot_y, new_im, slot_px=36)
        _draw_mc_slot(board, draw, sx_new_1x, slot_y + 8, new_im, slot_px=20)

        old_zoom = old_im.resize((panel_size, panel_size), Image.Resampling.NEAREST)
        old_alpha = _make_alpha_heatmap(old_im).resize((panel_size, panel_size), Image.Resampling.NEAREST)
        new_zoom = new_im.resize((panel_size, panel_size), Image.Resampling.NEAREST)

        new_dim = f"{new_im.width}x{new_im.height}"
        row_panels = [
            ("BEFORE: Old on MC Grey", (139, 139, 139, 255), old_zoom, False),
            ("BEFORE: Alpha Leaks (Pink)", (16, 16, 24, 255), old_alpha, False),
            (f"AFTER: New {new_dim} on MC Grey", (139, 139, 139, 255), new_zoom, show_grid),
            (f"AFTER: New {new_dim} on Dark Void", (22, 22, 34, 255), new_zoom, show_grid),
        ]

        y_lbl = y_cursor + row_header_h
        y_pan = y_lbl + label_h
        new_grid_step = max(4, panel_size // max(1, new_im.width))

        for i, (lbl, bg_col, fg, use_grid) in enumerate(row_panels):
            x_pan = pad + i * (panel_size + pad)
            lbl_col = (140, 240, 190, 255) if i >= 2 else (225, 165, 165, 255)
            draw.text((x_pan, y_lbl + 1), lbl, fill=lbl_col)
            draw.rectangle([x_pan - 1, y_pan - 1, x_pan + panel_size, y_pan + panel_size], outline=(76, 84, 108, 255))
            draw.rectangle([x_pan, y_pan, x_pan + panel_size - 1, y_pan + panel_size - 1], fill=bg_col)
            board.alpha_composite(fg, (x_pan, y_pan))
            if use_grid:
                ov = Image.new("RGBA", (panel_size, panel_size), (0, 0, 0, 0))
                _draw_pixel_grid(ImageDraw.Draw(ov), 0, 0, panel_size, panel_size, new_grid_step)
                board.alpha_composite(ov, (x_pan, y_pan))

        # Swatch strip showing exact palette used by the NEW 16x16 sprite
        npx = new_im.load()
        used_rgb = sorted(
            {(npx[x, y][0], npx[x, y][1], npx[x, y][2]) for y in range(new_im.height) for x in range(new_im.width) if npx[x, y][3] > 0},
            key=color_luminance,
        )
        y_sw = y_pan + panel_size + 8
        draw.text((pad, y_sw + 5), f"NEW PALETTE ({len(used_rgb)} colors):", fill=(176, 194, 224, 255))
        sw_start = pad + 166
        sw_w = 24
        for idx, rgb in enumerate(used_rgb[:24]):
            sx = sw_start + idx * (sw_w + 3)
            draw.rectangle([sx, y_sw + 1, sx + sw_w - 1, y_sw + 21], fill=(rgb[0], rgb[1], rgb[2], 255), outline=(74, 82, 104, 255))

        y_cursor += row_h + row_gap

    output_path.parent.mkdir(parents=True, exist_ok=True)
    board.save(output_path, format="PNG")
    return output_path


def _resolve_model_primary_texture(model_path: Path) -> Path:
    """Resolve primary zoltraak_cinematic:<subpath> PNG from a 3D model JSON."""
    data = json.loads(model_path.read_text(encoding="utf-8"))
    textures = data.get("textures", {})
    chosen = None
    for pref in ("0", "texture", "all"):
        val = textures.get(pref)
        if isinstance(val, str) and ":" in val and not val.startswith("#"):
            chosen = val
            break
    if chosen is None:
        for val in textures.values():
            if isinstance(val, str) and ":" in val and not val.startswith("#"):
                chosen = val
                break
    if chosen is None:
        raise ValueError(f"No concrete texture reference found in {model_path}")
    ns, sub = chosen.split(":", 1)
    parts = list(model_path.parts)
    if "assets" in parts:
        assets_root = Path(*parts[: parts.index("assets") + 1])
        return assets_root / ns / "textures" / f"{sub}.png"
    raise ValueError(f"Could not locate assets/ root from model path {model_path}")


def generate_uvmap_sheet(
    model_path: Path,
    output_path: Path,
    texture_override: Optional[Path] = None,
    scale: Optional[int] = None,
) -> Tuple[Path, Dict[str, object]]:
    """Render a 2-panel 3D java_block UV atlas wireframe overlay from a model JSON."""
    tex_path = texture_override if texture_override is not None else _resolve_model_primary_texture(model_path)
    im = Image.open(tex_path).convert("RGBA")
    w, h = im.size
    uv_info = _extract_model_uv_info(model_path, w, h)
    if scale is None:
        scale = max(2, min(12, 384 // max(1, max(w, h))))

    pw, ph = w * scale, h * scale
    pad = 16
    header_h = 52
    label_h = 20
    total_w = pad + 2 * (pw + pad)
    total_h = header_h + label_h + ph + pad

    sheet = Image.new("RGBA", (total_w, total_h), (20, 22, 32, 255))
    draw = ImageDraw.Draw(sheet)

    # Compute UV coverage & transparent holes
    px = im.load()
    covered = bytearray(w * h)
    hole_coords: List[Tuple[int, int]] = []
    for x0, y0, x1, y1 in uv_info["unique_rects"]:  # type: ignore[union-attr]
        for py in range(y0, y1):
            for px_i in range(x0, x1):
                idx = py * w + px_i
                if not covered[idx]:
                    covered[idx] = 1
                    if px[px_i, py][3] == 0:
                        hole_coords.append((px_i, py))
    cov_pct = (sum(covered) / max(1, w * h)) * 100.0
    rep = inspect_texture(tex_path, category="uv_atlas")

    draw.rectangle([0, 0, total_w, header_h - 4], fill=(30, 34, 50, 255))
    draw.text(
        (pad, 8),
        f"3D JAVA_BLOCK UV ATLAS MAP | {model_path.name} -> {tex_path.name} ({w}x{h}, {rep['colors']} colors)",
        fill=(242, 248, 255, 255),
    )
    draw.text(
        (pad, 27),
        f"Elements={uv_info['elements']} | Faces={uv_info['faces']} | Unique UV Rects={len(uv_info['unique_rects'])} | "
        f"Coverage={cov_pct:.1f}% | Transparent UV Pixels={len(hole_coords)} | texture_size={uv_info['declared_texture_size']}",
        fill=(158, 178, 210, 255),
    )

    zoomed = im.resize((pw, ph), Image.Resampling.NEAREST)
    y_pan = header_h + label_h

    # Panel 1: Clean Atlas Texture on Checkerboard
    x1_pan = pad
    draw.text((x1_pan, header_h + 2), "1. Atlas Texture (Nearest-Neighbor)", fill=(205, 220, 240, 255))
    draw.rectangle([x1_pan - 1, y_pan - 1, x1_pan + pw, y_pan + ph], outline=(76, 84, 108, 255))
    _draw_checkerboard(sheet, x1_pan, y_pan, pw, ph, cell=max(6, scale))
    sheet.alpha_composite(zoomed, (x1_pan, y_pan))

    # Panel 2: UV Wireframe Overlay (Cyan boxes = mapped 3D cube faces, Red = transparent UV pixel)
    x2_pan = pad + pw + pad
    draw.text((x2_pan, header_h + 2), "2. Mapped 3D UV Wireframe (Cyan=UV Rect, Pink=Empty UV px)", fill=(126, 232, 255, 255))
    draw.rectangle([x2_pan - 1, y_pan - 1, x2_pan + pw, y_pan + ph], outline=(76, 84, 108, 255))
    _draw_checkerboard(sheet, x2_pan, y_pan, pw, ph, cell=max(6, scale))
    sheet.alpha_composite(zoomed, (x2_pan, y_pan))

    overlay = Image.new("RGBA", (pw, ph), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    for hx, hy in hole_coords:
        od.rectangle([hx * scale, hy * scale, (hx + 1) * scale - 1, (hy + 1) * scale - 1], fill=(255, 0, 170, 145))
    # Draw subtle 4x4 quarter-atlas guide lines (0, 4, 8, 12, 16 in UV space)
    for q in (1, 2, 3):
        qx = int(round(pw * q / 4.0))
        qy = int(round(ph * q / 4.0))
        od.line([(qx, 0), (qx, ph - 1)], fill=(255, 215, 90, 90))
        od.line([(0, qy), (pw - 1, qy)], fill=(255, 215, 90, 90))
    for rx0, ry0, rx1, ry1 in uv_info["unique_rects"]:  # type: ignore[union-attr]
        if rx1 > rx0 and ry1 > ry0:
            od.rectangle(
                [rx0 * scale, ry0 * scale, rx1 * scale - 1, ry1 * scale - 1],
                outline=(72, 235, 255, 225),
            )
    sheet.alpha_composite(overlay, (x2_pan, y_pan))

    output_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(output_path, format="PNG")
    uv_info["texture_path"] = str(tex_path)
    uv_info["coverage_pct"] = round(cov_pct, 1)
    uv_info["transparent_uv_pixels"] = len(hole_coords)
    return output_path, uv_info


# ==============================================================================
# 6. Hybrid AI-to-Pixel Engine (`pixelize`)
# ==============================================================================


def _remove_background_flood(img: Image.Image, bg_key: str, tol: int) -> Image.Image:
    """Edge-connected 8-neighbor flood fill background removal."""
    im = img.convert("RGBA").copy()
    w, h = im.size
    px = im.load()

    if bg_key.lower() == "none":
        return im

    corners = [px[0, 0], px[w - 1, 0], px[0, h - 1], px[w - 1, h - 1]]
    if bg_key.lower() == "auto":
        # If corners are already transparent, preserve existing alpha
        if sum(1 for c in corners if c[3] < 24) >= 3:
            return im
        # Pick corner color closest to median / most common among border pixels
        border_samples = []
        for x in range(0, w, max(1, w // 32)):
            border_samples.append(px[x, 0][:3])
            border_samples.append(px[x, h - 1][:3])
        for y in range(0, h, max(1, h // 32)):
            border_samples.append(px[0, y][:3])
            border_samples.append(px[w - 1, y][:3])
        # Quantize slightly to find mode
        buckets = collections.Counter((r // 8 * 8, g // 8 * 8, b // 8 * 8) for r, g, b in border_samples)
        key_rgb = buckets.most_common(1)[0][0]
    else:
        key_rgb = hex_rgba(bg_key)[:3]

    # Perceptual threshold scaling
    tol_sq = float(tol * tol) * 8.5
    q = collections.deque()
    visited = bytearray(w * h)

    def try_seed(x: int, y: int) -> None:
        idx = y * w + x
        if visited[idx]:
            return
        c = px[x, y]
        if c[3] < 24 or color_dist_sq(c, key_rgb) <= tol_sq:
            visited[idx] = 1
            q.append((x, y))

    for x in range(w):
        try_seed(x, 0)
        try_seed(x, h - 1)
    for y in range(h):
        try_seed(0, y)
        try_seed(w - 1, y)

    while q:
        x, y = q.popleft()
        px[x, y] = (0, 0, 0, 0)
        for dy in (-1, 0, 1):
            ny = y + dy
            if ny < 0 or ny >= h:
                continue
            for dx in (-1, 0, 1):
                if dx == 0 and dy == 0:
                    continue
                nx = x + dx
                if nx < 0 or nx >= w:
                    continue
                idx = ny * w + nx
                if visited[idx]:
                    continue
                c = px[nx, ny]
                if c[3] < 24 or color_dist_sq(c, key_rgb) <= tol_sq:
                    visited[idx] = 1
                    q.append((nx, ny))

    # Anti-fringe pass: strip 1px halo pixels directly touching removed bg that are heavily tinted by key_rgb
    fringe_tol_sq = tol_sq * 2.1
    fringe_clear: List[Tuple[int, int]] = []
    for y in range(h):
        for x in range(w):
            c = px[x, y]
            if c[3] == 0:
                continue
            if color_dist_sq(c, key_rgb) <= fringe_tol_sq:
                touches_empty = False
                for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < w and 0 <= ny < h and px[nx, ny][3] == 0:
                        touches_empty = True
                        break
                if touches_empty:
                    fringe_clear.append((x, y))
    for x, y in fringe_clear:
        px[x, y] = (0, 0, 0, 0)

    return im


def _quantize_adaptive(canvas: PixelCanvas, max_colors: int) -> PixelCanvas:
    """Adaptive Median-Cut quantization on visible pixels only, preserving exact alpha."""
    im = canvas.img
    w, h = im.size
    px = im.load()
    visible_rgb: List[Tuple[int, int, int]] = []
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a > 0:
                visible_rgb.append((r, g, b))
    if len(set(visible_rgb)) <= max_colors or not visible_rgb:
        return canvas
    # Build compact RGB strip of visible pixels so transparent (0,0,0) doesn't steal palette slots
    strip = Image.new("RGB", (len(visible_rgb), 1))
    strip.putdata(visible_rgb)
    q_strip = strip.quantize(colors=max(2, max_colors), method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    pal_raw = q_strip.getpalette() or []
    used_indices = sorted(set(q_strip.getdata()))
    palette_colors: List[RGBA] = []
    for idx in used_indices:
        base = idx * 3
        if base + 2 < len(pal_raw):
            palette_colors.append((pal_raw[base], pal_raw[base + 1], pal_raw[base + 2], 255))
    return canvas.quantize_to_palette(palette_colors)


def pixelize_image(
    input_path: Path,
    output_path: Path,
    final_size: int = 64,
    logical_size: int = 32,
    palette_name: str = "auto",
    max_colors: int = 24,
    bg_key: str = "auto",
    bg_tol: int = 42,
    hard_alpha: int = 140,
    padding: int = 2,
    clean_orphans: bool = True,
    outline: str = "none",
) -> PixelCanvas:
    src = Image.open(input_path).convert("RGBA")
    keyed = _remove_background_flood(src, bg_key=bg_key, tol=bg_tol)

    # Tight crop to visible content
    bbox = keyed.getbbox()
    if bbox is not None:
        keyed = keyed.crop(bbox)

    # Fit inside logical grid with margin (reserve 1 extra pixel on each side when adding outline)
    eff_pad = max(0, padding + (1 if outline.lower() != "none" else 0))
    inner = max(4, logical_size - 2 * eff_pad)
    kw, kh = keyed.size
    scale_ratio = min(inner / max(1, kw), inner / max(1, kh))
    nw = max(1, int(round(kw * scale_ratio)))
    nh = max(1, int(round(kh * scale_ratio)))
    resized = keyed.resize((nw, nh), Image.Resampling.BOX)

    canvas = PixelCanvas(logical_size, logical_size)
    ox = (logical_size - nw) // 2
    oy = (logical_size - nh) // 2
    canvas.img.paste(resized, (ox, oy))

    # Alpha threshold cleanup
    if hard_alpha > 0:
        canvas.binarize_alpha(hard_alpha)

    # Palette quantization
    if palette_name.lower() == "auto":
        _quantize_adaptive(canvas, max_colors=max_colors)
    else:
        if palette_name not in PALETTES:
            raise ValueError(f"Unknown palette '{palette_name}'. Available: {', '.join(sorted(PALETTES))}")
        canvas.quantize_to_palette(list(PALETTES[palette_name].values()))

    if clean_orphans:
        canvas.clean_orphans(alpha_threshold=128 if hard_alpha > 0 else 24)

    if outline.lower() == "sel-out":
        canvas.add_sel_out(darken=0.36, cool_shift=True)
    elif outline.lower() != "none":
        canvas.add_outline(hex_rgba(outline))

    # Final Nearest-Neighbor upscale if final_size > logical_size
    if final_size != logical_size:
        if final_size > logical_size and final_size % logical_size == 0:
            canvas = canvas.upscale_nearest(final_size // logical_size)
        else:
            im_final = canvas.img.resize((final_size, final_size), Image.Resampling.NEAREST)
            canvas = PixelCanvas.from_image(im_final)

    canvas.save(output_path)
    return canvas


# ==============================================================================
# 7. Palette Swatch Export
# ==============================================================================


def export_palette_swatch(palette_name: str, output_path: Path) -> Path:
    names = list(PALETTES.keys()) if palette_name == "all" else [palette_name]
    for n in names:
        if n not in PALETTES:
            raise ValueError(f"Unknown palette '{n}'. Available: {', '.join(sorted(PALETTES))}")

    sw_w, sw_h = 92, 46
    cols = 6
    pad = 14
    section_gap = 26
    total_w = pad + cols * (sw_w + 6) + pad
    total_h = pad
    for n in names:
        rows = math.ceil(len(PALETTES[n]) / cols)
        total_h += 24 + rows * (sw_h + 20) + section_gap

    img = Image.new("RGBA", (total_w, total_h), (20, 22, 32, 255))
    draw = ImageDraw.Draw(img)
    y = pad
    for n in names:
        draw.text((pad, y), f"PALETTE: {n.upper()} ({len(PALETTES[n])} colors)", fill=(230, 240, 255, 255))
        y += 22
        entries = list(PALETTES[n].items())
        for idx, (cname, rgba) in enumerate(entries):
            r = idx // cols
            c = idx % cols
            x = pad + c * (sw_w + 6)
            cy = y + r * (sw_h + 20)
            draw.rectangle([x, cy, x + sw_w - 1, cy + sw_h - 1], fill=rgba, outline=(90, 98, 120, 255))
            hx = rgba_hex(rgba)
            txt_col = (18, 18, 26, 255) if color_luminance(rgba) > 145 else (245, 248, 255, 255)
            draw.text((x + 6, cy + 6), hx, fill=txt_col)
            draw.text((x + 2, cy + sw_h + 3), cname[:14], fill=(176, 188, 212, 255))
        y += math.ceil(len(entries) / cols) * (sw_h + 20) + section_gap

    output_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(output_path, format="PNG")
    return output_path


# ==============================================================================
# 8. CLI Entry Point
# ==============================================================================


def _natural_sort_key(p: Path) -> List[Union[int, str]]:
    return [int(tok) if tok.isdigit() else tok.lower() for tok in re.split(r"(\d+)", p.name)]


def _cmd_inspect(args: argparse.Namespace) -> int:
    target = Path(args.target)
    if target.is_dir():
        files = sorted(target.rglob("*.png"))
    elif target.is_file():
        files = [target]
    else:
        print(f"[ERROR] Path not found: {target}", file=sys.stderr)
        return 2

    reports = [inspect_texture(f, category=args.category) for f in files]
    if args.json:
        print(json.dumps(reports, indent=2))
    else:
        pass_cnt = warn_cnt = fail_cnt = 0
        for rep in reports:
            st = rep["status"]
            if st == "PASS":
                pass_cnt += 1
            elif st == "WARN":
                warn_cnt += 1
            else:
                fail_cnt += 1
            try:
                rel = os.path.relpath(str(rep["path"]))
            except ValueError:
                rel = str(rep["path"])
            print(
                f"[{st:4s}] {rel} ({rep['width']}x{rep['height']}, cat={rep['category']}, "
                f"logical={rep['logical_size']}, colors={rep['colors']}, semiAlpha={rep['semi_transparent_pixels']})"
            )
            for err in rep["errors"]:  # type: ignore[union-attr]
                print(f"       ERROR: {err}")
            for warn in rep["warnings"]:  # type: ignore[union-attr]
                print(f"       WARN : {warn}")
            if args.verbose:
                for note in rep["notes"]:  # type: ignore[union-attr]
                    print(f"       INFO : {note}")
        print(f"\nSummary: {len(reports)} texture(s) -> PASS={pass_cnt}, WARN={warn_cnt}, FAIL={fail_cnt}")
    return 1 if any(r["status"] == "FAIL" for r in reports) else 0


def _cmd_preview(args: argparse.Namespace) -> int:
    out = generate_preview_sheet(
        Path(args.input),
        Path(args.output),
        scale=args.scale,
        show_grid=args.grid,
        frame_index=args.frame,
    )
    print(f"[OK] Preview QA sheet written to: {out}")
    return 0


def _cmd_compare(args: argparse.Namespace) -> int:
    raw = list(args.paths)
    if args.output:
        if len(raw) < 2 or len(raw) % 2 != 0:
            print("[ERROR] compare with -o requires pairs of <before> <after> paths", file=sys.stderr)
            return 2
        out_path = Path(args.output)
        pair_items = raw
    else:
        if len(raw) != 3:
            print("[ERROR] compare expects <before> <after> <output> OR pairs with -o <output>", file=sys.stderr)
            return 2
        pair_items = raw[:2]
        out_path = Path(raw[2])
    pairs = [(Path(pair_items[i]), Path(pair_items[i + 1])) for i in range(0, len(pair_items), 2)]
    out = generate_comparison_sheet(pairs, out_path, panel_size=args.panel_size, show_grid=args.grid)
    print(f"[OK] Before-vs-After QA board written to: {out}")
    return 0


def _cmd_uvmap(args: argparse.Namespace) -> int:
    tex_override = Path(args.texture) if args.texture else None
    out, info = generate_uvmap_sheet(Path(args.model), Path(args.output), texture_override=tex_override, scale=args.scale)
    print(
        f"[OK] 3D UV wireframe written to: {out} "
        f"(elements={info['elements']}, faces={info['faces']}, unique_rects={len(info['unique_rects'])}, "
        f"coverage={info['coverage_pct']}%, transparent_uv_px={info['transparent_uv_pixels']})"
    )
    return 0


def _cmd_pixelize(args: argparse.Namespace) -> int:
    out_path = Path(args.output)
    pixelize_image(
        input_path=Path(args.input),
        output_path=out_path,
        final_size=args.size,
        logical_size=args.logical,
        palette_name=args.palette,
        max_colors=args.colors,
        bg_key=args.bg_key,
        bg_tol=args.bg_tol,
        hard_alpha=args.hard_alpha,
        padding=args.padding,
        clean_orphans=args.clean_orphans,
        outline=args.outline,
    )
    rep = inspect_texture(out_path, category="item" if args.hard_alpha > 0 else "spell_icon")
    print(
        f"[OK] Pixelized {args.input} -> {out_path} "
        f"({rep['width']}x{rep['height']}, logical={rep['logical_size']}, "
        f"colors={rep['colors']}, semiAlpha={rep['semi_transparent_pixels']}, status={rep['status']})"
    )
    for err in rep["errors"]:  # type: ignore[union-attr]
        print(f"     ERROR: {err}")
    for warn in rep["warnings"]:  # type: ignore[union-attr]
        print(f"     WARN : {warn}")
    return 0 if rep["status"] != "FAIL" else 1


def _cmd_sheet(args: argparse.Namespace) -> int:
    frames: List[Path] = []
    for raw in args.inputs:
        p = Path(raw)
        if p.is_dir():
            frames.extend(sorted(p.glob("*.png"), key=_natural_sort_key))
        elif p.is_file():
            frames.append(p)
        else:
            print(f"[ERROR] Input not found: {p}", file=sys.stderr)
            return 2
    w, h, count = pack_sprite_strip(frames, args.output)
    print(f"[OK] Packed {count} frames into animated strip: {args.output} ({w}x{h})")
    if args.mcmeta:
        meta = write_mcmeta(args.output, frame_count=count, frametime=args.frame_time, interpolate=args.interpolate)
        print(f"[OK] Wrote animation metadata: {meta}")
    return 0


def _cmd_palette(args: argparse.Namespace) -> int:
    names = list(PALETTES.keys()) if args.name == "all" else [args.name]
    for n in names:
        if n not in PALETTES:
            print(f"[ERROR] Unknown palette '{n}'. Available: {', '.join(sorted(PALETTES))}", file=sys.stderr)
            return 2
        print(f"=== {n.upper()} ({len(PALETTES[n])} colors) ===")
        for cname, rgba in PALETTES[n].items():
            print(f"  {cname:16s} {rgba_hex(rgba)}  rgb{rgba[:3]}")
    if args.export_swatch:
        out = export_palette_swatch(args.name, Path(args.export_swatch))
        print(f"\n[OK] Exported palette swatch sheet: {out}")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="pixel_art_kit.py",
        description="Zoltraak: Cinematic Edition — Minecraft Pixel Art Studio Toolkit",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_ins = sub.add_parser("inspect", help="Audit PNG texture(s) for Minecraft pixel art invariants")
    p_ins.add_argument("target", help="PNG file or directory of PNG textures")
    p_ins.add_argument(
        "--category",
        default="auto",
        choices=["auto", "item", "block", "uv_atlas", "spell_icon", "mob_effect", "entity", "glowmask", "effect", "animated"],
    )
    p_ins.add_argument("--verbose", "-v", action="store_true", help="Print informational notes")
    p_ins.add_argument("--json", action="store_true", help="Emit machine-readable JSON")
    p_ins.set_defaults(func=_cmd_inspect)

    p_prev = sub.add_parser("preview", help="Render zoomed multi-background + alpha-leak + palette QA sheet")
    p_prev.add_argument("input", help="Source PNG texture")
    p_prev.add_argument("output", help="Destination QA preview PNG path")
    p_prev.add_argument("--scale", type=int, default=None, help="Integer zoom factor (default: auto)")
    p_prev.add_argument("--grid", action="store_true", help="Overlay subtle logical pixel grid")
    p_prev.add_argument("--frame", type=int, default=0, help="Frame index for vertical animated strips")
    p_prev.set_defaults(func=_cmd_preview)

    p_cmp = sub.add_parser("compare", help="Render Before-vs-After remaster comparison board")
    p_cmp.add_argument("paths", nargs="+", help="<before> <after> <output> OR <old1> <new1> ... with -o <output>")
    p_cmp.add_argument("-o", "--output", default=None, help="Destination comparison board PNG path")
    p_cmp.add_argument("--panel-size", type=int, default=192, help="Normalized zoom box size in px (default: 192)")
    p_cmp.add_argument("--grid", action="store_true", help="Overlay subtle pixel grid on AFTER panels")
    p_cmp.set_defaults(func=_cmd_compare)

    p_uv = sub.add_parser("uvmap", help="Render 3D java_block UV face wireframe overlay from a model JSON")
    p_uv.add_argument("model", help="Path to 3D models/item/*.json or models/block/*.json")
    p_uv.add_argument("output", help="Destination UV overlay PNG path")
    p_uv.add_argument("--texture", default=None, help="Optional PNG override (default: auto-resolved from model JSON)")
    p_uv.add_argument("--scale", type=int, default=None, help="Integer zoom factor (default: auto)")
    p_uv.set_defaults(func=_cmd_uvmap)

    p_pix = sub.add_parser("pixelize", help="Convert an AI concept image into crisp Minecraft pixel art")
    p_pix.add_argument("input", help="Source concept image")
    p_pix.add_argument("output", help="Output pixel art PNG path")
    p_pix.add_argument("--size", type=int, default=64, help="Final PNG size (default: 64)")
    p_pix.add_argument("--logical", type=int, default=32, help="Logical pixel grid resolution (default: 32)")
    p_pix.add_argument("--palette", default="auto", help="Theme palette name or 'auto' (default: auto)")
    p_pix.add_argument("--colors", type=int, default=24, help="Max colors when --palette auto (default: 24)")
    p_pix.add_argument("--bg-key", default="auto", help="Background key: auto, #RRGGBB, or none (default: auto)")
    p_pix.add_argument("--bg-tol", type=int, default=42, help="Background color distance tolerance (default: 42)")
    p_pix.add_argument("--hard-alpha", type=int, default=140, help="Binary alpha cutoff (0 = keep smooth alpha)")
    p_pix.add_argument("--padding", type=int, default=2, help="Logical pixel margin around sprite (default: 2)")
    p_pix.add_argument("--clean-orphans", action="store_true", help="Remove isolated 1px stray specks")
    p_pix.add_argument("--outline", default="none", help="Outline mode: none, sel-out, or #RRGGBB")
    p_pix.set_defaults(func=_cmd_pixelize)

    p_sh = sub.add_parser("sheet", help="Pack square PNG frames into a vertical animated strip")
    p_sh.add_argument("inputs", nargs="+", help="Frame PNG files or a directory of PNG frames")
    p_sh.add_argument("-o", "--output", required=True, help="Output vertical strip PNG path")
    p_sh.add_argument("--mcmeta", action="store_true", help="Also generate <output>.mcmeta")
    p_sh.add_argument("--frame-time", type=int, default=2, help="Ticks per frame (default: 2)")
    p_sh.add_argument("--interpolate", action="store_true", help="Set interpolate=true in .mcmeta")
    p_sh.set_defaults(func=_cmd_sheet)

    p_pal = sub.add_parser("palette", help="Display official Zoltraak theme color ramps")
    p_pal.add_argument("name", nargs="?", default="all", help="Palette name or 'all'")
    p_pal.add_argument("--export-swatch", default=None, help="Optional PNG path to save visual swatch sheet")
    p_pal.set_defaults(func=_cmd_palette)

    return parser


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    return int(args.func(args))


if __name__ == "__main__":
    raise SystemExit(main())

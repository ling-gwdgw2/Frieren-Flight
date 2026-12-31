# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Procedural Clean-Room 32x32 16-Bit Animated Spell Scroll Generator for Zoltraak: Cinematic Edition.

Generates 10 distinct, unmistakable 32x32 12-frame animated spell scroll strips (+ .png.mcmeta)
so players can identify every Zoltraak spell scroll at a glance in inventories, chests, and
Scroll Forges without reading tooltips:

  src/main/resources/assets/zoltraak_cinematic/textures/item/
    - scroll_zoltraak.png (+ .mcmeta)           [Zoltraak: Frieren Blast]
    - scroll_zoltraak_barrage.png (+ .mcmeta)   [Zoltraak: Rapid Barrage]
    - scroll_corrupted_zoltraak.png (+ .mcmeta) [Corrupted Zoltraak: Qual]
    - scroll_corrupted_barrage.png (+ .mcmeta)  [Corrupted Zoltraak: Rapid Barrage]
    - scroll_defense.png (+ .mcmeta)            [Defensive Magic]
    - scroll_flight.png (+ .mcmeta)             [Flight Magic]
    - scroll_gargantua.png (+ .mcmeta)          [Gargantua: Event Horizon + gargantua_scroll + scroll_black_hole]
    - scroll_explosion.png (+ .mcmeta)          [Explosion Magic]
    - scroll_ordinary_magic.png (+ .mcmeta)     [Ordinary Magic school fallback -> crisp 32x32 Zoltraak scroll]

Standards:
  - Native 32x32 per frame x 12 seamless looping frames = 32x384 vertical strip
  - Strict binary alpha (0 or 255), zero non-zero RGB on transparent pixels, zero orphan pixels
  - 14-20 hue-shifted 16-bit colors per scroll, .mcmeta interpolate=false, frametime=2
  - Pure Python 3 stdlib + Pillow (zero numpy dependency)

Usage:
  python tools/generate_spell_scrolls.py
"""

from __future__ import annotations

import json
import math
import sys
from pathlib import Path
from typing import Callable, List, Sequence, Tuple

from PIL import Image

BASE_DIR = Path(__file__).resolve().parent.parent
if str(BASE_DIR) not in sys.path:
    sys.path.insert(0, str(BASE_DIR))

from tools.pixel_art_kit import PixelCanvas, inspect_texture

OUT_DIR = BASE_DIR / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "textures" / "item"

NUM_FRAMES = 12
BAYER2 = ((0, 2), (3, 1))


# ---------------------------------------------------------------------------
# Scroll Base Geometry Helper (32x32, subtle heroic diagonal S-sway)
# ---------------------------------------------------------------------------

def _parch_bounds(y: int) -> Tuple[int, int]:
    """Return inclusive (left_x, right_x) of the parchment body for y in 8..23."""
    if y <= 11:
        shift = 0
    elif y <= 18:
        shift = -1
    else:
        shift = -2
    return 8 + shift, 25 + shift


def _in_parch_interior(x: int, y: int) -> bool:
    if y < 9 or y > 22:
        return False
    lx, rx = _parch_bounds(y)
    return (lx + 1) <= x <= (rx - 1)


def _draw_scroll_base(
    c: PixelCanvas,
    parch: Sequence[str],   # [outline, deep, sh, mid, hi]
    roller: Sequence[str],  # [outline, deep, mid, light, spec]
    finial_style: str,
    accent: Sequence[str],  # [dark, mid, bright, white]
    notched: bool = False,
) -> None:
    p_out, p_deep, p_sh, p_mid, p_hi = parch
    r_out, r_deep, r_mid, r_lt, r_sp = roller
    a_dark, a_mid, a_hi, a_wh = accent

    # 1. Parchment body (y = 8..23)
    for y in range(8, 24):
        lx, rx = _parch_bounds(y)
        r_trim = 1 if (notched and y in (12, 13, 19)) else 0
        rx_eff = rx - r_trim

        for x in range(lx, rx_eff + 1):
            if x == lx or x == rx_eff:
                c.px(x, y, p_out)
            elif y == 8:
                c.px(x, y, p_deep)
            elif y == 9:
                c.px(x, y, p_sh if x > lx + 2 else p_mid)
            elif y == 23:
                c.px(x, y, p_deep)
            elif y == 22:
                c.px(x, y, p_sh)
            elif x == lx + 1:
                c.px(x, y, p_hi)
            elif x == lx + 2:
                c.px(x, y, p_hi if (y % 2 == 0) else p_mid)
            elif x == rx_eff - 1:
                c.px(x, y, p_sh)
            elif x == rx_eff - 2 and y >= 15:
                c.px(x, y, p_sh if ((x + y) % 2 == 0) else p_mid)
            else:
                c.px(x, y, p_mid)

        if y in (10, 21):
            c.px(lx + 2, y, p_sh)
            c.px(rx_eff - 2, y, p_deep)

    # 2. Top & Bottom Cylindrical Rollers + Bespoke Finial Caps
    def draw_roller(x0: int, x1: int, y0: int, is_top: bool) -> None:
        for x in range(x0, x1 + 1):
            c.px(x, y0, r_out if x not in (x0 + 1, x0 + 2, x0 + 3) else r_deep)
            if x <= x0 + 6:
                c.px(x, y0 + 1, r_sp)
            elif x <= x1 - 4:
                c.px(x, y0 + 1, r_lt)
            else:
                c.px(x, y0 + 1, r_mid)
            if x <= x0 + 4:
                c.px(x, y0 + 2, r_lt)
            elif x <= x1 - 4:
                c.px(x, y0 + 2, r_mid)
            else:
                c.px(x, y0 + 2, r_deep)
            c.px(x, y0 + 3, r_deep)
            c.px(x, y0 + 4, r_out)

        for cx in (x0 + 1, x1 - 1):
            c.px(cx, y0 + 1, r_sp)
            c.px(cx, y0 + 2, r_lt)
            c.px(cx, y0 + 3, r_out)

        wrap_l, wrap_r = x0 + 2, x1 - 2
        for x in range(wrap_l, wrap_r + 1):
            c.px(x, y0 + 1, p_hi if x < (wrap_l + wrap_r) // 2 + 2 else p_mid)
            c.px(x, y0 + 2, p_mid if x < wrap_r - 2 else p_sh)
            c.px(x, y0 + 3, (p_sh if x < wrap_r - 3 else p_deep) if is_top else p_deep)

        mid_x = (x0 + x1) // 2
        if is_top:
            for dx in (-1, 0, 1):
                c.px(mid_x + dx, y0 + 1, r_sp if dx <= 0 else r_lt)
                c.px(mid_x + dx, y0 + 2, r_mid)
                c.px(mid_x + dx, y0 + 3, r_deep)
        else:
            for dx in (-2, -1, 0, 1, 2):
                c.px(mid_x + dx, y0, r_out)
                c.px(mid_x + dx, y0 + 4, r_out)
            for dx in (-2, 2):
                c.px(mid_x + dx, y0 + 1, r_lt if dx < 0 else r_mid)
                c.px(mid_x + dx, y0 + 2, r_mid if dx < 0 else r_deep)
                c.px(mid_x + dx, y0 + 3, r_deep)
            for dy in (1, 2, 3):
                for dx in (-1, 0, 1):
                    if dy == 1 and dx == -1:
                        col = a_wh
                    elif dy <= 2 and dx <= 0:
                        col = a_hi
                    elif dy == 3 and dx == 1:
                        col = a_dark
                    else:
                        col = a_mid
                    c.px(mid_x + dx, y0 + dy, col)

        for side in (-1, 1):
            bx = x0 - 1 if side == -1 else x1 + 1
            if finial_style == "crown":
                c.px(bx, y0 + 1, r_out)
                c.px(bx, y0 + 2, r_sp if side == -1 else r_lt)
                c.px(bx, y0 + 3, r_out)
                c.px(bx + side, y0 + 1, r_out)
                c.px(bx + side, y0 + 2, r_lt if side == -1 else r_mid)
                c.px(bx + side, y0 + 3, r_out)
                c.px(bx + 2 * side, y0 + 2, r_out)
            elif finial_style == "spire":
                c.px(bx, y0, r_out)
                c.px(bx, y0 + 1, r_sp if side == -1 else r_mid)
                c.px(bx, y0 + 2, r_lt if side == -1 else r_deep)
                c.px(bx, y0 + 3, r_out)
                c.px(bx + side, y0 + 1, r_out)
                c.px(bx + side, y0 + 2, a_hi if side == -1 else a_mid)
                c.px(bx + side, y0 + 3, r_out)
                c.px(bx + 2 * side, y0 + 2, r_out)
            elif finial_style == "horn":
                c.px(bx, y0 + 1, r_lt)
                c.px(bx, y0 + 2, r_mid)
                c.px(bx, y0 + 3, r_out)
                c.px(bx + side, y0, r_out)
                c.px(bx + side, y0 + 1, r_sp if side == -1 else r_lt)
                c.px(bx + side, y0 + 2, r_deep)
                c.px(bx + side, y0 + 3, r_out)
                c.px(bx + 2 * side, y0, r_lt if is_top else r_mid)
                c.px(bx + 2 * side, y0 + 1, r_out)
                if is_top:
                    c.px(bx + 2 * side, y0 - 1, r_out)
            elif finial_style == "fang":
                c.px(bx, y0, r_out)
                c.px(bx, y0 + 1, a_hi if side == -1 else a_mid)
                c.px(bx, y0 + 2, a_mid if side == -1 else a_dark)
                c.px(bx, y0 + 3, r_out)
                c.px(bx + side, y0 + 1, r_out)
                c.px(bx + side, y0 + 2, a_wh if side == -1 else a_hi)
                c.px(bx + side, y0 + 3, r_out)
                c.px(bx + 2 * side, y0 + 2, r_out)
            elif finial_style == "crystal":
                c.px(bx, y0, r_out)
                c.px(bx, y0 + 1, a_wh if side == -1 else a_hi)
                c.px(bx, y0 + 2, a_hi if side == -1 else a_mid)
                c.px(bx, y0 + 3, a_dark)
                c.px(bx, y0 + 4, r_out)
                c.px(bx + side, y0 + 1, r_out)
                c.px(bx + side, y0 + 2, a_wh if side == -1 else a_hi)
                c.px(bx + side, y0 + 3, r_out)
                c.px(bx + 2 * side, y0 + 2, r_out)
            elif finial_style == "wing":
                c.px(bx, y0, r_out)
                c.px(bx, y0 + 1, a_wh)
                c.px(bx, y0 + 2, a_hi)
                c.px(bx, y0 + 3, r_out)
                c.px(bx + side, y0 - 1, r_out)
                c.px(bx + side, y0, a_wh if side == -1 else a_hi)
                c.px(bx + side, y0 + 1, a_hi if side == -1 else a_mid)
                c.px(bx + side, y0 + 2, r_out)
                c.px(bx + 2 * side, y0, r_out)
                c.px(bx + 2 * side, y0 + 1, r_out)
            elif finial_style == "astrolabe":
                c.px(bx, y0, r_out)
                c.px(bx, y0 + 1, r_sp if side == -1 else r_lt)
                c.px(bx, y0 + 2, a_hi)
                c.px(bx, y0 + 3, r_deep)
                c.px(bx, y0 + 4, r_out)
                c.px(bx + side, y0 + 1, r_lt if side == -1 else r_mid)
                c.px(bx + side, y0 + 2, r_out)
                c.px(bx + side, y0 + 3, r_deep)
                c.px(bx + 2 * side, y0 + 1, r_out)
                c.px(bx + 2 * side, y0 + 2, r_mid)
                c.px(bx + 2 * side, y0 + 3, r_out)
            elif finial_style == "ruby_orb":
                c.px(bx, y0, r_out)
                c.px(bx, y0 + 1, r_sp if side == -1 else r_lt)
                c.px(bx, y0 + 2, r_mid)
                c.px(bx, y0 + 3, r_deep)
                c.px(bx, y0 + 4, r_out)
                c.px(bx + side, y0, r_out)
                c.px(bx + side, y0 + 1, a_wh if side == -1 else a_hi)
                c.px(bx + side, y0 + 2, a_hi if side == -1 else a_mid)
                c.px(bx + side, y0 + 3, a_dark)
                c.px(bx + side, y0 + 4, r_out)
                c.px(bx + 2 * side, y0 + 1, r_out)
                c.px(bx + 2 * side, y0 + 2, r_out)
                c.px(bx + 2 * side, y0 + 3, r_out)

    draw_roller(6, 27, 3, is_top=True)
    draw_roller(4, 25, 24, is_top=False)


# ---------------------------------------------------------------------------
# Energy Field & Sparkle Helpers
# ---------------------------------------------------------------------------

def _empty_field() -> List[List[float]]:
    return [[0.0] * 32 for _ in range(32)]


def _add_ring(field, cx, cy, rx, ry, thick, strength=1.0):
    for y in range(9, 23):
        for x in range(6, 26):
            if not _in_parch_interior(x, y):
                continue
            dx = (x - cx) / max(0.5, rx)
            dy = (y - cy) / max(0.5, ry)
            r = math.hypot(dx, dy)
            d = abs(r - 1.0) * math.sqrt(rx * ry)
            if d < thick * 2.0:
                v = strength * max(0.0, 1.0 - (d / max(0.35, thick)) ** 1.4)
                if v > field[y][x]:
                    field[y][x] = v


def _add_segment(
    field, x0, y0, x1, y1, radius, strength=1.0,
    pulse_t=None, pulse_w=0.28, pulse_boost=0.45, expand_end: float = 0.0,
):
    vx, vy = x1 - x0, y1 - y0
    L = math.hypot(vx, vy)
    if L < 1e-4:
        return
    ux, uy = vx / L, vy / L
    for y in range(9, 23):
        for x in range(6, 26):
            if not _in_parch_interior(x, y):
                continue
            dx, dy = x - x0, y - y0
            t = max(0.0, min(1.0, (dx * ux + dy * uy) / L))
            px, py = x0 + t * vx, y0 + t * vy
            d = math.hypot(x - px, y - py)
            boost = 0.0
            if pulse_t is not None:
                dt = abs(t - pulse_t)
                if dt < pulse_w:
                    boost = pulse_boost * (1.0 - dt / pulse_w)
            rad = radius * (1.0 + expand_end * t) * (1.0 + 0.22 * boost)
            if d < rad * 2.2:
                v = (strength + boost) * max(0.0, 1.0 - (d / max(0.35, rad)) ** 1.35)
                if v > field[y][x]:
                    field[y][x] = v


def _add_radial(field, cx, cy, radius, strength=1.0, aspect_y=1.0):
    for y in range(9, 23):
        for x in range(6, 26):
            if not _in_parch_interior(x, y):
                continue
            d = math.hypot(x - cx, (y - cy) * aspect_y)
            if d < radius * 2.1:
                v = strength * math.exp(-((d / max(0.4, radius)) ** 1.7))
                if v > field[y][x]:
                    field[y][x] = v


def _paint_field(c: PixelCanvas, field, ramp: Sequence[str], min_thresh: float = 0.14, dither: bool = True):
    n = len(ramp) - 1
    for y in range(9, 23):
        for x in range(6, 26):
            if not _in_parch_interior(x, y):
                continue
            val = field[y][x]
            if val < min_thresh:
                continue
            norm = max(0.0, min(1.0, (val - min_thresh) / (1.0 - min_thresh)))
            scaled = norm * n
            idx = int(math.floor(scaled))
            frac = scaled - idx
            if dither and idx < n:
                thresh = (BAYER2[y & 1][x & 1] + 0.5) / 4.0
                if frac > thresh:
                    idx += 1
            elif frac >= 0.5 and idx < n:
                idx += 1
            c.px(x, y, ramp[min(n, idx)])


def _draw_sparkle(c: PixelCanvas, cx: int, cy: int, size: int, col_core: str, col_arm: str) -> None:
    if size <= 0:
        return
    if size == 1:
        if c.get(cx, cy)[3] == 0 and c.get(cx + 1, cy)[3] == 0:
            c.px(cx, cy, col_core)
            c.px(cx + 1, cy, col_arm)
        return
    if c.get(cx, cy)[3] == 0:
        c.px(cx, cy, col_core)
    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        nx, ny = cx + dx, cy + dy
        if 0 <= nx < 32 and 0 <= ny < 32 and c.get(nx, ny)[3] == 0:
            c.px(nx, ny, col_arm)


def _draw_rising_wisp(c: PixelCanvas, x: int, y: int, col_top: str, col_tail: str) -> None:
    if 1 <= y <= 29 and 1 <= x <= 30:
        if c.get(x, y)[3] == 0 and c.get(x, y + 1)[3] == 0:
            c.px(x, y, col_top)
            c.px(x, y + 1, col_tail)


# ---------------------------------------------------------------------------
# 1. scroll_zoltraak — Warm Ivory + Frieren Gold + Hollow Magic Circle & Expanding Cyan Beam
# ---------------------------------------------------------------------------

def render_zoltraak_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#3B261B", "#7A553A", "#BA976A", "#E8D4AC", "#FAF0D7")
    roller = ("#3B261B", "#8F4B18", "#D48E24", "#F5CA52", "#FFF4B3")
    glow = ("#162E6B", "#2668CC", "#42B5FA", "#9EEFFF", "#F5FFFF")
    accent = (glow[0], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "crown", accent)

    for y in range(9, 23):
        for x in range(7, 25):
            if not _in_parch_interior(x, y):
                continue
            d_circ = math.hypot(x - 11.2, y - 18.8)
            vx, vy = 11.6, -9.2
            t = max(0.0, min(1.0, ((x - 11.2) * vx + (y - 18.8) * vy) / (vx * vx + vy * vy)))
            d_beam = math.hypot(x - (11.2 + t * vx), y - (18.8 + t * vy))
            beam_r = 2.15 + 1.15 * t
            if d_circ <= 4.15 or d_beam <= beam_r:
                c.px(x, y, glow[0])

    pulse = (f / NUM_FRAMES) * 1.35 - 0.15
    breathe = 0.08 * math.sin(2.0 * math.pi * f / NUM_FRAMES)
    fld = _empty_field()
    _add_ring(fld, 11.2, 18.8, 3.2, 3.1, 1.05, 0.94 + breathe)
    _add_segment(
        fld, 11.8, 18.2, 23.0, 9.5, 1.45, 0.96,
        pulse_t=pulse, pulse_w=0.32, pulse_boost=0.36, expand_end=0.65,
    )
    _paint_field(c, fld, glow, min_thresh=0.16, dither=True)

    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if abs(dx) + abs(dy) <= 1:
                px_i, py_i = 11 + dx, 19 + dy
                if _in_parch_interior(px_i, py_i):
                    c.px(px_i, py_i, glow[0] if (dx == 0 and dy == 0) else glow[1])

    for step in range(13):
        u = step / 12.0
        bx = int(round(12.0 + u * 11.0))
        by = int(round(18.0 - u * 8.6))
        if _in_parch_interior(bx, by):
            hot = abs(u - pulse) < 0.28 or u > 0.65
            c.px(bx, by, glow[4] if hot else glow[3])
            if (u > 0.45 or abs(u - pulse) < 0.20) and _in_parch_interior(bx, by - 1):
                c.px(bx, by - 1, glow[4] if hot else glow[3])

    s1 = 2 if (f in (0, 1, 2, 11)) else (1 if f in (3, 10) else 0)
    s2 = 2 if (f in (5, 6, 7, 8)) else (1 if f in (4, 9) else 0)
    _draw_sparkle(c, 3, 12, s1, glow[4], glow[2])
    _draw_sparkle(c, 28, 19, s2, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# 2. scroll_zoltraak_barrage — Deep Sapphire + 3 Cleanly Separated Parallel Cyan Bolts
# ---------------------------------------------------------------------------

def render_zoltraak_barrage_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#0D112B", "#151D47", "#212E6B", "#314694", "#4E68BA")
    roller = ("#162040", "#465E8A", "#86A4CC", "#C7DDF2", "#F2FAFF")
    glow = ("#151D47", "#2668CC", "#42B5FA", "#9EEFFF", "#F5FFFF")
    accent = (glow[1], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "spire", accent)

    bolts = [
        (9.5, 14.5, 16.0, 9.6),
        (9.5, 20.8, 22.5, 10.6),
        (16.0, 21.4, 22.6, 16.2),
    ]
    fld = _empty_field()
    for idx, (x0, y0, x1, y1) in enumerate(bolts):
        phase = ((f - idx * 4) % NUM_FRAMES) / float(NUM_FRAMES)
        active = phase < 0.42
        p_t = (phase / 0.42) if active else None
        _add_ring(fld, x0, y0, 1.55, 1.55, 0.78, 0.92 if active else 0.58)
        _add_segment(fld, x0, y0, x1, y1, 0.95, 0.96 if active else 0.62, pulse_t=p_t, pulse_w=0.36, pulse_boost=0.35)

    _paint_field(c, fld, glow, min_thresh=0.22, dither=False)

    for idx, (x0, y0, x1, y1) in enumerate(bolts):
        phase = ((f - idx * 4) % NUM_FRAMES) / float(NUM_FRAMES)
        hot = phase < 0.35
        steps = 11 if idx == 1 else 7
        for s in range(steps):
            u = s / float(steps - 1)
            bx = int(round(x0 + u * (x1 - x0)))
            by = int(round(y0 + u * (y1 - y0)))
            if _in_parch_interior(bx, by):
                c.px(bx, by, glow[4] if hot else glow[3])
        ox, oy = int(round(x0)), int(round(y0))
        if _in_parch_interior(ox, oy):
            c.px(ox, oy, glow[1] if hot else parch[1])

    s1 = 2 if (f % 6 in (0, 1, 2)) else 0
    s2 = 2 if (f % 6 in (3, 4, 5)) else 0
    _draw_sparkle(c, 28, 12, s1, glow[4], glow[2])
    _draw_sparkle(c, 2, 19, s2, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# 3. scroll_corrupted_zoltraak — Obsidian + Qual Bone Horns + Expanding Void-Magenta Beam
# ---------------------------------------------------------------------------

def render_corrupted_zoltraak_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#090612", "#161021", "#241B30", "#342942", "#4B3D5C")
    roller = ("#211B16", "#5C503D", "#8F8066", "#C4B79D", "#EDE6D8")
    glow = ("#47184A", "#8F2462", "#DE4B8F", "#FFA3CF", "#FFF2FA")
    void_black = "#090612"
    accent = (glow[0], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "horn", accent, notched=True)

    pulse = (f / NUM_FRAMES) * 1.35 - 0.15
    breathe = 0.08 * math.sin(2.0 * math.pi * f / NUM_FRAMES)

    fld = _empty_field()
    _add_ring(fld, 11.2, 18.8, 3.4, 3.3, 1.25, 0.95 + breathe)
    _add_segment(
        fld, 11.5, 18.5, 23.0, 9.5, 1.95, 0.95,
        pulse_t=pulse, pulse_w=0.32, pulse_boost=0.36, expand_end=0.55,
    )
    _paint_field(c, fld, glow, min_thresh=0.16, dither=True)

    for y in range(10, 22):
        for x in range(8, 24):
            if not _in_parch_interior(x, y):
                continue
            if math.hypot(x - 11.2, y - 18.8) <= 1.85:
                c.px(x, y, void_black)
    for step in range(14):
        u = step / 13.0
        bx = int(round(11.4 + u * 11.4))
        by = int(round(18.6 - u * 9.0))
        if _in_parch_interior(bx, by):
            c.px(bx, by, void_black)
            if u > 0.55 and _in_parch_interior(bx, by - 1):
                c.px(bx, by - 1, void_black)
            if abs(u - pulse) < 0.25:
                if _in_parch_interior(bx - 1, by - 1):
                    c.px(bx - 1, by - 1, glow[4])
                if _in_parch_interior(bx + 1, by + 1):
                    c.px(bx + 1, by + 1, glow[3])

    s1 = 2 if (f in (1, 2, 3)) else (1 if f in (0, 4) else 0)
    s2 = 2 if (f in (7, 8, 9)) else (1 if f in (6, 10) else 0)
    _draw_sparkle(c, 3, 13, s1, glow[4], glow[2])
    _draw_sparkle(c, 28, 18, s2, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# 4. scroll_corrupted_barrage — Royal Plum + Amethyst Fangs + 3 Clean Void-Magenta Bolts
# ---------------------------------------------------------------------------

def render_corrupted_barrage_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#120512", "#260B24", "#3D1338", "#591E50", "#7A2E6C")
    roller = ("#120512", "#321045", "#5C1E7A", "#9E42C7", "#E6A3FF")
    glow = ("#47184A", "#8F2462", "#DE4B8F", "#FFA3CF", "#FFF2FA")
    void_black = "#090612"
    accent = (glow[0], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "fang", accent, notched=True)

    bolts = [
        (9.5, 14.5, 16.0, 9.6),
        (9.5, 20.8, 22.5, 10.6),
        (16.0, 21.4, 22.6, 16.2),
    ]
    fld = _empty_field()
    for idx, (x0, y0, x1, y1) in enumerate(bolts):
        phase = ((f - idx * 4) % NUM_FRAMES) / float(NUM_FRAMES)
        active = phase < 0.42
        p_t = (phase / 0.42) if active else None
        _add_ring(fld, x0, y0, 1.6, 1.6, 0.80, 0.94 if active else 0.62)
        _add_segment(fld, x0, y0, x1, y1, 1.15, 0.95 if active else 0.64, pulse_t=p_t, pulse_w=0.36, pulse_boost=0.35)

    _paint_field(c, fld, glow, min_thresh=0.22, dither=False)

    for idx, (x0, y0, x1, y1) in enumerate(bolts):
        phase = ((f - idx * 4) % NUM_FRAMES) / float(NUM_FRAMES)
        hot = phase < 0.32
        steps = 11 if idx == 1 else 7
        for s in range(steps):
            u = s / float(steps - 1)
            bx = int(round(x0 + u * (x1 - x0)))
            by = int(round(y0 + u * (y1 - y0)))
            if _in_parch_interior(bx, by):
                if s % 2 == 0:
                    c.px(bx, by, void_black)
                elif hot:
                    c.px(bx, by, glow[4])
                else:
                    c.px(bx, by, glow[3])

    s1 = 2 if (f % 6 in (1, 2, 3)) else 0
    s2 = 2 if (f % 6 in (4, 5, 0)) else 0
    _draw_sparkle(c, 28, 12, s1, glow[4], glow[2])
    _draw_sparkle(c, 2, 19, s2, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# 5. scroll_defense — Frosted Ice-Slate + Crystal Finials + Symmetric 7-Cell Hex Honeycomb
# ---------------------------------------------------------------------------

HEX_SHIELD_GRID = [
    "...232..222...",
    "..2100220012..",
    "..2000330002..",
    ".232023320222.",
    "21002300320012",
    "20003011030002",
    "20003010030002",
    "21002300320012",
    ".222023320222.",
    "..2000220002..",
    "..2100220012..",
    "...222..222...",
]


def render_defense_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#1C2B47", "#35507A", "#587EA8", "#8AB2D4", "#C2E0F5")
    roller = ("#1C2B47", "#48688C", "#83A8CC", "#C4E2F7", "#F2FBFF")
    glow = ("#152559", "#2155BA", "#42B5FA", "#9EEFFF", "#FFFFFF")
    accent = (glow[0], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "crystal", accent)

    sweep = (f / 7.5) * 22.0 - 11.0 if f < 8 else 99.0
    flash = 0.0
    if f == 8:
        flash = 0.5
    elif f == 9:
        flash = 1.0
    elif f == 10:
        flash = 0.85
    elif f == 11:
        flash = 0.5

    gx0, gy0 = 9, 10
    for ry, row in enumerate(HEX_SHIELD_GRID):
        for rx, ch in enumerate(row):
            if ch == ".":
                continue
            px_i, py_i = gx0 + rx, gy0 + ry
            if not _in_parch_interior(px_i, py_i):
                continue
            base_idx = int(ch)
            in_center_hex = (4 <= rx <= 9 and 3 <= ry <= 8)
            diag = (rx - 6.5) + (ry - 5.5)
            glint = abs(diag - sweep) < 1.85
            idx = base_idx
            if glint:
                idx = min(4, base_idx + (2 if base_idx <= 2 else 1))
            elif flash >= 0.95 and in_center_hex:
                idx = min(4, base_idx + 1)
            elif flash >= 0.8 and (not in_center_hex) and base_idx == 2:
                idx = 3
            elif flash >= 0.45 and in_center_hex and base_idx >= 2:
                idx = min(4, base_idx + 1)
            c.px(px_i, py_i, glow[idx])

    s1 = 2 if f in (1, 2, 3) else 0
    s2 = 1 if f == 8 else (2 if f in (9, 10) else 0)
    _draw_sparkle(c, 28, 12, s1, glow[4], glow[2])
    _draw_sparkle(c, 3, 19, s2, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# 6. scroll_flight — Radiant Sky-Cerulean + Gold Wing Finials + Levitating Spread Wings
# ---------------------------------------------------------------------------

FLIGHT_WINGS_GRID = [
    ".44........44.",
    "4434......4344",
    "43334.44.43334",
    ".333444444333.",
    "..2334444332..",
    "..2333443332..",
    "...23344332...",
    "....223322....",
    "......33......",
    "......22......",
]


def render_flight_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#173063", "#234C8F", "#3472C4", "#509BE3", "#8CCEFF")
    roller = ("#4F2B10", "#A66A1E", "#E0A834", "#FAE078", "#FFF9CC")
    glow = ("#1B3E80", "#2A7AE0", "#5CD6FF", "#BDF6FF", "#FFFFFF")
    accent = (glow[0], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "wing", accent)

    bob = -1 if (3 <= f <= 8) else 0
    ring_bright = (3 <= f <= 8)

    fld = _empty_field()
    _add_ring(fld, 15.5, 20.0, 5.4, 1.35, 0.95, 0.98 if ring_bright else 0.78)
    _paint_field(c, fld, glow, min_thresh=0.22, dither=False)
    for rx in range(11, 21):
        if _in_parch_interior(rx, 21):
            c.px(rx, 21, glow[4] if (ring_bright and 13 <= rx <= 18) else glow[3])

    gx0 = 9
    gy0 = 10 + bob
    for ry, row in enumerate(FLIGHT_WINGS_GRID):
        for rx, ch in enumerate(row):
            if ch == ".":
                continue
            px_i, py_i = gx0 + rx, gy0 + ry
            if not _in_parch_interior(px_i, py_i):
                continue
            idx = int(ch)
            if ring_bright and ry <= 2 and idx == 3:
                idx = 4
            c.px(px_i, py_i, glow[idx])

    wy_l = 21 - ((f * 2) % 12)
    wy_r = 21 - (((f + 6) * 2) % 12)
    _draw_rising_wisp(c, 3, wy_l, glow[4], glow[2])
    _draw_rising_wisp(c, 28, wy_r, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# 7. scroll_gargantua — Cosmic Starlit Void + Brass Astrolabe + Black Hole & Gold Disk
# ---------------------------------------------------------------------------

def render_gargantua_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#06040D", "#0E0A1F", "#181233", "#251C4D", "#3B2E73")
    roller = ("#3D1D0A", "#8F4F18", "#D4922A", "#F7CE5E", "#FFF7C2")
    gold = ("#4A2029", "#994522", "#E68F2C", "#FFD65E", "#FFFCE0")
    violet = ("#3A1466", "#8A2BE2", "#C97BFF", "#F5D9FF")
    event_horizon = "#05030A"

    _draw_scroll_base(c, parch, roller, "astrolabe", violet)

    stars = [(9, 10), (22, 11), (8, 20), (21, 21)]
    for si, (sx, sy) in enumerate(stars):
        if _in_parch_interior(sx, sy):
            bright = ((f + si * 3) % NUM_FRAMES) < 4
            c.px(sx, sy, violet[2] if bright else violet[1])

    cx, cy = 15.5, 15.5
    ang = 2.0 * math.pi * f / NUM_FRAMES

    fld = _empty_field()
    _add_ring(fld, cx, cy, 3.9, 3.9, 1.35, 0.92)
    hx = cx + 3.85 * math.cos(ang)
    hy = cy + 3.85 * math.sin(ang)
    _add_radial(fld, hx, hy, 2.0, 0.98)

    disk_pulse = f / float(NUM_FRAMES)
    _add_segment(fld, 8.2, 12.6, 22.8, 18.4, 1.48, 0.96, pulse_t=disk_pulse, pulse_w=0.30, pulse_boost=0.38)
    _paint_field(c, fld, gold, min_thresh=0.16, dither=True)

    for y in range(11, 21):
        for x in range(11, 21):
            if math.hypot(x - cx, y - cy) <= 2.78:
                c.px(x, y, event_horizon)

    for step in range(16):
        u = step / 15.0
        dx = int(round(8.4 + u * 14.2))
        dy = int(round(12.7 + u * 5.6))
        if _in_parch_interior(dx, dy):
            hot = abs(u - disk_pulse) < 0.22 or (0.34 <= u <= 0.62)
            c.px(dx, dy, gold[4] if hot else gold[3])

    s1 = 2 if (f in (0, 1, 2, 11)) else (1 if f in (3, 10) else 0)
    s2 = 2 if (f in (5, 6, 7, 8)) else (1 if f in (4, 9) else 0)
    _draw_sparkle(c, 3, 12, s1, gold[4], gold[2])
    _draw_sparkle(c, 28, 19, s2, violet[3], violet[1])
    return c


# ---------------------------------------------------------------------------
# 8. scroll_explosion — Scorched Crimson + Ruby-Gold + 3D Sky Ring & Heavens Pillar Blast
# ---------------------------------------------------------------------------

def render_explosion_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#17050B", "#300B16", "#4D1322", "#6E1D2F", "#942B3E")
    roller = ("#401A08", "#944E16", "#D99426", "#F7CC52", "#FFF4B3")
    fire = ("#4D1730", "#9E2434", "#E3582D", "#FFA83D", "#FFF4C4")
    accent = (fire[1], fire[2], fire[3], fire[4])

    _draw_scroll_base(c, parch, roller, "ruby_orb", accent, notched=True)

    ring_s = 1.02 if (f <= 4) else 0.78
    pillar_s = 1.02 if (3 <= f <= 8) else 0.75
    dome_s = 1.12 if (7 <= f <= 11) else 0.84
    strike_t = ((f - 2) / 6.0) if (2 <= f <= 8) else None

    fld = _empty_field()
    _add_ring(fld, 15.5, 12.8, 5.6, 1.75, 0.92, ring_s)
    _add_segment(fld, 15.5, 9.2, 15.5, 20.8, 1.55, pillar_s, pulse_t=strike_t, pulse_w=0.34, pulse_boost=0.38)
    _add_radial(fld, 15.5, 20.6, 5.2 if f >= 8 else 4.4, dome_s, aspect_y=1.45)
    _add_radial(fld, 11.4, 20.6, 2.7 if f >= 8 else 2.2, dome_s * 0.85, aspect_y=1.25)
    _add_radial(fld, 19.6, 20.6, 2.7 if f >= 8 else 2.2, dome_s * 0.85, aspect_y=1.25)

    _paint_field(c, fld, fire, min_thresh=0.16, dither=True)

    for rx in range(10, 22):
        if _in_parch_interior(rx, 14) and abs(rx - 15.5) <= 4.6:
            c.px(rx, 14, fire[4] if (f <= 4 and abs(rx - 15.5) <= 2.5) else fire[3])

    for y in range(9, 21):
        if _in_parch_interior(15, y) and _in_parch_interior(16, y):
            hot = (4 <= f <= 8) or (y >= 17 and f >= 7) or (y <= 13 and f <= 4)
            c.px(15, y, fire[4] if hot else fire[3])
            if hot and y >= 13:
                c.px(16, y, fire[3])
    for dx in (-2, -1, 0, 1, 2, 3):
        if _in_parch_interior(15 + dx, 20):
            if abs(dx) <= 1 or f >= 8:
                c.px(15 + dx, 20, fire[4] if (abs(dx) <= 1 and f >= 7) else fire[3])
    for dx in (-1, 0, 1, 2):
        if _in_parch_interior(15 + dx, 19) and f >= 8:
            c.px(15 + dx, 19, fire[4])

    ey_l = 22 - ((f * 2) % 13)
    ey_r = 22 - (((f + 6) * 2) % 13)
    _draw_rising_wisp(c, 3, ey_l, fire[4], fire[2])
    _draw_rising_wisp(c, 28, ey_r, fire[4], fire[2])
    return c


# ---------------------------------------------------------------------------
# 9. scroll_mirror_refraction — Mirror-Silver + Faceted Refraction Prism & Bouncing Ray
# ---------------------------------------------------------------------------

def render_mirror_refraction_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#120B24", "#231942", "#382963", "#4E3C82", "#6A54A3")
    roller = ("#1B2333", "#445773", "#819AB8", "#C2D8ED", "#F2F9FF")
    prism = ("#34206E", "#6F43C7", "#9E7CF5", "#9AEBFF", "#F5FFFF")
    accent = (prism[1], prism[2], prism[3], prism[4])

    _draw_scroll_base(c, parch, roller, "spire", accent, notched=False)

    phase = f / float(NUM_FRAMES)
    ray_pulse = (phase * 1.4) % 1.0
    flash_boost = 0.35 if (4 <= f <= 7) else 0.0

    fld = _empty_field()
    # Angled crystal mirror spine inside parchment interior
    _add_segment(fld, 18.0, 10.0, 14.0, 21.0, 1.55, 0.88 + flash_boost * 0.4)
    # Incoming lower-left ray & reflected upper-left ray
    _add_segment(fld, 9.5, 19.5, 16.0, 15.5, 1.15, 0.78, pulse_t=ray_pulse, pulse_w=0.32, pulse_boost=0.45)
    _add_segment(fld, 16.0, 15.5, 10.0, 11.0, 1.35, 0.88 + flash_boost * 0.5, pulse_t=(ray_pulse + 0.5) % 1.0, pulse_w=0.35, pulse_boost=0.45)
    _add_radial(fld, 16.0, 15.5, 2.3 + flash_boost * 1.6, 0.95 + flash_boost)

    _paint_field(c, fld, prism, min_thresh=0.18, dither=True)

    # Hand-sharpened crystal mirror spine & reflect focal spark
    for t in range(11):
        mx = int(round(18.0 - (t / 10.0) * 4.0))
        my = 10 + t
        if _in_parch_interior(mx, my):
            c.px(mx, my, prism[4] if (3 <= t <= 7) else prism[3])
    if _in_parch_interior(16, 15):
        c.px(16, 15, prism[4])
        if 4 <= f <= 7:
            c.px(15, 15, prism[4]); c.px(17, 15, prism[3])

    s1 = 2 if f in (4, 5, 6, 7) else (1 if f in (3, 8) else 0)
    s2 = 2 if f in (0, 1, 10, 11) else (1 if f in (2, 9) else 0)
    _draw_sparkle(c, 3, 13, s1, prism[4], prism[2])
    _draw_sparkle(c, 28, 17, s2, prism[3], prism[1])
    return c


# ---------------------------------------------------------------------------
# 10. scroll_mirror_clone — Antique Gold + Amethyst-Cyan Twin Mirror Split & Swap Shimmer
# ---------------------------------------------------------------------------

def render_mirror_clone_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#140A24", "#281542", "#412366", "#5C358A", "#7B4EB0")
    roller = ("#401A08", "#944E16", "#D99426", "#F7CC52", "#FFF4B3")
    mirror = ("#32236E", "#6547C2", "#9D7CF2", "#9CEEFF", "#F5FFFF")
    accent = (mirror[1], mirror[2], mirror[3], mirror[4])

    _draw_scroll_base(c, parch, roller, "crown", accent, notched=False)

    swap_flash = 0.42 if f in (5, 6, 11) else 0.0
    left_hot = (f < 6)

    fld = _empty_field()
    # Central luminous water-mirror divider seam
    _add_segment(fld, 15.5, 9.8, 15.5, 21.4, 1.35, 0.92 + swap_flash)
    # Twin mirrored rune lobes flanking the seam
    _add_radial(fld, 11.6, 15.5, 2.7, 0.94 if left_hot else 0.62, aspect_y=0.72)
    _add_radial(fld, 19.4, 15.5, 2.7, 0.62 if left_hot else 0.94, aspect_y=0.72)
    # Swap ripple ring pulsing during Recast Swap frames
    if swap_flash > 0.1:
        _add_ring(fld, 15.5, 15.5, 4.4, 2.6, 0.95, 0.95)

    _paint_field(c, fld, mirror, min_thresh=0.18, dither=True)

    # Crisp vertical mirror seam & twin diamond cores
    for y in range(10, 22):
        if _in_parch_interior(15, y):
            c.px(15, y, mirror[4] if (y % 3 != 0 or swap_flash > 0.1) else mirror[3])
    for cx_m, is_hi in ((12, left_hot), (19, not left_hot)):
        col_core = mirror[4] if is_hi else mirror[3]
        for dx, dy in ((0, -2), (0, -1), (-1, 0), (0, 0), (1, 0), (0, 1), (0, 2)):
            px_i, py_i = cx_m + dx, 15 + dy
            if _in_parch_interior(px_i, py_i):
                c.px(px_i, py_i, col_core if (dx == 0) else mirror[2])

    s1 = 2 if f in (1, 2, 3, 4) else (1 if f in (0, 5) else 0)
    s2 = 2 if f in (7, 8, 9, 10) else (1 if f in (6, 11) else 0)
    _draw_sparkle(c, 3, 18, s1, mirror[4], mirror[2])
    _draw_sparkle(c, 28, 12, s2, mirror[4], mirror[2])
    return c


# ---------------------------------------------------------------------------
# 11. scroll_convergent_zoltraak — Royal Ivory-Gold + Growing Dual-Ring Convergence Surge
# ---------------------------------------------------------------------------

def render_convergent_zoltraak_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#2B1E18", "#634632", "#A8845B", "#DFC69B", "#FAF0D7")
    roller = ("#362014", "#8F5118", "#DEA028", "#FFDA62", "#FFF8CC")
    glow = ("#162E6B", "#2668CC", "#42B5FA", "#9EEFFF", "#F5FFFF")
    accent = (glow[0], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "astrolabe", accent)

    # Frames 0..7: concentric circle swells & builds; Frames 8..11: wide converging surge erupts!
    charge_t = (f / 7.0) if f <= 7 else 1.0
    firing = f >= 8
    fire_u = ((f - 8) / 3.0) if firing else 0.0

    # Deep navy ink recess backing the dual convergence rings & broad surge
    ring_r = 2.0 + 2.1 * charge_t
    for y in range(9, 23):
        for x in range(7, 25):
            if not _in_parch_interior(x, y):
                continue
            d_circ = math.hypot(x - 11.4, y - 18.4)
            vx, vy = 11.6, -8.8
            t = max(0.0, min(1.0, ((x - 11.4) * vx + (y - 18.4) * vy) / (vx * vx + vy * vy)))
            d_beam = math.hypot(x - (11.4 + t * vx), y - (18.4 + t * vy))
            if d_circ <= ring_r + 1.1 or (firing and d_beam <= 2.3 + 1.4 * t):
                c.px(x, y, glow[0])

    fld = _empty_field()
    _add_ring(fld, 11.4, 18.4, ring_r, ring_r, 1.1, 0.88 + 0.16 * charge_t)
    if charge_t >= 0.45:
        _add_ring(fld, 11.4, 18.4, ring_r * 0.56, ring_r * 0.56, 0.85, 0.82)
    _add_radial(fld, 11.4, 18.4, 1.6 + 1.3 * charge_t, 0.82 + 0.28 * charge_t)
    beam_strength = 1.15 if firing else (0.55 + 0.35 * charge_t)
    beam_rad = (2.15 if firing else (1.05 + 0.55 * charge_t))
    _add_segment(
        fld, 11.6, 18.2, 23.0, 9.5, beam_rad, beam_strength,
        pulse_t=(fire_u if firing else None), pulse_w=0.38, pulse_boost=0.38, expand_end=0.72,
    )
    _paint_field(c, fld, glow, min_thresh=0.16, dither=True)

    # Crisp converging focal star + wide radiant beam core
    for step in range(13):
        u = step / 12.0
        bx = int(round(11.6 + u * 11.2))
        by = int(round(18.2 - u * 8.6))
        if _in_parch_interior(bx, by):
            hot = firing or u <= 0.25 + 0.55 * charge_t
            c.px(bx, by, glow[4] if hot else glow[3])
            if firing and _in_parch_interior(bx, by - 1):
                c.px(bx, by - 1, glow[4])
            if firing and u > 0.35 and _in_parch_interior(bx + 1, by):
                c.px(bx + 1, by, glow[3])

    cx_i, cy_i = 11, 18
    if _in_parch_interior(cx_i, cy_i):
        c.px(cx_i, cy_i, glow[4])
        if charge_t > 0.5:
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                if _in_parch_interior(cx_i + dx, cy_i + dy):
                    c.px(cx_i + dx, cy_i + dy, glow[4] if firing else glow[3])

    s1 = 2 if f in (6, 7, 8, 9) else (1 if f in (5, 10) else 0)
    s2 = 2 if f in (8, 9, 10, 11) else (1 if f in (0, 7) else 0)
    _draw_sparkle(c, 3, 12, s1, glow[4], glow[2])
    _draw_sparkle(c, 28, 18, s2, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# 12. scroll_corrupted_convergent_zoltraak — Abyssal Obsidian + Twin Horned Swelling Void Cannon
# ---------------------------------------------------------------------------

def render_corrupted_convergent_zoltraak_frame(f: int) -> PixelCanvas:
    c = PixelCanvas(32, 32)
    parch = ("#090612", "#140D24", "#221738", "#32244F", "#4A3670")
    roller = ("#21171A", "#5C4742", "#947864", "#D4B896", "#F7EBD7")
    glow = ("#47184A", "#8F2462", "#DE4B8F", "#FFA3CF", "#FFF2FA")
    void_black = "#090612"
    accent = (glow[0], glow[2], glow[3], glow[4])

    _draw_scroll_base(c, parch, roller, "horn", accent, notched=True)

    charge_t = (f / 7.0) if f <= 7 else 1.0
    firing = f >= 8
    fire_u = ((f - 8) / 3.0) if firing else 0.0
    ring_r = 2.1 + 2.2 * charge_t

    fld = _empty_field()
    _add_ring(fld, 11.4, 18.4, ring_r, ring_r, 1.25, 0.90 + 0.16 * charge_t)
    if charge_t >= 0.45:
        _add_ring(fld, 11.4, 18.4, ring_r * 0.56, ring_r * 0.56, 0.90, 0.84)
    _add_radial(fld, 11.4, 18.4, 1.8 + 1.4 * charge_t, 0.86 + 0.24 * charge_t)
    beam_strength = 1.16 if firing else (0.58 + 0.34 * charge_t)
    beam_rad = 2.45 if firing else (1.25 + 0.60 * charge_t)
    _add_segment(
        fld, 11.4, 18.4, 23.0, 9.5, beam_rad, beam_strength,
        pulse_t=(fire_u if firing else None), pulse_w=0.38, pulse_boost=0.38, expand_end=0.68,
    )
    _paint_field(c, fld, glow, min_thresh=0.16, dither=True)

    # Expanding void-black abyssal core + massive firing dark blast spine
    hub_r = 1.1 + 1.1 * charge_t
    for y in range(10, 22):
        for x in range(8, 24):
            if _in_parch_interior(x, y) and math.hypot(x - 11.4, y - 18.4) <= hub_r:
                c.px(x, y, void_black)

    for step in range(14):
        u = step / 13.0
        bx = int(round(11.4 + u * 11.4))
        by = int(round(18.4 - u * 8.8))
        if _in_parch_interior(bx, by):
            c.px(bx, by, void_black)
            if firing and _in_parch_interior(bx, by - 1):
                c.px(bx, by - 1, void_black)
                if _in_parch_interior(bx - 1, by - 2):
                    c.px(bx - 1, by - 2, glow[4])
            if firing and u > 0.35 and _in_parch_interior(bx + 1, by + 1):
                c.px(bx + 1, by + 1, glow[4])

    s1 = 2 if f in (6, 7, 8, 9) else (1 if f in (5, 10) else 0)
    s2 = 2 if f in (8, 9, 10, 11) else (1 if f in (0, 7) else 0)
    _draw_sparkle(c, 3, 13, s1, glow[4], glow[2])
    _draw_sparkle(c, 28, 17, s2, glow[4], glow[2])
    return c


# ---------------------------------------------------------------------------
# Output Targets & Strip Serializer
# ---------------------------------------------------------------------------

SCROLL_TARGETS: List[Tuple[str, Callable[[int], PixelCanvas]]] = [
    ("scroll_zoltraak", render_zoltraak_frame),
    ("scroll_convergent_zoltraak", render_convergent_zoltraak_frame),
    ("scroll_zoltraak_barrage", render_zoltraak_barrage_frame),
    ("scroll_corrupted_zoltraak", render_corrupted_zoltraak_frame),
    ("scroll_corrupted_convergent_zoltraak", render_corrupted_convergent_zoltraak_frame),
    ("scroll_corrupted_barrage", render_corrupted_barrage_frame),
    ("scroll_defense", render_defense_frame),
    ("scroll_flight", render_flight_frame),
    ("scroll_gargantua", render_gargantua_frame),
    ("scroll_explosion", render_explosion_frame),
    ("scroll_mirror_refraction", render_mirror_refraction_frame),
    ("scroll_mirror_clone", render_mirror_clone_frame),
    ("scroll_ordinary_magic", render_zoltraak_frame),
]


def save_strip_and_mcmeta(name: str, frames: List[PixelCanvas], out_dir: Path) -> Tuple[Path, Path]:
    out_dir.mkdir(parents=True, exist_ok=True)
    strip = Image.new("RGBA", (32, 32 * len(frames)), (0, 0, 0, 0))
    for i, fc in enumerate(frames):
        fc.binarize_alpha(128)
        px = fc.img.load()
        for y in range(32):
            for x in range(32):
                if px[x, y][3] == 0:
                    px[x, y] = (0, 0, 0, 0)
        strip.paste(fc.img, (0, i * 32))
    png_path = out_dir / f"{name}.png"
    strip.save(png_path, format="PNG")
    meta_path = out_dir / f"{name}.png.mcmeta"
    meta = {
        "animation": {
            "interpolate": False,
            "frametime": 2,
        }
    }
    meta_path.write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")
    return png_path, meta_path


def main() -> int:
    any_issue = False
    for name, renderer in SCROLL_TARGETS:
        frames = [renderer(f) for f in range(NUM_FRAMES)]
        png_path, _ = save_strip_and_mcmeta(name, frames, OUT_DIR)
        res = inspect_texture(png_path, category="animated")
        status = res["status"]
        print(
            f"[{status}] {name}.png ({res['width']}x{res['height']}, "
            f"colors={res['colors']}, semiA={res['semi_transparent_pixels']}, orphans={res['orphan_pixels']})"
        )
        for err in res["errors"]:
            print(f"       ERR : {err}")
            any_issue = True
        for warn in res["warnings"]:
            print(f"       WARN: {warn}")
            any_issue = True
    return 1 if any_issue else 0


if __name__ == "__main__":
    raise SystemExit(main())

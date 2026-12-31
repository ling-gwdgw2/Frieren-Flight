# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Procedural Clean-Room 32x32 16-Bit Dark-Fantasy Spell Icon Generator for Zoltraak: Cinematic Edition.

Generates all 10 cohesive 32x32 spell icons under:
  src/main/resources/assets/zoltraak_cinematic/textures/gui/spell_icons/

Art Direction Standard:
  - Unified 1px metallic silver-slate frame (#DCE8FA top/left, #7589B3 bottom/right)
  - Shared #151429 midnight-indigo void backdrop
  - Strict 6-7 tone analogous luminous ramps (11-13 total colors incl. frame, 0 semi-transparent pixels)
  - 2x2 Bayer pixel-dithered energy glow, crisp silhouettes, and theme-authentic scenes per spell

Usage:
  python tools/generate_spell_icons.py
"""

from __future__ import annotations

import math
import sys
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent.parent
if str(BASE_DIR) not in sys.path:
    sys.path.insert(0, str(BASE_DIR))

from tools.pixel_art_kit import PixelCanvas, inspect_texture

OUT_DIR = BASE_DIR / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "textures" / "gui" / "spell_icons"

FRAME_TL = "#DCE8FA"
FRAME_BR = "#7589B3"
FRAME_CORNER = "#AABCE0"
VOID_BG = "#151429"

BLUE = ["#151429", "#1B2C69", "#2861C9", "#4FAEF7", "#9CEBFF", "#F2FFFF"]
CORR = ["#090612", "#171229", "#47184A", "#8F2462", "#DE4B8F", "#FFA3CF", "#FFF2FA"]
FIRE = ["#171226", "#4D1730", "#9E2434", "#E3582D", "#FFA83D", "#FFF4C4"]
GOLD = ["#080612", "#151429", "#4A2029", "#994522", "#E68F2C", "#FFD65E", "#FFFCE0"]
MIRROR = ["#151429", "#281D59", "#5C3AA6", "#9D7CF2", "#9EEBFF", "#F5FFFF"]

BAYER2 = ((0, 2), (3, 1))


def _new_icon() -> PixelCanvas:
    return PixelCanvas(32, 32, bg=VOID_BG)


def _apply_unified_frame(c: PixelCanvas) -> PixelCanvas:
    for x in range(32):
        c.px(x, 0, FRAME_TL)
        c.px(x, 31, FRAME_BR)
    for y in range(32):
        c.px(0, y, FRAME_TL)
        c.px(31, y, FRAME_BR)
    c.px(0, 0, "#F2F8FF")
    c.px(31, 0, FRAME_CORNER)
    c.px(0, 31, FRAME_CORNER)
    c.px(31, 31, "#53658C")
    return c


def _empty_field():
    return [[0.0] * 32 for _ in range(32)]


def _render_intensity_field(c: PixelCanvas, field, ramp, dither: bool = True) -> None:
    n = len(ramp) - 1
    for y in range(1, 31):
        for x in range(1, 31):
            val = max(0.0, min(1.0, field[y][x]))
            if val <= 0.02:
                continue
            scaled = val * n
            idx = int(math.floor(scaled))
            frac = scaled - idx
            if dither and 1 <= idx < n:
                thresh = (BAYER2[y & 1][x & 1] + 0.5) / 4.0
                if frac > thresh:
                    idx += 1
            elif frac >= 0.5 and idx < n:
                idx += 1
            c.px(x, y, ramp[min(n, idx)])


def _add_glow_segment(field, x0, y0, x1, y1, radius, strength=1.0, taper_start=False, taper_end=False, expand_end=False):
    vx, vy = x1 - x0, y1 - y0
    L = math.hypot(vx, vy)
    if L < 1e-4:
        return
    ux, uy = vx / L, vy / L
    for y in range(1, 31):
        for x in range(1, 31):
            dx, dy = x - x0, y - y0
            t = max(0.0, min(1.0, (dx * ux + dy * uy) / L))
            px, py = x0 + t * vx, y0 + t * vy
            d = math.hypot(x - px, y - py)
            r = radius
            if taper_start:
                r *= (0.35 + 0.65 * min(1.0, t / 0.35))
            if taper_end:
                r *= (0.25 + 0.75 * min(1.0, (1.0 - t) / 0.30))
            if expand_end:
                r *= (0.75 + 0.55 * t)
            if d < r * 2.2:
                g = strength * max(0.0, 1.0 - (d / max(0.35, r)) ** 1.35)
                halo = strength * 0.40 * math.exp(-((d / max(0.5, r * 1.15)) ** 2))
                field[y][x] = max(field[y][x], g, halo)


def _add_radial_glow(field, cx, cy, radius, strength=1.0, aspect_y=1.0):
    for y in range(1, 31):
        for x in range(1, 31):
            d = math.hypot(x - cx, (y - cy) * aspect_y)
            if d < radius * 2.0:
                v = strength * math.exp(-((d / max(0.4, radius)) ** 1.75))
                if v > field[y][x]:
                    field[y][x] = v


def _add_tilted_ring_glow(field, cx, cy, rx, ry, angle_deg, thickness, strength=0.85):
    ang = math.radians(angle_deg)
    ca, sa = math.cos(ang), math.sin(ang)
    for y in range(1, 31):
        for x in range(1, 31):
            dx, dy = x - cx, y - cy
            lx = dx * ca + dy * sa
            ly = -dx * sa + dy * ca
            e = math.hypot(lx / max(0.5, rx), ly / max(0.5, ry))
            dist = abs(e - 1.0)
            if dist < thickness:
                v = strength * max(0.0, 1.0 - dist / thickness)
                if v > field[y][x]:
                    field[y][x] = v


def _draw_tilted_ring_crisp(c: PixelCanvas, cx, cy, rx, ry, angle_deg, col_back, col_front, steps=96):
    ang = math.radians(angle_deg)
    ca, sa = math.cos(ang), math.sin(ang)
    back_pts, front_pts = set(), set()
    for i in range(steps):
        t = 2.0 * math.pi * i / steps
        lx = rx * math.cos(t)
        ly = ry * math.sin(t)
        wx = int(round(cx + lx * ca - ly * sa))
        wy = int(round(cy + lx * sa + ly * ca))
        if 1 <= wx <= 30 and 1 <= wy <= 30:
            if math.cos(t) >= 0:
                front_pts.add((wx, wy))
            else:
                back_pts.add((wx, wy))
    for x, y in back_pts:
        c.px(x, y, col_back)
    for x, y in front_pts:
        c.px(x, y, col_front)


def _draw_round_ring_crisp(c: PixelCanvas, cx, cy, r, col, steps=72):
    for i in range(steps):
        t = 2.0 * math.pi * i / steps
        wx = int(round(cx + r * math.cos(t)))
        wy = int(round(cy + r * math.sin(t)))
        if 1 <= wx <= 30 and 1 <= wy <= 30:
            c.px(wx, wy, col)


def make_zoltraak() -> PixelCanvas:
    """Zoltraak: Frieren Blast — open round arcane magic circle firing an expanding surgical cyan-white laser."""
    c = _new_icon()
    f = _empty_field()

    _add_tilted_ring_glow(f, 10.5, 21.5, rx=7.3, ry=7.3, angle_deg=0.0, thickness=0.28, strength=0.84)
    _add_radial_glow(f, 10.5, 21.5, 3.2, strength=0.92)
    _add_glow_segment(f, 10.5, 21.5, 30.0, 2.0, radius=3.55, strength=1.10, expand_end=True)
    _add_glow_segment(f, 15.0, 12.0, 22.0, 5.0, radius=0.95, strength=0.52, taper_start=True, taper_end=True)
    _add_glow_segment(f, 19.5, 19.5, 27.0, 12.0, radius=0.95, strength=0.52, taper_start=True, taper_end=True)

    _render_intensity_field(c, f, BLUE, dither=True)

    for y in range(15, 29):
        for x in range(3, 18):
            dx, dy = x - 10.5, y - 21.5
            d = math.hypot(dx, dy)
            if 3.0 <= d <= 6.2 and (dx - dy) < 1.5:
                c.px(x, y, BLUE[1] if ((x + y) & 1) == 0 else BLUE[0])

    _draw_round_ring_crisp(c, 10.5, 21.5, 7.2, BLUE[4])
    _draw_round_ring_crisp(c, 10.5, 21.5, 5.2, BLUE[2])
    for i in range(8):
        a = math.radians(i * 45)
        rx = int(round(10.5 + math.cos(a) * 7.2))
        ry = int(round(21.5 + math.sin(a) * 7.2))
        if 2 <= rx <= 29 and 2 <= ry <= 29:
            c.px(rx, ry, BLUE[5])

    for i in range(20):
        bx = 10 + i
        by = 22 - i
        if 2 <= bx <= 29 and 2 <= by <= 29:
            c.px(bx, by, BLUE[5])
            c.px(bx + 1, by, BLUE[5])
            c.px(bx, by - 1, BLUE[5] if i >= 7 else BLUE[4])
            c.px(bx + 1, by + 1, BLUE[4])
            if i >= 10:
                c.px(bx - 1, by - 1, BLUE[4])
                c.px(bx + 2, by + 1, BLUE[4])
    for dx, dy, col in [(-2, 0, BLUE[4]), (2, 0, BLUE[4]), (0, -2, BLUE[4]), (0, 2, BLUE[4]), (-1, 0, BLUE[5]), (0, 1, BLUE[5])]:
        c.px(10 + dx, 22 + dy, col)
    for sx, sy, col in [(13, 6, BLUE[5]), (26, 17, BLUE[4]), (5, 11, BLUE[3]), (22, 26, BLUE[3]), (19, 6, BLUE[4])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_zoltraak_barrage() -> PixelCanvas:
    """Zoltraak: Rapid Barrage — 3 staggered hollow glowing magic circles unleashing guided light beams."""
    c = _new_icon()
    f = _empty_field()

    _add_radial_glow(f, 24.0, 7.0, 10.5, strength=0.40)
    portals = [
        (7.5, 11.5, 3.6, 17.5, 3.0, 1.45),
        (9.5, 22.5, 4.2, 27.5, 4.5, 1.85),
        (20.0, 23.5, 3.6, 28.5, 15.0, 1.45),
    ]
    for cx_c, cy_c, rad, x1, y1, br in portals:
        _add_tilted_ring_glow(f, cx_c, cy_c, rx=rad, ry=rad, angle_deg=0.0, thickness=0.35, strength=0.84)
        _add_radial_glow(f, cx_c, cy_c, 2.0, strength=0.88)
        _add_glow_segment(f, cx_c, cy_c, x1, y1, radius=br, strength=1.02)

    _add_glow_segment(f, 14.5, 13.5, 23.0, 5.0, radius=1.0, strength=0.68, taper_start=True)
    _render_intensity_field(c, f, BLUE, dither=True)

    for cx_c, cy_c, rad, x1, y1, br in portals:
        for y in range(int(cy_c - rad), int(cy_c + rad) + 2):
            for x in range(int(cx_c - rad), int(cx_c + rad) + 2):
                dx, dy = x - cx_c, y - cy_c
                if 1.6 <= math.hypot(dx, dy) <= rad - 0.7 and (dx - dy) < 0.8:
                    if 2 <= x <= 29 and 2 <= y <= 29:
                        c.px(x, y, BLUE[1])
        _draw_round_ring_crisp(c, cx_c, cy_c, rad, BLUE[4])
        steps = int(round(max(abs(x1 - cx_c), abs(y1 - cy_c))))
        for s in range(steps + 1):
            bx = int(round(cx_c + (x1 - cx_c) * (s / max(1, steps))))
            by = int(round(cy_c + (y1 - cy_c) * (s / max(1, steps))))
            if 2 <= bx <= 29 and 2 <= by <= 29:
                c.px(bx, by, BLUE[5])
                if br > 1.6 and s >= 2:
                    c.px(bx + 1, by, BLUE[4])
        c.px(int(round(cx_c)), int(round(cy_c)), BLUE[5])

    c.px(23, 5, BLUE[5])
    c.px(22, 6, BLUE[4])
    for sx, sy, col in [(5, 5, BLUE[4]), (12, 4, BLUE[5]), (27, 25, BLUE[4]), (4, 27, BLUE[3]), (16, 28, BLUE[3]), (25, 11, BLUE[5])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_corrupted_zoltraak() -> PixelCanvas:
    """Corrupted Zoltraak: Qual — spiked demonic void circle firing a jet-black void-core beam + magenta arcs."""
    c = _new_icon()
    f = _empty_field()

    _add_tilted_ring_glow(f, 10.5, 21.5, rx=7.3, ry=7.3, angle_deg=0.0, thickness=0.30, strength=0.88)
    _add_radial_glow(f, 10.5, 21.5, 4.2, strength=0.92)
    _add_glow_segment(f, 10.5, 21.5, 30.0, 2.0, radius=4.1, strength=1.10, expand_end=True)

    _add_glow_segment(f, 16.5, 15.5, 12.0, 9.5, radius=1.0, strength=0.72, taper_end=True)
    _add_glow_segment(f, 12.0, 9.5, 15.5, 6.5, radius=0.85, strength=0.62, taper_end=True)
    _add_glow_segment(f, 21.0, 11.0, 26.5, 15.0, radius=1.0, strength=0.72, taper_end=True)
    _add_glow_segment(f, 26.5, 15.0, 23.5, 19.5, radius=0.85, strength=0.58, taper_end=True)

    _render_intensity_field(c, f, CORR[1:], dither=True)

    for y in range(15, 29):
        for x in range(3, 18):
            dx, dy = x - 10.5, y - 21.5
            d = math.hypot(dx, dy)
            if 3.2 <= d <= 6.2 and (dx - dy) < 1.8:
                c.px(x, y, CORR[1] if ((x + y) & 1) == 0 else CORR[2])

    _draw_round_ring_crisp(c, 10.5, 21.5, 7.2, CORR[4])
    for i in range(6):
        a = math.radians(i * 60 + 15)
        tx = int(round(10.5 + math.cos(a) * 8.6))
        ty = int(round(21.5 + math.sin(a) * 8.6))
        bx = int(round(10.5 + math.cos(a) * 7.2))
        by = int(round(21.5 + math.sin(a) * 7.2))
        if 2 <= tx <= 29 and 2 <= ty <= 29:
            c.px(tx, ty, CORR[5])
            c.px(bx, by, CORR[6])

    for y in range(18, 26):
        for x in range(7, 15):
            if math.hypot(x - 10.5, y - 21.5) <= 2.9:
                c.px(x, y, CORR[0])
    for i in range(20):
        bx = 10 + i
        by = 22 - i
        if 2 <= bx <= 29 and 2 <= by <= 29:
            c.px(bx, by, CORR[0])
            c.px(bx + 1, by, CORR[0])
            if i >= 8:
                c.px(bx, by - 1, CORR[0])
                c.px(bx - 1, by - 1, CORR[6])
                c.px(bx, by - 2, CORR[5])
            else:
                c.px(bx, by - 1, CORR[6])
                c.px(bx - 1, by, CORR[6])
            c.px(bx + 2, by, CORR[6])
            c.px(bx + 1, by + 1, CORR[5])

    for sx, sy, col in [(12, 9, CORR[6]), (15, 6, CORR[5]), (26, 15, CORR[6]), (23, 19, CORR[5]), (5, 8, CORR[4]), (22, 26, CORR[4])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_corrupted_barrage() -> PixelCanvas:
    """Corrupted Zoltraak: Rapid Barrage — 3 dark abyssal void circles firing corrupted black-core bolts."""
    c = _new_icon()
    f = _empty_field()

    _add_radial_glow(f, 24.0, 7.0, 10.0, strength=0.38)
    portals = [
        (7.5, 11.5, 3.6, 17.5, 3.0, 1.70),
        (9.5, 22.5, 4.2, 27.5, 4.5, 2.20),
        (20.0, 23.5, 3.6, 28.5, 15.0, 1.70),
    ]
    for cx_c, cy_c, rad, x1, y1, br in portals:
        _add_tilted_ring_glow(f, cx_c, cy_c, rx=rad, ry=rad, angle_deg=0.0, thickness=0.36, strength=0.86)
        _add_radial_glow(f, cx_c, cy_c, 2.2, strength=0.88)
        _add_glow_segment(f, cx_c, cy_c, x1, y1, radius=br, strength=1.04)

    _add_glow_segment(f, 14.5, 13.5, 23.0, 5.0, radius=1.1, strength=0.68, taper_start=True)
    _render_intensity_field(c, f, CORR[1:], dither=True)

    for cx_c, cy_c, rad, x1, y1, br in portals:
        for y in range(int(cy_c - rad), int(cy_c + rad) + 2):
            for x in range(int(cx_c - rad), int(cx_c + rad) + 2):
                dx, dy = x - cx_c, y - cy_c
                if 1.6 <= math.hypot(dx, dy) <= rad - 0.7 and (dx - dy) < 0.8:
                    if 2 <= x <= 29 and 2 <= y <= 29:
                        c.px(x, y, CORR[1])
        _draw_round_ring_crisp(c, cx_c, cy_c, rad, CORR[4])
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if abs(dx) + abs(dy) <= 1:
                    c.px(int(round(cx_c)) + dx, int(round(cy_c)) + dy, CORR[0])
        steps = int(round(max(abs(x1 - cx_c), abs(y1 - cy_c))))
        for s in range(1, steps + 1):
            bx = int(round(cx_c + (x1 - cx_c) * (s / max(1, steps))))
            by = int(round(cy_c + (y1 - cy_c) * (s / max(1, steps))))
            if 2 <= bx <= 29 and 2 <= by <= 29:
                c.px(bx, by, CORR[0])
                c.px(bx - 1, by, CORR[6])
                c.px(bx, by + 1, CORR[5])
                if br > 2.0:
                    c.px(bx + 1, by, CORR[5])

    c.px(23, 5, CORR[6])
    c.px(22, 6, CORR[0])
    for sx, sy, col in [(5, 5, CORR[4]), (12, 4, CORR[6]), (27, 25, CORR[5]), (4, 27, CORR[4]), (16, 28, CORR[4]), (25, 11, CORR[6])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_defense() -> PixelCanvas:
    """Defensive Magic — 7-cell glowing Frieren hexagonal crystal barrier deflecting an incoming strike."""
    c = _new_icon()
    f = _empty_field()

    cx, cy = 15.5, 16.0
    apothem = 4.15
    ring_d = apothem * 1.98
    centers = [(cx, cy)]
    for i in range(6):
        ang = math.radians(i * 60)
        centers.append((cx + math.cos(ang) * ring_d, cy + math.sin(ang) * ring_d))

    def hex_dist(px_i, py_i, hcx, hcy):
        dx = abs(px_i - hcx)
        dy = abs(py_i - hcy)
        return max(dx, dx * 0.5 + dy * 0.8660254)

    _add_radial_glow(f, cx, cy, 12.2, strength=0.50)
    _add_radial_glow(f, 10.5, 9.5, 5.0, strength=0.92)

    for y in range(2, 30):
        for x in range(2, 30):
            dists = sorted((hex_dist(x, y, hcx, hcy), idx) for idx, (hcx, hcy) in enumerate(centers))
            d1, idx1 = dists[0]
            if d1 > apothem + 0.35:
                continue
            hcx, hcy = centers[idx1]
            is_seam = d1 >= apothem - 0.68
            diag = (x - hcx) + (y - hcy)
            light = -(x - cx) * 0.45 - (y - cy) * 0.45
            if is_seam:
                f[y][x] = max(f[y][x], 0.96 if (light > 1.5 or idx1 == 0) else 0.78)
            else:
                base_glass = 0.22 + 0.16 * max(0.0, light / 8.0)
                if -2.5 <= diag <= -1.0 and (idx1 == 0 or light > 0.0):
                    base_glass += 0.34
                f[y][x] = max(f[y][x] * 0.42, base_glass)

    _render_intensity_field(c, f, BLUE, dither=True)

    for y in range(2, 30):
        for x in range(2, 30):
            dists = sorted((hex_dist(x, y, hcx, hcy), idx) for idx, (hcx, hcy) in enumerate(centers))
            d1, idx1 = dists[0]
            if apothem - 0.62 <= d1 <= apothem + 0.20:
                impact_d = math.hypot(x - 11.0, y - 10.0)
                if impact_d < 5.2:
                    c.px(x, y, BLUE[5])
                elif idx1 == 0 or (x + y) < 31:
                    c.px(x, y, BLUE[4])
                else:
                    c.px(x, y, BLUE[3])

    gx, gy = 11, 10
    for dx, dy, col in [
        (0, 0, BLUE[5]), (-1, 0, BLUE[5]), (1, 0, BLUE[5]), (0, -1, BLUE[5]), (0, 1, BLUE[5]),
        (-2, 0, BLUE[4]), (2, 0, BLUE[4]), (0, -2, BLUE[4]), (0, 2, BLUE[4]),
    ]:
        c.px(gx + dx, gy + dy, col)
    for sx, sy, col in [(5, 5, BLUE[5]), (7, 4, BLUE[4]), (4, 8, BLUE[4]), (26, 6, BLUE[3]), (26, 26, BLUE[3]), (5, 25, BLUE[3])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_flight() -> PixelCanvas:
    """Flight Magic — Frieren midair levitation silhouette with staff ascending above a glowing levitation ring."""
    c = _new_icon()
    f = _empty_field()

    _add_radial_glow(f, 15.5, 16.5, 8.2, strength=0.62)
    _add_tilted_ring_glow(f, 15.5, 24.5, rx=10.2, ry=2.6, angle_deg=0.0, thickness=0.40, strength=0.94)

    updrafts = [
        (6.0, 27.5, 5.5, 16.5, 1.0, 0.58),
        (10.5, 29.0, 10.5, 21.0, 1.0, 0.62),
        (15.5, 29.5, 15.5, 21.5, 1.35, 0.78),
        (20.5, 29.0, 20.5, 21.0, 1.0, 0.62),
        (25.0, 27.5, 25.5, 16.5, 1.0, 0.58),
    ]
    for x0, y0, x1, y1, r, st in updrafts:
        _add_glow_segment(f, x0, y0, x1, y1, radius=r, strength=st, taper_start=False, taper_end=True)

    _render_intensity_field(c, f, BLUE, dither=True)

    _draw_tilted_ring_crisp(c, 15.5, 24.5, rx=10.2, ry=2.5, angle_deg=0.0, col_back=BLUE[3], col_front=BLUE[5])
    for wx, wy, col in [
        (6, 20, BLUE[4]), (6, 17, BLUE[3]), (25, 20, BLUE[4]), (25, 17, BLUE[3]),
        (15, 29, BLUE[5]), (15, 27, BLUE[4]), (11, 28, BLUE[4]), (20, 28, BLUE[4]),
    ]:
        c.px(wx, wy, col)

    for y in range(4, 12):
        for x in range(12, 20):
            if math.hypot(x - 15.5, y - 7.5) <= 3.3:
                c.px(x, y, BLUE[0])

    c.line(10, 17, 22, 5, BLUE[3])
    for sx, sy, col in [(22, 5, BLUE[5]), (23, 4, BLUE[5]), (22, 4, BLUE[4]), (23, 5, BLUE[4]), (21, 5, BLUE[4])]:
        c.px(sx, sy, col)

    for hx, hy, col in [
        (15, 5, BLUE[4]), (16, 5, BLUE[4]),
        (14, 6, BLUE[4]), (15, 6, BLUE[5]), (16, 6, BLUE[5]), (17, 6, BLUE[4]),
        (14, 7, BLUE[4]), (15, 7, BLUE[5]), (16, 7, BLUE[5]), (17, 7, BLUE[4]),
        (15, 8, BLUE[4]), (16, 8, BLUE[4]),
        (13, 7, BLUE[3]), (12, 8, BLUE[4]), (11, 9, BLUE[3]),
        (18, 7, BLUE[3]), (19, 8, BLUE[4]), (20, 9, BLUE[3]),
    ]:
        c.px(hx, hy, col)

    for y, x0, x1 in [
        (9, 15, 16), (10, 13, 18), (11, 13, 18), (12, 13, 18), (13, 13, 18),
        (14, 12, 19), (15, 12, 19), (16, 11, 20), (17, 11, 20),
    ]:
        for x in range(x0, x1 + 1):
            if 15 <= x <= 16 and y <= 16:
                c.px(x, y, BLUE[5])
            elif x == x0 or x == x1:
                c.px(x, y, BLUE[3])
            else:
                c.px(x, y, BLUE[4])

    for bx, by, col in [
        (11, 18, BLUE[3]), (12, 18, BLUE[4]), (14, 18, BLUE[5]), (15, 18, BLUE[5]), (16, 18, BLUE[5]), (17, 18, BLUE[4]), (19, 18, BLUE[4]), (20, 18, BLUE[3]),
        (14, 19, BLUE[5]), (17, 19, BLUE[4]),
        (14, 20, BLUE[4]), (17, 20, BLUE[4]),
        (13, 21, BLUE[4]), (17, 21, BLUE[3]),
    ]:
        c.px(bx, by, col)

    for sx, sy, col in [(8, 5, BLUE[4]), (15, 2, BLUE[5]), (26, 9, BLUE[4]), (5, 11, BLUE[3]), (26, 4, BLUE[3])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_explosion() -> PixelCanvas:
    """Explosion Magic — sky vortex magic circle + Heavens Pillar + towering fiery mushroom cloud."""
    c = _new_icon()
    f = _empty_field()

    _add_tilted_ring_glow(f, 15.5, 6.2, rx=10.8, ry=2.0, angle_deg=0.0, thickness=0.38, strength=0.84)
    _add_glow_segment(f, 15.5, 2.0, 15.5, 28.0, radius=2.5, strength=1.04)
    _add_radial_glow(f, 15.5, 15.0, 7.8, strength=0.92, aspect_y=1.80)
    _add_radial_glow(f, 10.2, 15.5, 4.2, strength=0.78, aspect_y=1.40)
    _add_radial_glow(f, 20.8, 15.5, 4.2, strength=0.78, aspect_y=1.40)
    _add_radial_glow(f, 15.5, 27.2, 10.4, strength=1.08, aspect_y=1.45)

    _render_intensity_field(c, f, FIRE, dither=True)

    _draw_tilted_ring_crisp(c, 15.5, 6.2, rx=10.8, ry=1.9, angle_deg=0.0, col_back=FIRE[2], col_front=FIRE[4])
    for rx, ry in [(5, 6), (26, 6), (10, 8), (21, 8)]:
        c.px(rx, ry, FIRE[5])

    for ax, ay in [
        (7, 18), (8, 18), (9, 18), (10, 18), (8, 19), (9, 19), (10, 19),
        (21, 18), (22, 18), (23, 18), (24, 18), (21, 19), (22, 19), (23, 19),
    ]:
        c.px(ax, ay, FIRE[1])

    for y in range(2, 28):
        c.px(15, y, FIRE[5])
        c.px(16, y, FIRE[5])
        if y >= 23 or (14 <= y <= 16):
            c.px(14, y, FIRE[5])
            c.px(17, y, FIRE[5])
    for x in range(11, 21):
        c.px(x, 6, FIRE[5] if 13 <= x <= 18 else FIRE[4])
        c.px(x, 27, FIRE[5] if 12 <= x <= 19 else FIRE[4])
        c.px(x, 28, FIRE[4])
    for sx, sy, col in [(5, 13, FIRE[4]), (26, 13, FIRE[4]), (6, 22, FIRE[5]), (25, 22, FIRE[5]), (8, 3, FIRE[3]), (23, 3, FIRE[3])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_gargantua() -> PixelCanvas:
    """Gargantua: Event Horizon — Schwarzschild black hole, Doppler accretion disk & orbiting stardust."""
    c = _new_icon()
    f = _empty_field()

    cx, cy = 15.5, 15.5
    for y in range(2, 30):
        for x in range(2, 30):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            if d >= 5.1:
                doppler = 0.88 + 0.24 * (-(dx * 0.45 + dy * 0.55) / max(1.0, d))
                v = doppler * math.exp(-(((d - 5.85) / 2.55) ** 2))
                f[y][x] = max(f[y][x], v)

    ang = math.radians(28.0)
    ca, sa = math.cos(ang), math.sin(ang)
    for y in range(2, 30):
        for x in range(2, 30):
            dx, dy = x - cx, y - cy
            along = dx * ca + dy * sa
            perp = -dx * sa + dy * ca
            if abs(along) <= 17.5:
                r_disk = 1.9 * max(0.15, 1.0 - (abs(along) / 19.0) ** 1.2)
                if abs(perp) < r_disk * 2.0:
                    dop = 1.12 if along < 1.8 else 0.84
                    v = dop * math.exp(-((perp / max(0.45, r_disk * 0.72)) ** 2))
                    f[y][x] = max(f[y][x], v)

    for y in range(2, 30):
        for x in range(2, 30):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            theta = math.degrees(math.atan2(dy, dx))
            if abs(d - 10.5) < 1.15 and ((-85 <= theta <= -35) or (95 <= theta <= 145)):
                v = 0.42 * max(0.0, 1.0 - abs(d - 10.5) / 1.15)
                f[y][x] = max(f[y][x], v)

    _render_intensity_field(c, f, GOLD[1:], dither=True)

    for y in range(9, 23):
        for x in range(9, 23):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            perp = -dx * sa + dy * ca
            if d <= 5.25 and abs(perp) >= 1.15:
                c.px(x, y, GOLD[0])
    for s in range(-12, 13):
        bx = int(round(cx + s * ca))
        by = int(round(cy + s * sa))
        if 2 <= bx <= 29 and 2 <= by <= 29:
            c.px(bx, by, GOLD[6] if s <= 3 else GOLD[5])
    for px_i, py_i in [(12, 10), (13, 10), (14, 10), (15, 10), (16, 10), (17, 10), (11, 11), (18, 11), (15, 21), (16, 21)]:
        c.px(px_i, py_i, GOLD[6])
    for sx, sy, col in [(22, 6, GOLD[6]), (9, 25, GOLD[5]), (6, 18, GOLD[4]), (25, 13, GOLD[4]), (16, 27, GOLD[4]), (17, 4, GOLD[5])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_mirror_refraction() -> PixelCanvas:
    """Water-mirror hexagonal/octagonal prism shield rebounding an arcane beam with spark."""
    c = _new_icon()
    f = _empty_field()

    # Angled crystalline water-mirror plane running from (21, 5) -> (15, 26)
    _add_glow_segment(f, 21.5, 5.5, 14.5, 26.5, 3.2, 0.72)
    # Mirror outer concentric ripple echo on the right flank
    for y in range(2, 30):
        for x in range(16, 30):
            d = math.hypot((x - 18.0) * 1.15, (y - 16.0) * 0.78)
            if abs(d - 6.8) < 1.35:
                f[y][x] = max(f[y][x], 0.48 * max(0.0, 1.0 - abs(d - 6.8) / 1.35))

    # Incoming arcane ray (bottom-left -> mirror center) and amplified reflected beam (mirror -> top-left)
    _add_glow_segment(f, 3.5, 24.5, 17.5, 16.0, 2.0, 0.85, taper_start=True)
    _add_glow_segment(f, 17.5, 16.0, 4.5, 6.0, 2.5, 1.05, expand_end=True)
    # Brilliant refraction impact burst at reflection focal point (17.5, 16.0)
    _add_radial_glow(f, 17.5, 16.0, 4.0, 1.12)

    _render_intensity_field(c, f, MIRROR, dither=True)

    # Crisp hand-sharpened mirror pane facets (2px crystal prism spine)
    for t in range(21):
        u = t / 20.0
        mx = int(round(21.5 - u * 7.0))
        my = int(round(5.5 + u * 21.0))
        if 2 <= mx <= 29 and 2 <= my <= 29:
            c.px(mx, my, MIRROR[5] if (4 <= t <= 16) else MIRROR[4])
            if mx + 1 <= 29:
                c.px(mx + 1, my, MIRROR[3] if (t % 2 == 0) else MIRROR[2])
            if mx - 1 >= 2 and 6 <= t <= 14:
                c.px(mx - 1, my, MIRROR[4])
    # Crisp mirror facet diamond caps at top & bottom of mirror plane
    for px_i, py_i in [(21, 5), (22, 6), (20, 6), (14, 26), (15, 26), (16, 25)]:
        c.px(px_i, py_i, MIRROR[4])

    # Crisp 1px ray cores + 4-point reflection flash star
    for t in range(15):
        u = t / 14.0
        ix = int(round(4.0 + u * 13.5))
        iy = int(round(24.0 - u * 8.0))
        c.px(ix, iy, MIRROR[4] if u < 0.7 else MIRROR[5])
        rx = int(round(17.5 - u * 13.0))
        ry = int(round(16.0 - u * 10.0))
        c.px(rx, ry, MIRROR[5] if u < 0.75 else MIRROR[4])
    for dx, dy in [(0, 0), (-1, 0), (1, 0), (0, -1), (0, 1), (-2, 0), (2, 0), (0, -2), (0, 2)]:
        c.px(17 + dx, 16 + dy, MIRROR[5] if (abs(dx) + abs(dy) <= 1) else MIRROR[4])
    # Ambient prismatic specks
    for sx, sy in [(25, 9), (26, 21), (8, 15), (11, 26)]:
        c.px(sx, sy, MIRROR[4])

    return _apply_unified_frame(c)


def make_mirror_clone() -> PixelCanvas:
    """Twin mirrored mage silhouettes across a vertical luminous water-mirror seam with swap arcs."""
    c = _new_icon()
    f = _empty_field()

    # Vertical water-mirror seam down the exact center (x = 15.5)
    _add_glow_segment(f, 15.5, 3.0, 15.5, 28.5, 2.3, 0.96)
    # Twin horizontal water-ripple swap arcs curving across the mirror plane
    for deg in range(0, 181, 6):
        rad = math.radians(deg)
        ux = 15.5 + math.cos(rad) * 8.2
        uy_top = 8.5 - math.sin(rad) * 3.6
        uy_bot = 23.5 + math.sin(rad) * 3.6
        _add_radial_glow(f, ux, uy_top, 1.45, 0.72)
        _add_radial_glow(f, ux, uy_bot, 1.45, 0.72)

    # Soft twin silhouette aura halos (left real mage, right reflected mirror double)
    _add_radial_glow(f, 9.0, 16.5, 4.6, 0.68, aspect_y=0.68)
    _add_radial_glow(f, 22.0, 16.5, 4.6, 0.88, aspect_y=0.68)

    _render_intensity_field(c, f, MIRROR, dither=True)

    # Crisp 16-bit twin mage silhouettes (symmetrical across x=15.5!)
    # Left = Real caster (bright cyan-white core), Right = Reflected Mirror Clone (radiant lavender-silver)
    sil_rows = [
        (10, (-1, 0, 1)),          # head crown
        (11, (-2, -1, 0, 1, 2)),   # head
        (12, (-2, -1, 0, 1, 2)),   # face / hair
        (13, (-1, 0, 1)),          # neck / mantle
        (14, (-2, -1, 0, 1, 2)),   # shoulders
        (15, (-3, -2, -1, 0, 1, 2, 3)),
        (16, (-3, -2, -1, 0, 1, 2, 3)),
        (17, (-2, -1, 0, 1, 2)),   # waist
        (18, (-2, -1, 0, 1, 2)),   # robe flare
        (19, (-3, -2, -1, 0, 1, 2, 3)),
        (20, (-3, -2, -1, 0, 1, 2, 3)),
        (21, (-3, -2, -1, 0, 1, 2, 3)),
    ]
    for ry, offsets in sil_rows:
        for ox in offsets:
            lx = 9 + ox
            rx = 22 - ox
            is_edge = (ox == offsets[0] or ox == offsets[-1] or ry in (10, 21))
            # Left caster silhouette: deep void fill with crisp cyan-white rim
            c.px(lx, ry, MIRROR[4] if is_edge else MIRROR[1])
            # Right water-mirror clone: luminous lavender-white silhouette with glowing rim
            c.px(rx, ry, MIRROR[5] if is_edge else MIRROR[3])

    # Razor-sharp vertical water-mirror seam + diamond nodes
    for y in range(3, 29):
        c.px(15, y, MIRROR[5] if (y % 4 != 0) else MIRROR[4])
        c.px(16, y, MIRROR[4] if (y % 2 == 0) else MIRROR[3])
    for ny in (5, 16, 26):
        c.px(14, ny, MIRROR[4]); c.px(17, ny, MIRROR[4])
        c.px(15, ny, MIRROR[5]); c.px(16, ny, MIRROR[5])

    # Crisp swap arrowheads on top (pointing right) and bottom (pointing left)
    for ax, ay in [(19, 5), (20, 6), (19, 7), (12, 25), (11, 26), (12, 27)]:
        c.px(ax, ay, MIRROR[5])

    return _apply_unified_frame(c)


def make_convergent_zoltraak() -> PixelCanvas:
    """Zoltraak: Convergent Blast — dual-ring grand magic circle charging a broad white-gold-cyan super-beam."""
    c = _new_icon()
    f = _empty_field()

    # Dual concentric grand magic circles (outer convergence ring + tight inner lock ring)
    _add_tilted_ring_glow(f, 10.0, 21.5, rx=8.6, ry=8.6, angle_deg=0.0, thickness=0.26, strength=0.92)
    _add_tilted_ring_glow(f, 10.0, 21.5, rx=5.2, ry=5.2, angle_deg=0.0, thickness=0.30, strength=0.84)
    _add_radial_glow(f, 10.0, 21.5, 4.4, strength=1.08)
    # Massive broad expanding convergent blast sweeping diagonally to upper-right
    _add_glow_segment(f, 10.0, 21.5, 30.0, 1.5, radius=5.1, strength=1.18, expand_end=True)
    # Crisp convergent intake streaks accelerating into the focal point
    _add_glow_segment(f, 3.0, 12.0, 9.5, 20.5, radius=1.05, strength=0.68, taper_start=True)
    _add_glow_segment(f, 19.0, 28.5, 11.0, 22.0, radius=1.05, strength=0.68, taper_start=True)
    _add_glow_segment(f, 14.0, 10.5, 22.5, 2.5, radius=1.05, strength=0.64, taper_start=True, taper_end=True)
    _add_glow_segment(f, 20.5, 18.5, 29.0, 10.5, radius=1.05, strength=0.64, taper_start=True, taper_end=True)

    _render_intensity_field(c, f, BLUE, dither=True)

    # Crisp dual concentric circle runes + 8 outer convergence crests
    _draw_round_ring_crisp(c, 10.0, 21.5, 8.4, BLUE[4])
    _draw_round_ring_crisp(c, 10.0, 21.5, 5.2, BLUE[3])
    for i in range(8):
        a = math.radians(i * 45)
        rx = int(round(10.0 + math.cos(a) * 8.4))
        ry = int(round(21.5 + math.sin(a) * 8.4))
        if 2 <= rx <= 29 and 2 <= ry <= 29:
            c.px(rx, ry, BLUE[5])

    # Broad multi-pixel white-hot convergent mega-beam core + golden-white focal cross-flare
    for i in range(21):
        bx = 10 + i
        by = 22 - i
        if 2 <= bx <= 29 and 2 <= by <= 29:
            c.px(bx, by, BLUE[5])
            c.px(bx + 1, by, BLUE[5])
            c.px(bx, by - 1, BLUE[5])
            if i >= 4:
                c.px(bx + 1, by - 1, BLUE[5])
                c.px(bx - 1, by - 1, BLUE[4])
                c.px(bx + 1, by + 1, BLUE[4])
            if i >= 9:
                c.px(bx - 1, by - 2, BLUE[4])
                c.px(bx + 2, by + 1, BLUE[4])

    # Anamorphic 4-point focal singularity glint at circle hub (10, 22)
    for d in (-3, -2, -1, 1, 2, 3):
        col = BLUE[5] if abs(d) <= 1 else BLUE[4]
        if 2 <= 10 + d <= 29:
            c.px(10 + d, 22, col)
        if 2 <= 22 + d <= 29:
            c.px(10, 22 + d, col)
    c.px(10, 22, BLUE[5])

    for sx, sy, col in [(13, 5, BLUE[5]), (26, 17, BLUE[5]), (4, 11, BLUE[4]), (22, 27, BLUE[4]), (19, 5, BLUE[5]), (6, 7, BLUE[3])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def make_corrupted_convergent_zoltraak() -> PixelCanvas:
    """Corrupted Zoltraak: Convergent Abyss — dual-ring spiked abyssal crown unleashing a colossal void mega-beam."""
    c = _new_icon()
    f = _empty_field()

    # Dual concentric spiked abyssal convergence rings
    _add_tilted_ring_glow(f, 10.0, 21.5, rx=8.6, ry=8.6, angle_deg=0.0, thickness=0.28, strength=0.94)
    _add_tilted_ring_glow(f, 10.0, 21.5, rx=5.2, ry=5.2, angle_deg=0.0, thickness=0.30, strength=0.86)
    _add_radial_glow(f, 10.0, 21.5, 4.8, strength=1.08)
    # Massive expanding void-magenta convergent cannon
    _add_glow_segment(f, 10.0, 21.5, 30.0, 1.5, radius=5.4, strength=1.18, expand_end=True)
    # Jagged abyssal discharge lightning arcs flanking the mega-beam
    _add_glow_segment(f, 15.0, 14.5, 11.0, 8.0, radius=1.05, strength=0.78, taper_end=True)
    _add_glow_segment(f, 11.0, 8.0, 15.5, 4.5, radius=0.90, strength=0.68, taper_end=True)
    _add_glow_segment(f, 20.5, 11.5, 26.5, 15.5, radius=1.05, strength=0.78, taper_end=True)
    _add_glow_segment(f, 26.5, 15.5, 23.0, 21.0, radius=0.90, strength=0.66, taper_end=True)

    _render_intensity_field(c, f, CORR[1:], dither=True)

    # Crisp dual spiked abyssal circles + 8 outer crown thorns
    _draw_round_ring_crisp(c, 10.0, 21.5, 8.4, CORR[5])
    _draw_round_ring_crisp(c, 10.0, 21.5, 5.2, CORR[4])
    for i in range(8):
        a = math.radians(i * 45 + 12)
        tx = int(round(10.0 + math.cos(a) * 9.5))
        ty = int(round(21.5 + math.sin(a) * 9.5))
        bx = int(round(10.0 + math.cos(a) * 8.4))
        by = int(round(21.5 + math.sin(a) * 8.4))
        if 2 <= tx <= 29 and 2 <= ty <= 29:
            c.px(tx, ty, CORR[6])
        if 2 <= bx <= 29 and 2 <= by <= 29:
            c.px(bx, by, CORR[5])

    # Deep void-black singularity hub + colossal expanding void-core mega-beam with crisp rose-white rim
    for y in range(18, 26):
        for x in range(6, 15):
            if math.hypot(x - 10.0, y - 21.5) <= 3.3:
                c.px(x, y, CORR[0])
    for i in range(21):
        bx = 10 + i
        by = 22 - i
        if 2 <= bx <= 29 and 2 <= by <= 29:
            c.px(bx, by, CORR[0])
            c.px(bx + 1, by, CORR[0])
            c.px(bx, by - 1, CORR[0])
            if i >= 5:
                c.px(bx + 1, by - 1, CORR[0])
                c.px(bx - 1, by - 1, CORR[6])
                c.px(bx - 1, by - 2, CORR[5])
                c.px(bx + 2, by, CORR[6])
                c.px(bx + 1, by + 1, CORR[5])
            else:
                c.px(bx - 1, by - 1, CORR[6])
                c.px(bx + 2, by, CORR[6])

    for sx, sy, col in [(11, 8, CORR[6]), (15, 4, CORR[6]), (26, 15, CORR[6]), (23, 21, CORR[5]), (4, 8, CORR[4]), (22, 27, CORR[4])]:
        c.px(sx, sy, col)

    return _apply_unified_frame(c)


def main() -> int:
    builders = [
        ("zoltraak", make_zoltraak),
        ("convergent_zoltraak", make_convergent_zoltraak),
        ("zoltraak_barrage", make_zoltraak_barrage),
        ("corrupted_zoltraak", make_corrupted_zoltraak),
        ("corrupted_convergent_zoltraak", make_corrupted_convergent_zoltraak),
        ("corrupted_barrage", make_corrupted_barrage),
        ("defense", make_defense),
        ("flight", make_flight),
        ("explosion", make_explosion),
        ("gargantua", make_gargantua),
        ("mirror_refraction", make_mirror_refraction),
        ("mirror_clone", make_mirror_clone),
    ]
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    failed = 0
    for name, fn in builders:
        canvas = fn()
        canvas.binarize_alpha(128)
        out_path = OUT_DIR / f"{name}.png"
        canvas.save(out_path)
        rep = inspect_texture(out_path, category="spell_icon")
        if rep["status"] == "FAIL":
            failed += 1
        print(
            f"[{rep['status']}] {out_path.relative_to(BASE_DIR)} "
            f"({rep['width']}x{rep['height']}, colors={rep['colors']}, semiAlpha={rep['semi_transparent_pixels']})"
        )
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())

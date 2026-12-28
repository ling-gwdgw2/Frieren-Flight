# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Clean-Room 32x32 16-Bit RPG Focus Item Texture Generator for Zoltraak: Cinematic Edition.

Generates:
  src/main/resources/assets/zoltraak_cinematic/textures/item/arcane_mana_crystal.png
  src/main/resources/assets/zoltraak_cinematic/textures/item/singularity_shard.png

Standards (per .agents/rules/pixel-art.md):
  - Native 32x32 16-bit RPG pixel art (14-22 intentional hue-shifted colors)
  - Top-left ~45 deg directional lighting + selective colored 1px outlines
  - Strict binary alpha (0 or 255), transparent pixels = (0, 0, 0, 0), 0 orphans
  - Pure Python 3 stdlib + Pillow (zero numpy dependency)

Usage:
  python tools/generate_focus_items.py
"""

from __future__ import annotations

import math
import sys
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent.parent
if str(BASE_DIR) not in sys.path:
    sys.path.insert(0, str(BASE_DIR))

from tools.pixel_art_kit import PixelCanvas, inspect_texture

OUT_DIR = BASE_DIR / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "textures" / "item"


def _add_selective_outline(c: PixelCanvas, default_ink: str, tl_ink: str, br_ink: str) -> None:
    """Add a 1px 4-connected colored outline softened on top-left lit edges."""
    w, h = c.width, c.height
    snapshot = [[c.get(x, y)[3] > 0 for x in range(w)] for y in range(h)]
    # Find visual center for directional outline tinting
    xs = [x for y in range(h) for x in range(w) if snapshot[y][x]]
    ys = [y for y in range(h) for x in range(w) if snapshot[y][x]]
    cx = (min(xs) + max(xs)) * 0.5 if xs else w * 0.5
    cy = (min(ys) + max(ys)) * 0.5 if ys else h * 0.5
    for y in range(h):
        for x in range(w):
            if snapshot[y][x]:
                continue
            adj = (
                (x > 0 and snapshot[y][x - 1])
                or (x + 1 < w and snapshot[y][x + 1])
                or (y > 0 and snapshot[y - 1][x])
                or (y + 1 < h and snapshot[y + 1][x])
            )
            if adj:
                diag = (x - cx) + (y - cy)
                if diag < -5.0:
                    c.px(x, y, tl_ink)
                elif diag > 6.0:
                    c.px(x, y, br_ink)
                else:
                    c.px(x, y, default_ink)


def _point_in_poly(x: float, y: float, poly: list[tuple[float, float]]) -> bool:
    inside = False
    n = len(poly)
    j = n - 1
    for i in range(n):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if ((yi > y) != (yj > y)) and (x < (xj - xi) * (y - yi) / ((yj - yi) + 1e-12) + xi):
            inside = not inside
        j = i
    return inside


def _fill_poly(c: PixelCanvas, poly: list[tuple[float, float]], color: str) -> None:
    min_x = max(0, int(math.floor(min(p[0] for p in poly))))
    max_x = min(c.width - 1, int(math.ceil(max(p[0] for p in poly))))
    min_y = max(0, int(math.floor(min(p[1] for p in poly))))
    max_y = min(c.height - 1, int(math.ceil(max(p[1] for p in poly))))
    for y in range(min_y, max_y + 1):
        for x in range(min_x, max_x + 1):
            if _point_in_poly(x + 0.5, y + 0.5, poly):
                c.px(x, y, color)


def generate_arcane_mana_crystal() -> PixelCanvas:
    """
    Faceted luminous Arcane Cyan crystal prism cradled in silver filigree prongs
    with an antique gold collar clasp (Ordinary Magic Scroll Forge focus).
    """
    c = PixelCanvas(32, 32)

    # Palette (16 colors total — tight zoltraak + mirror silver + antique gold ramps)
    c_ink_tl = "#1D5A96"   # softened lit outline
    c_ink = "#120F24"      # indigo ink outline
    c_deep = "#112A4C"     # deepest cyan facet shadow
    c_sh = "#1D5A96"       # shadow cyan
    c_mid = "#38B2EB"      # base luminous cyan
    c_lt = "#9CEEFF"       # lit cyan facet
    c_hi = "#EEFFFF"       # specular ice-white

    s_sh = "#4A5B73"       # silver shadow
    s_mid = "#859AB3"      # silver midtone
    s_lt = "#C2D5E6"       # silver lit edge
    s_hi = "#F2F9FF"       # silver specular

    g_deep = "#4F2510"     # gold outline/shadow
    g_sh = "#8F4B18"       # gold shade
    g_mid = "#D99626"      # gold body
    g_lt = "#F7CC52"       # gold highlight
    g_hi = "#FFF4B3"       # gold glint

    # Outer crystal silhouette vertices (clean tapered hexagonal prism, flush shoulders)
    top = (15.5, 2.5)
    ul = (9.2, 11.2)
    ur = (21.8, 11.2)
    ll = (10.0, 21.2)
    lr = (21.0, 21.2)
    bot = (15.5, 27.5)

    # Inner table facet (offset subtly toward top-left light source)
    t_top = (15.0, 6.8)
    t_ul = (11.8, 12.0)
    t_ur = (18.6, 12.0)
    t_ll = (12.6, 19.2)
    t_lr = (18.0, 19.2)
    t_bot = (15.4, 22.8)

    # Back/main facets
    _fill_poly(c, [top, ul, t_ul, t_top], c_hi)      # upper-left crown (brightest)
    _fill_poly(c, [top, t_top, t_ur, ur], c_lt)      # upper-right crown
    _fill_poly(c, [ul, ll, t_ll, t_ul], c_lt)        # mid-left bevel
    _fill_poly(c, [ur, t_ur, t_lr, lr], c_sh)        # mid-right bevel (shadow side)
    _fill_poly(c, [ll, bot, t_bot, t_ll], c_mid)     # lower-left pavilion
    _fill_poly(c, [lr, t_lr, t_bot, bot], c_deep)    # lower-right pavilion (deepest)

    # Central table diamond (split vertically to read as crisp faceted prism)
    _fill_poly(c, [t_top, t_ul, t_ll, t_bot], c_mid)
    _fill_poly(c, [t_top, t_bot, t_lr, t_ur], c_sh)

    # Inner bright refraction core ridge + crisp top-left glint
    _fill_poly(c, [(14.8, 8.2), (12.8, 12.2), (15.0, 16.0), (16.4, 12.2)], c_lt)
    _fill_poly(c, [(14.8, 9.0), (13.4, 11.8), (14.8, 13.8), (15.6, 11.8)], c_hi)
    c.px(15, 4, c_hi)
    c.px(14, 5, c_hi)
    c.px(13, 6, c_hi)
    c.px(10, 11, c_hi)
    c.px(11, 10, c_hi)

    # Lower facet sharp crease lines for 16-bit clarity (clean bands, no speckling)
    c.line(15, 3, 15, 6, c_hi)
    c.line(15, 16, 15, 20, c_lt)
    c.px(19, 12, c_mid)
    c.px(18, 15, c_mid)
    c.px(13, 21, c_sh)
    c.px(17, 23, c_deep)
    c.px(18, 22, c_deep)

    # Secondary tiny flanking side crystal buds (gives unmistakable mana cluster silhouette)
    left_bud = [(6.5, 16.0), (9.8, 14.5), (10.5, 21.5), (7.5, 22.0)]
    _fill_poly(c, left_bud, c_mid)
    c.px(7, 16, c_hi)
    c.px(8, 16, c_lt)
    c.px(7, 17, c_lt)
    c.px(8, 17, c_lt)
    c.px(8, 20, c_sh)
    c.px(9, 21, c_deep)

    right_bud = [(24.5, 16.5), (21.2, 15.0), (20.5, 21.8), (23.5, 22.2)]
    _fill_poly(c, right_bud, c_sh)
    c.px(22, 16, c_mid)
    c.px(23, 17, c_mid)
    c.px(23, 18, c_sh)
    c.px(22, 20, c_deep)
    c.px(21, 21, c_deep)

    # Silver filigree cradle collar hugging the lower crystal
    # Curved band y=20..22
    collar_pts = [
        (8, 20, s_hi), (9, 21, s_lt), (10, 22, s_mid), (11, 22, s_mid), (12, 23, s_lt),
        (13, 23, s_lt), (14, 23, s_hi), (17, 23, s_mid), (18, 23, s_sh), (19, 22, s_sh),
        (20, 22, s_mid), (21, 21, s_sh), (22, 20, s_sh),
        # Lower bevel shadow under band
        (9, 22, s_sh), (10, 23, s_sh), (11, 23, s_sh), (12, 24, s_sh),
        (13, 24, s_mid), (18, 24, s_sh), (19, 23, s_sh), (20, 23, s_sh), (21, 22, s_sh),
    ]
    for x, y, col in collar_pts:
        c.px(x, y, col)

    # Upturned silver prongs clasping left & right waist
    for x, y, col in [
        (7, 19, s_hi), (7, 20, s_lt), (8, 21, s_mid),
        (9, 17, s_hi), (9, 18, s_lt), (9, 19, s_mid), (10, 20, s_mid), (10, 21, s_lt),
        (21, 17, s_lt), (21, 18, s_mid), (21, 19, s_sh), (20, 20, s_sh), (20, 21, s_sh),
        (23, 19, s_mid), (23, 20, s_sh), (22, 21, s_sh),
    ]:
        c.px(x, y, col)

    # Antique gold center bezel setting + pointed lower pendant finial
    for x, y, col in [
        (14, 21, g_lt), (15, 21, g_hi), (16, 21, g_lt), (17, 21, g_mid),
        (14, 22, g_mid), (15, 22, g_hi), (16, 22, g_lt), (17, 22, g_sh),
        (14, 23, g_sh), (15, 23, g_mid), (16, 23, g_mid), (17, 23, g_deep),
        (15, 24, g_mid), (16, 24, g_sh),
        (14, 25, g_sh), (15, 25, g_mid), (16, 25, g_sh), (17, 25, g_deep),
        (15, 26, g_mid), (16, 26, g_deep),
        (15, 27, g_deep), (16, 27, g_deep),
    ]:
        c.px(x, y, col)

    # Small cyan gem glint inset inside the gold bezel
    c.px(15, 22, c_hi)
    c.px(16, 22, c_lt)

    # Selective colored 1px outline (soft cyan-blue on top-left lit edge, indigo elsewhere)
    _add_selective_outline(c, default_ink=c_ink, tl_ink=c_ink_tl, br_ink=c_ink)
    c.binarize_alpha(128)
    c.clean_orphans()
    return c


def generate_singularity_shard() -> PixelCanvas:
    """
    Miniature relativistic black hole core shard encircled by a tilted golden-amber
    accretion disk, gravitational lensing halo, and crisp razor photon ring
    (Black Hole Scroll Forge focus & Tier 3 endgame catalyst).
    """
    c = PixelCanvas(32, 32)

    # Palette (13 colors total — gargantua void + accretion amber + violet lensing crystal)
    v_void = "#080612"     # event horizon absolute black-indigo
    v_deep = "#17122E"     # dark void outline/shadow
    v_mid = "#2C2252"      # violet gravity halo
    v_lt = "#4B3E80"       # lensed rim violet
    v_hi = "#7B6BB8"       # upper lensing shimmer
    v_spec = "#B5A6F0"     # crystalline polar highlight

    a_deep = "#4D1908"     # accretion burnt umber outline
    a_sh = "#8C330D"       # outer crimson-rust dust
    a_mid = "#C95E14"      # amber orange
    a_lt = "#EB8B1E"       # bright accretion gold-orange
    a_gold = "#FFD44D"     # superheated gold
    a_hi = "#FFF9CC"       # photon ring white-gold

    shard_out_ink = "#17122E"

    cx, cy = 16.0, 16.0
    # Positive rotation puts approaching left wing slightly lower-left & receding right wing upper-right
    tilt = math.radians(22.0)
    cos_t = math.cos(tilt)
    sin_t = math.sin(tilt)

    def to_disk_coords(x: float, y: float) -> tuple[float, float]:
        dx = x - cx
        dy = y - cy
        u = dx * cos_t - dy * sin_t
        v = dx * sin_t + dy * cos_t
        return u, v

    def disk_color(u: float, r_ell: float, is_front: bool) -> str:
        # Smooth radial accretion ramp
        if r_ell > 0.90:
            col = a_deep
        elif r_ell > 0.74:
            col = a_sh
        elif r_ell > 0.56:
            col = a_mid
        elif r_ell > 0.42:
            col = a_lt
        else:
            col = a_gold
        # Doppler relativistic beaming on approaching left wing (u < 0)
        if u < -2.0 and r_ell < 0.85:
            if col == a_sh:
                col = a_mid
            elif col == a_mid:
                col = a_lt
            elif col == a_lt:
                col = a_gold
            elif is_front and col == a_gold and u < -3.5 and r_ell < 0.65:
                col = a_hi
        if is_front and r_ell <= 0.44 and abs(u) <= 6.2:
            col = a_hi if u < 1.0 else a_gold
        return col

    # 1. Back half of tilted accretion disk (v < 0)
    for y in range(2, 30):
        for x in range(2, 30):
            u, v = to_disk_coords(x + 0.5, y + 0.5)
            if v >= 0.0:
                continue
            r_ell = math.hypot(u / 13.6, v / 3.6)
            if 0.38 <= r_ell <= 1.0:
                c.px(x, y, disk_color(u, r_ell, False))

    # 2. Lensed upper & lower arched back-disk halos around the black sphere
    for y in range(4, 28):
        for x in range(4, 28):
            dx = (x + 0.5) - cx
            dy = (y + 0.5) - cy
            d = math.hypot(dx, dy)
            if 5.8 <= d <= 8.5 and abs(dy) > 1.8:
                if d > 7.7:
                    c.px(x, y, v_lt if dy < 0 else v_mid)
                elif d > 6.9:
                    c.px(x, y, a_sh if dy < 0 else a_deep)
                elif d > 6.3:
                    c.px(x, y, a_mid if dy < 0 else a_sh)
                else:
                    c.px(x, y, a_gold if dx < -0.5 else a_lt)

    # 3. Faceted polar gravitational crystal spikes (north & south)
    _fill_poly(c, [(16.0, 2.0), (13.6, 8.2), (18.4, 8.2)], v_mid)
    _fill_poly(c, [(16.0, 2.0), (13.6, 8.2), (16.0, 8.2)], v_lt)
    c.line(15, 4, 15, 7, v_hi)
    c.px(15, 3, v_spec)
    c.px(16, 4, a_gold)
    c.px(16, 5, a_lt)
    c.px(16, 6, a_mid)

    _fill_poly(c, [(16.0, 30.0), (13.8, 23.8), (18.2, 23.8)], v_deep)
    _fill_poly(c, [(16.0, 30.0), (13.8, 23.8), (16.0, 23.8)], v_mid)
    c.line(15, 25, 15, 28, v_lt)
    c.px(16, 25, a_mid)
    c.px(16, 26, a_sh)

    # 4. Perfectly circular Event Horizon Sphere + Razor Photon Ring
    for y in range(6, 26):
        for x in range(6, 26):
            dx = (x + 0.5) - cx
            dy = (y + 0.5) - cy
            d = math.hypot(dx, dy)
            if d < 5.2:
                c.px(x, y, v_void)
            elif d < 6.1:
                if dx + dy < -2.2:
                    c.px(x, y, a_hi)
                elif dx + dy < 2.2:
                    c.px(x, y, a_gold)
                else:
                    c.px(x, y, a_lt)
            elif d < 6.8:
                c.px(x, y, a_lt if (dx < 0 or dy < 0) else a_mid)

    # Inner crescent void sheen inside top-left of event horizon
    c.px(12, 12, v_deep)
    c.px(12, 13, v_deep)
    c.px(13, 11, v_deep)

    # 5. Front equatorial accretion ribbon (continuous belt across front of sphere)
    for y in range(4, 29):
        for x in range(2, 30):
            u, v = to_disk_coords(x + 0.5, y + 0.5)
            if v < 0.0:
                continue
            r_ell = math.hypot(u / 13.8, v / 3.4)
            # Fill solid ribbon right across the equator (no hole against horizon!)
            if r_ell <= 1.0 and (abs(u) > 5.0 or v <= 2.3):
                c.px(x, y, disk_color(u, r_ell, True))
    # Crisp uninterrupted photon highlight across the center equator where disk passes in front
    for u_step in range(-58, 59, 4):
        uu = u_step / 10.0
        vv = 1.05
        px_f = cx + uu * cos_t + vv * sin_t
        py_f = cy - uu * sin_t + vv * cos_t
        c.px(int(round(px_f - 0.5)), int(round(py_f - 0.5)), a_hi if uu < 1.2 else a_gold)

    # Selective colored 1px outline (deep indigo around void/shard, burnt umber around outer disk)
    w, h = c.width, c.height
    snapshot = [[c.get(x, y)[3] > 0 for x in range(w)] for y in range(h)]
    for y in range(h):
        for x in range(w):
            if snapshot[y][x]:
                continue
            adj_warm = False
            adj_any = False
            for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                if 0 <= nx < w and 0 <= ny < h and snapshot[ny][nx]:
                    adj_any = True
                    r, g, b, _ = c.get(nx, ny)
                    if r > b + 35:
                        adj_warm = True
            if adj_any:
                c.px(x, y, a_deep if adj_warm else shard_out_ink)

    c.binarize_alpha(128)
    c.clean_orphans()
    return c


def main() -> int:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    targets = [
        ("arcane_mana_crystal.png", generate_arcane_mana_crystal),
        ("singularity_shard.png", generate_singularity_shard),
    ]
    exit_code = 0
    for filename, fn in targets:
        canvas = fn()
        out_path = OUT_DIR / filename
        canvas.save(out_path)
        rep = inspect_texture(out_path, category="item")
        print(
            f"[{rep['status']}] {out_path.relative_to(BASE_DIR)} "
            f"({rep['width']}x{rep['height']}, colors={rep['colors']}, semiAlpha={rep['semi_transparent_pixels']})"
        )
        if rep["status"] == "FAIL":
            exit_code = 1
    return exit_code


if __name__ == "__main__":
    sys.exit(main())

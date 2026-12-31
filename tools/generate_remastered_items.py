# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Clean-Room 32x32 16-Bit RPG Item Texture Generator for Zoltraak: Cinematic Edition.

Generates and remasters all 9 core relics, grimoires, rings, and Qual boss drops
to authentic native 32x32 16-bit RPG pixel art (12-24 intentional hue-shifted
colors, strict binary alpha, top-left ~45 deg directional lighting, selective
colored 1px outlines, 0 orphans):

  1. ordinary_grimoire.png              (Grimoire of Ordinary Magic)
  2. elder_sage_grimoire.png            (Grimoire of the Elder Sage)
  3. chronos_dilatation_watch_clean.png (Chronos Time Watch)
  4. mana_concealment_pendant.png       (Mana Concealment Pendant)
  5. mirror_lotus_ring.png              (Ring of the Mirror Lotus)
  6. affinity_ring_ordinary_magic.png   (Ring of Ordinary Magic Affinity)
  7. affinity_ring_black_hole.png       (Ring of Black Hole Affinity)
  8. horn_of_corruption.png             (Horn of Corruption — severed Qual horn)
  9. corruption_core.png                (Qual's Core of Corruption — pulsing mana heart)

Standards (per .agents/rules/pixel-art.md):
  - Native 32x32 16-bit RPG pixel art (12-24 colors, <= 24 PASS threshold)
  - Strict binary alpha (0 or 255), transparent pixels = (0, 0, 0, 0)
  - Pure Python 3 stdlib + Pillow (zero numpy dependency)

Usage:
  python tools/generate_remastered_items.py
"""

from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Iterable, List, Optional, Sequence, Set, Tuple

BASE_DIR = Path(__file__).resolve().parent.parent
if str(BASE_DIR) not in sys.path:
    sys.path.insert(0, str(BASE_DIR))

from tools.pixel_art_kit import PixelCanvas, inspect_texture

OUT_DIR = BASE_DIR / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "textures" / "item"


# ==============================================================================
# Shared Pixel Craft Helpers
# ==============================================================================


def _point_in_poly(x: float, y: float, poly: Sequence[Tuple[float, float]]) -> bool:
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


def _fill_poly(c: PixelCanvas, poly: Sequence[Tuple[float, float]], color: str) -> None:
    min_x = max(0, int(math.floor(min(p[0] for p in poly))))
    max_x = min(c.width - 1, int(math.ceil(max(p[0] for p in poly))))
    min_y = max(0, int(math.floor(min(p[1] for p in poly))))
    max_y = min(c.height - 1, int(math.ceil(max(p[1] for p in poly))))
    for y in range(min_y, max_y + 1):
        for x in range(min_x, max_x + 1):
            if _point_in_poly(x + 0.5, y + 0.5, poly):
                c.px(x, y, color)


def _add_selective_outline(
    c: PixelCanvas,
    default_ink: str,
    tl_ink: str,
    br_ink: Optional[str] = None,
    tl_thresh: float = -5.5,
    br_thresh: float = 6.0,
    preserve_transparent: Optional[Iterable[Tuple[int, int]]] = None,
) -> None:
    """Add a 1px 4-connected colored outline softened on top-left lit edges."""
    br_ink = br_ink or default_ink
    skip: Set[Tuple[int, int]] = set(preserve_transparent or ())
    w, h = c.width, c.height
    snap = [[c.get(x, y)[3] > 0 for x in range(w)] for y in range(h)]
    xs = [x for y in range(h) for x in range(w) if snap[y][x]]
    ys = [y for y in range(h) for x in range(w) if snap[y][x]]
    cx = (min(xs) + max(xs)) * 0.5 if xs else w * 0.5
    cy = (min(ys) + max(ys)) * 0.5 if ys else h * 0.5
    for y in range(h):
        for x in range(w):
            if snap[y][x] or (x, y) in skip:
                continue
            adj = (
                (x > 0 and snap[y][x - 1])
                or (x + 1 < w and snap[y][x + 1])
                or (y > 0 and snap[y - 1][x])
                or (y + 1 < h and snap[y + 1][x])
            )
            if adj:
                diag = (x - cx) + (y - cy)
                if diag < tl_thresh:
                    c.px(x, y, tl_ink)
                elif diag > br_thresh:
                    c.px(x, y, br_ink)
                else:
                    c.px(x, y, default_ink)


def _finalize(c: PixelCanvas, clean_orphans: bool = True) -> PixelCanvas:
    c.binarize_alpha(128)
    if clean_orphans:
        c.clean_orphans()
    return c


# ==============================================================================
# Shared Isometric Grimoire Base Builder (Rectangular Tome Proportions)
# ==============================================================================


def _build_isometric_grimoire(
    *,
    ink: str,
    ink_tl: str,
    cov_deep: str,
    cov_sh: str,
    cov_mid: str,
    cov_lt: str,
    cov_hi: str,
    gold_deep: str,
    gold_sh: str,
    gold_mid: str,
    gold_lt: str,
    gold_hi: str,
    page_sh: str,
    page_mid: str,
    page_lt: str,
    page_hi: str,
    ribbon_sh: str,
    ribbon_mid: str,
    ribbon_lt: str,
    emblem_fn,
    has_strap: bool = False,
) -> PixelCanvas:
    """
    Crisp 32x32 isometric 3/4 rectangular spellbook:
      - Elongated spine along upper-left (L -> T) so silhouette reads unmistakably as a stately tome
      - Thick layered parchment page stack tucked cleanly along bottom-left (L->B) & fore-edge (B->R)
      - Flush antique gold corner brackets, ribbed spine bands, fore-edge clasp, and swallowtail ribbon
    """
    c = PixelCanvas(32, 32)

    T = (17.5, 2.8)
    R = (27.8, 10.6)
    B = (14.2, 22.0)
    L = (3.9, 14.2)

    L_b = (3.9, 19.2)
    B_b = (14.2, 27.0)
    R_b = (27.8, 15.6)

    # 1. Back cover bottom lip
    _fill_poly(c, [L, B, R, R_b, B_b, L_b], cov_deep)
    for x in range(4, 15):
        y_edge = int(round(19.2 + (27.0 - 19.2) * (x - 3.9) / 10.3))
        c.px(x, y_edge, cov_sh)
    for x in range(15, 28):
        y_edge = int(round(27.0 + (15.6 - 27.0) * (x - 14.2) / 13.6))
        c.px(x, y_edge, cov_deep)

    # 2. Recessed layered parchment page stacks (1px cast shadow under upper cover + clean parallel bands)
    for x in range(5, 15):
        t = (x - 3.9) / 10.3
        y_top = int(round(14.3 + (22.1 - 14.3) * t))
        c.px(x, y_top + 1, page_sh)
        c.px(x, y_top + 2, page_hi)
        c.px(x, y_top + 3, page_lt)
        c.px(x, y_top + 4, page_mid)

    for x in range(15, 27):
        t = (x - 14.2) / 13.6
        y_top = int(round(22.1 + (10.8 - 22.1) * t))
        c.px(x, y_top + 1, page_sh)
        c.px(x, y_top + 2, page_lt)
        c.px(x, y_top + 3, page_mid)
        c.px(x, y_top + 4, page_sh)

    for dy in range(1, 5):
        c.px(14, 22 + dy, page_sh if dy in (1, 4) else page_mid)

    # 3. Swallowtail bookmark ribbon anchored cleanly inside bottom-left pages (crisp V-notch!)
    ribbon_pts = [
        (8, 21, ribbon_sh), (9, 22, ribbon_lt),
        (7, 22, ribbon_mid), (8, 22, ribbon_lt),
        (7, 23, ribbon_lt), (8, 23, ribbon_lt), (9, 23, ribbon_mid),
        (6, 24, ribbon_mid), (7, 24, ribbon_lt), (8, 24, ribbon_mid),
        (6, 25, ribbon_mid), (7, 25, ribbon_mid), (8, 25, ribbon_sh),
        (6, 26, ribbon_sh), (8, 26, ribbon_sh),
    ]
    for rx, ry, rcol in ribbon_pts:
        c.px(rx, ry, rcol)

    # 4. Leather Front Cover with rounded upper-left spine ridge & beveled edges
    _fill_poly(c, [T, R, B, L], cov_mid)

    def _edge_dist(px: float, py: float, a: Tuple[float, float], b: Tuple[float, float], inner: Tuple[float, float]) -> float:
        ex, ey = b[0] - a[0], b[1] - a[1]
        el = math.hypot(ex, ey) + 1e-9
        nx, ny = -ey / el, ex / el
        if (inner[0] - a[0]) * nx + (inner[1] - a[1]) * ny < 0:
            nx, ny = -nx, -ny
        return (px - a[0]) * nx + (py - a[1]) * ny

    center = ((T[0] + R[0] + B[0] + L[0]) * 0.25, (T[1] + R[1] + B[1] + L[1]) * 0.25)
    for y in range(2, 24):
        for x in range(3, 29):
            if not _point_in_poly(x + 0.5, y + 0.5, [T, R, B, L]):
                continue
            d_spine = _edge_dist(x + 0.5, y + 0.5, L, T, center)
            d_fore = _edge_dist(x + 0.5, y + 0.5, B, R, center)
            d_tr = _edge_dist(x + 0.5, y + 0.5, T, R, center)
            d_bl = _edge_dist(x + 0.5, y + 0.5, L, B, center)

            if d_spine < 1.1:
                c.px(x, y, cov_hi)
            elif d_spine < 2.2:
                c.px(x, y, cov_lt)
            elif d_spine < 3.1:
                c.px(x, y, cov_deep)
            elif d_fore < 1.1 or d_bl < 1.0:
                c.px(x, y, cov_sh)
            elif d_tr < 1.1:
                c.px(x, y, cov_lt)
            else:
                grad = (x - center[0]) * 0.8 + (y - center[1]) * 0.9
                if grad < -4.0:
                    c.px(x, y, cov_lt)
                elif grad > 5.0:
                    c.px(x, y, cov_sh)
                else:
                    c.px(x, y, cov_mid)

    # 3 raised antique-gold spine ribs
    for frac in (0.24, 0.50, 0.76):
        sx = L[0] + (T[0] - L[0]) * frac
        sy = L[1] + (T[1] - L[1]) * frac
        ix, iy = int(round(sx)), int(round(sy))
        c.px(ix, iy, gold_hi)
        c.px(ix + 1, iy + 1, gold_mid)
        c.px(ix + 2, iy + 1, gold_sh)

    # 5. Flush Antique Gold Corner Mounts
    for x, y, col in [
        # Top corner
        (17, 3, gold_hi), (18, 3, gold_lt), (16, 4, gold_hi), (17, 4, gold_lt),
        (18, 4, gold_mid), (19, 4, gold_lt), (15, 5, gold_mid), (17, 5, gold_sh), (19, 5, gold_sh),
        # Right corner
        (26, 10, gold_lt), (27, 10, gold_mid), (26, 11, gold_hi), (27, 11, gold_mid),
        (25, 11, gold_lt), (25, 12, gold_sh), (26, 12, gold_sh), (24, 11, gold_mid),
        # Bottom corner
        (14, 21, gold_mid), (13, 20, gold_lt), (14, 20, gold_hi), (15, 20, gold_lt),
        (12, 19, gold_sh), (14, 19, gold_mid), (16, 19, gold_sh), (14, 22, gold_deep),
        # Left corner
        (4, 14, gold_hi), (5, 14, gold_lt), (5, 15, gold_mid),
        (6, 15, gold_sh), (4, 15, gold_mid),
    ]:
        c.px(x, y, col)

    # 6. Fore-edge Clasp / Leather Strap
    if has_strap:
        for x, y, col in [
            (20, 15, gold_lt), (21, 16, gold_hi), (22, 17, gold_mid),
            (21, 15, cov_lt), (22, 16, cov_mid), (23, 17, cov_sh),
            (21, 17, gold_lt), (22, 18, gold_hi), (23, 18, gold_mid),
            (21, 18, gold_sh), (22, 19, gold_mid), (23, 19, gold_deep),
            (21, 19, cov_deep), (22, 20, gold_deep),
        ]:
            c.px(x, y, col)
        c.px(20, 18, page_sh)
        c.px(20, 19, page_sh)
    else:
        for x, y, col in [
            (20, 16, gold_hi), (21, 16, gold_lt), (21, 17, gold_hi),
            (20, 17, gold_lt), (21, 18, gold_mid), (22, 18, gold_sh),
            (21, 19, gold_deep), (22, 19, gold_deep),
        ]:
            c.px(x, y, col)

    # 7. Custom Cover Emblem
    emblem_fn(c)

    # 8. Selective colored 1px outer outline
    _add_selective_outline(c, default_ink=ink, tl_ink=ink_tl, br_ink=ink)
    return _finalize(c)


# ==============================================================================
# 1. Ordinary Grimoire (Grimoire of Ordinary Magic)
# ==============================================================================


def generate_ordinary_grimoire() -> PixelCanvas:
    """32x32 Twilight Indigo & Antique Gold tome bearing the luminous Arcane Cyan Zoltraak Star."""
    ink = "#120F24"
    ink_tl = "#34366E"
    cov_deep = "#120F24"
    cov_sh = "#1F1D42"
    cov_mid = "#2E3063"
    cov_lt = "#484E8C"
    cov_hi = "#6B76B8"

    gold_deep = "#4F2510"
    gold_sh = "#8F4B18"
    gold_mid = "#D99626"
    gold_lt = "#F7CC52"
    gold_hi = "#FFF4B3"

    page_sh = "#63422E"
    page_mid = "#A8835B"
    page_lt = "#E3CBA0"
    page_hi = "#FFF3D6"

    c_sh = "#1D5A96"
    c_mid = "#38B2EB"
    c_lt = "#9CEEFF"
    c_hi = "#EEFFFF"

    def draw_zoltraak_emblem(c: PixelCanvas) -> None:
        cx, cy = 16.5, 12.0
        for y in range(7, 18):
            for x in range(11, 23):
                d = abs(x - cx) / 4.8 + abs(y - cy) / 3.9
                if 0.84 <= d <= 1.08:
                    c.px(x, y, gold_lt if (x + y) < 27 else (gold_mid if (x + y) < 30 else gold_sh))
                elif d < 0.84:
                    c.px(x, y, cov_sh)

        for x, y, col in [
            (16, 9, c_mid), (17, 9, c_sh),
            (16, 10, c_lt), (17, 10, c_mid),
            (16, 14, c_lt), (17, 14, c_mid),
            (16, 15, c_sh), (17, 15, c_sh),
            (12, 12, c_sh), (13, 12, c_mid), (14, 12, c_lt),
            (19, 12, c_lt), (20, 12, c_mid), (21, 12, c_sh),
            (15, 11, c_mid), (18, 11, c_mid),
            (15, 13, c_mid), (18, 13, c_sh),
            (15, 12, c_lt), (18, 12, c_lt),
            (16, 11, c_lt), (17, 11, c_lt),
            (16, 13, c_lt), (17, 13, c_mid),
            (16, 12, c_hi), (17, 12, c_hi),
        ]:
            c.px(x, y, col)

    return _build_isometric_grimoire(
        ink=ink, ink_tl=ink_tl,
        cov_deep=cov_deep, cov_sh=cov_sh, cov_mid=cov_mid, cov_lt=cov_lt, cov_hi=cov_hi,
        gold_deep=gold_deep, gold_sh=gold_sh, gold_mid=gold_mid, gold_lt=gold_lt, gold_hi=gold_hi,
        page_sh=page_sh, page_mid=page_mid, page_lt=page_lt, page_hi=page_hi,
        ribbon_sh=c_sh, ribbon_mid=c_mid, ribbon_lt=c_lt,
        emblem_fn=draw_zoltraak_emblem,
        has_strap=False,
    )


# ==============================================================================
# 2. Elder Sage Grimoire (Grimoire of the Elder Sage — Qual's Forbidden Tome)
# ==============================================================================


def generate_elder_sage_grimoire() -> PixelCanvas:
    """32x32 Royal Plum & Antique Gold forbidden tome with Qual's golden sun-seal & magenta core."""
    ink = "#1B0E2B"
    ink_tl = "#582780"
    cov_deep = "#1B0E2B"
    cov_sh = "#3D1C5E"
    cov_mid = "#642B91"
    cov_lt = "#8E47BF"
    cov_hi = "#BA7AE6"

    gold_deep = "#4F2510"
    gold_sh = "#8F4B18"
    gold_mid = "#D99626"
    gold_lt = "#F7CC52"
    gold_hi = "#FFF4B3"

    page_sh = "#54473E"
    page_mid = "#8F8070"
    page_lt = "#CFC2AC"
    page_hi = "#F2EAD9"

    m_sh = "#75143D"
    m_mid = "#D42670"
    m_lt = "#FF6EB4"
    m_hi = "#FFD6FF"

    def draw_qual_seal(c: PixelCanvas) -> None:
        # Hand-smoothed crisp isometric golden magic ring (zero chunky corner knots!)
        cx, cy = 16.5, 12.0
        for y in range(8, 17):
            for x in range(11, 23):
                r = math.hypot((x - cx) / 4.7, (y - cy) / 3.7)
                if r < 0.80:
                    c.px(x, y, cov_deep)
                elif r <= 1.03:
                    c.px(x, y, gold_hi if (x + y) < 26 else (gold_lt if (x + y) < 30 else gold_mid))

        # Crisp golden cardinal sun-seal points
        for x, y, col in [
            (16, 7, gold_hi), (17, 7, gold_lt),
            (16, 17, gold_mid), (17, 17, gold_sh),
            (11, 12, gold_hi), (22, 12, gold_mid),
        ]:
            c.px(x, y, col)

        # Blazing Corrupted Crimson-Magenta Eye/Star inside the golden ring
        for x, y, col in [
            (16, 10, m_mid), (17, 10, m_sh),
            (15, 11, m_sh), (16, 11, m_lt), (17, 11, m_mid), (18, 11, m_sh),
            (14, 12, m_mid), (15, 12, m_lt), (16, 12, m_hi), (17, 12, m_hi), (18, 12, m_lt), (19, 12, m_mid),
            (15, 13, m_mid), (16, 13, m_lt), (17, 13, m_mid), (18, 13, m_sh),
            (16, 14, m_sh), (17, 14, m_sh),
        ]:
            c.px(x, y, col)

    return _build_isometric_grimoire(
        ink=ink, ink_tl=ink_tl,
        cov_deep=cov_deep, cov_sh=cov_sh, cov_mid=cov_mid, cov_lt=cov_lt, cov_hi=cov_hi,
        gold_deep=gold_deep, gold_sh=gold_sh, gold_mid=gold_mid, gold_lt=gold_lt, gold_hi=gold_hi,
        page_sh=page_sh, page_mid=page_mid, page_lt=page_lt, page_hi=page_hi,
        ribbon_sh=m_sh, ribbon_mid=m_mid, ribbon_lt=m_lt,
        emblem_fn=draw_qual_seal,
        has_strap=True,
    )


# ==============================================================================
# 3. Chronos Time Watch (chronos_dilatation_watch_clean.png)
# ==============================================================================


def generate_chronos_watch() -> PixelCanvas:
    """
    32x32 Antique Brass Pocket Watch with Gargantua Event Horizon dial:
      - Warm antique-brass case with true hollow fob loop & chronograph side pusher
      - Canon +18 deg tilted Gargantua accretion disk (lower-left -> upper-right)
      - Orthogonal cool mirror-silver clock hands (~10:40 / 4:20) — zero overlap with accretion disk!
    """
    c = PixelCanvas(32, 32)

    ink = "#241108"
    ink_tl = "#8C5119"
    b_deep = "#4A250E"
    b_sh = "#8C5119"
    b_mid = "#D49831"
    b_lt = "#F5CE67"
    b_hi = "#FFF5BA"

    v_void = "#080612"
    v_deep = "#17122E"
    v_mid = "#2C2252"

    a_sh = "#8C2D0C"
    a_mid = "#D96B14"
    a_lt = "#F5A82C"
    a_hi = "#FFE580"

    h_mid = "#8FB4D9"
    h_lt = "#D4ECFF"
    h_hi = "#FFFFFF"

    cx, cy = 15.5, 17.8

    # 1. Crisp hollow brass fob bow loop (y=2..6, clean 2x2 transparent window inside!)
    bow_pts = [
        (14, 2, b_hi), (15, 2, b_hi), (16, 2, b_lt), (17, 2, b_mid),
        (13, 3, b_hi), (18, 3, b_mid),
        (13, 4, b_lt), (18, 4, b_sh),
        (13, 5, b_mid), (14, 5, b_lt), (15, 5, b_hi), (16, 5, b_mid), (17, 5, b_sh), (18, 5, b_sh),
        (14, 6, b_mid), (15, 6, b_lt), (16, 6, b_mid), (17, 6, b_deep),
    ]
    for x, y, col in bow_pts:
        c.px(x, y, col)
    # Preserve clean hollow center of fob ring (true transparency through the loop!)
    bow_hole = [(15, 3), (16, 3), (15, 4), (16, 4)]

    # Chronograph side button at ~2 o'clock
    for x, y, col in [
        (22, 8, b_lt), (23, 8, b_hi), (24, 9, b_mid), (23, 9, b_lt), (22, 9, b_sh), (23, 10, b_sh),
    ]:
        c.px(x, y, col)

    # 2. Main Antique Brass Case & Deep Cosmic Watch Face
    for y in range(6, 30):
        for x in range(4, 28):
            dx = (x + 0.5) - cx
            dy = (y + 0.5) - cy
            r = math.hypot(dx, dy)
            if 9.2 <= r <= 11.3:
                lit = dx + dy
                if lit < -6.5:
                    c.px(x, y, b_hi)
                elif lit < -1.0:
                    c.px(x, y, b_lt)
                elif lit < 5.0:
                    c.px(x, y, b_mid)
                elif lit < 9.5:
                    c.px(x, y, b_sh)
                else:
                    c.px(x, y, b_deep)
            elif 8.2 <= r < 9.2:
                lit = dx + dy
                c.px(x, y, b_deep if lit < -2.5 else (b_sh if lit < 4.5 else b_mid))
            elif r < 8.2:
                c.px(x, y, v_deep if r > 5.8 else v_mid)

    # 3. Canon +20 deg Tilted Gargantua Black Hole (lower-left -> upper-right, matching Singularity Shard!)
    tilt = math.radians(20.0)
    ct, st = math.cos(tilt), math.sin(tilt)
    for y in range(11, 25):
        for x in range(8, 24):
            dx = (x + 0.5) - cx
            dy = (y + 0.5) - cy
            u = dx * ct - dy * st
            v = dx * st + dy * ct
            r_ell = math.hypot(u / 7.3, v / 1.7)
            if r_ell <= 1.0 and math.hypot(dx, dy) < 7.8:
                if r_ell < 0.60:
                    c.px(x, y, a_lt if u < 0.5 else a_mid)
                else:
                    c.px(x, y, a_mid if u < 0.0 else a_sh)

    # Stark circular pitch-black Event Horizon + crisp photon ring
    for y in range(13, 23):
        for x in range(11, 21):
            dx = (x + 0.5) - cx
            dy = (y + 0.5) - cy
            r = math.hypot(dx, dy)
            if r < 2.95:
                c.px(x, y, v_void)
            elif r < 3.85:
                c.px(x, y, a_hi if (dx + dy) < -1.0 else (a_lt if (dx + dy) < 1.8 else a_mid))

    # Crisp 1px bright equatorial accretion arc cutting across lower-front of black sphere
    for u_i in range(-58, 59, 6):
        u = u_i / 10.0
        v = 0.85
        px = int(round(cx + u * ct + v * st - 0.5))
        py = int(round(cy - u * st + v * ct - 0.5))
        c.px(px, py, a_hi if u < 1.5 else a_lt)

    # 4. Crisp Cardinal Brass Hour Ticks (12, 3, 6, 9)
    for x, y in [(15, 10), (16, 10), (15, 25), (16, 25), (8, 17), (8, 18), (23, 17), (23, 18)]:
        c.px(x, y, b_hi if (y < 18 or x < 15) else b_lt)

    # 5. Angled Cool Mirror-Silver Clock Hands (~4:00 — crisp 135 deg V-bend, never a straight slash!)
    # Long minute hand pointing straight UP toward 12:00
    for x, y, col in [
        (15, 16, h_hi), (15, 15, h_hi), (15, 14, h_lt), (15, 13, h_lt), (15, 12, h_mid),
    ]:
        c.px(x, y, col)
    # Shorter hour hand angled cleanly down-right toward ~4:30 (orthogonal to +20 deg disk!)
    for x, y, col in [
        (16, 18, h_hi), (17, 19, h_hi), (18, 20, h_lt), (19, 21, h_mid),
    ]:
        c.px(x, y, col)
    # Crisp silver center axle pin inside event horizon
    c.px(15, 17, h_hi)

    # Bottom brass finial nub
    c.px(15, 29, b_sh)
    c.px(16, 29, b_deep)

    _add_selective_outline(c, default_ink=ink, tl_ink=ink_tl, br_ink=ink, preserve_transparent=bow_hole)
    return _finalize(c)


# ==============================================================================
# 4. Mana Concealment Pendant (mana_concealment_pendant.png)
# ==============================================================================


def generate_mana_concealment_pendant() -> PixelCanvas:
    """
    32x32 Ancient Elven Mana Concealment Pendant:
      - Linked antique-gold necklace chain (with alternating dark/bright link rhythm)
      - Elven crescent-winged gold & mirror-silver locket compressing a glowing arcane-cyan seal
      - Clean 1px bottom margin (y=30 outline, y=31 clear)
    """
    c = PixelCanvas(32, 32)

    ink = "#120F24"
    ink_tl = "#4A5B73"
    g_deep = "#4F2510"
    g_sh = "#8F4B18"
    g_mid = "#D99626"
    g_lt = "#F7CC52"
    g_hi = "#FFF4B3"

    s_sh = "#4A5B73"
    s_mid = "#859AB3"
    s_lt = "#C2D5E6"
    s_hi = "#F2F9FF"

    v_deep = "#1A1436"
    v_mid = "#2E2A63"
    c_sh = "#1D5A96"
    c_mid = "#38B2EB"
    c_lt = "#9CEEFF"
    c_hi = "#EEFFFF"

    # 1. Linked antique-gold necklace chain (alternating bright/shadow link pixels for true chain texture!)
    chain_pts = [
        (15, 2, g_hi), (16, 2, g_mid),
        (13, 2, g_lt), (14, 2, g_sh), (17, 2, g_lt), (18, 2, g_sh),
        (11, 3, g_hi), (12, 3, g_mid), (19, 3, g_mid), (20, 3, g_sh),
        (10, 4, g_sh), (11, 4, g_lt), (20, 4, g_lt), (21, 4, g_sh),
        (9, 5, g_hi), (10, 5, g_mid), (21, 5, g_sh), (22, 5, g_mid),
        (9, 6, g_sh), (10, 6, g_lt), (21, 6, g_lt), (22, 6, g_sh),
        (10, 7, g_hi), (11, 7, g_sh), (20, 7, g_sh), (21, 7, g_mid),
        (11, 8, g_lt), (12, 8, g_mid), (13, 8, g_hi),
        (18, 8, g_mid), (19, 8, g_lt), (20, 8, g_sh),
    ]
    for x, y, col in chain_pts:
        c.px(x, y, col)

    # 2. Bail clasp & sweeping elven wing scrolls
    for x, y, col in [
        (14, 8, g_hi), (15, 8, g_hi), (16, 8, g_lt), (17, 8, g_mid),
        (14, 9, g_lt), (15, 9, g_hi), (16, 9, g_lt), (17, 9, g_sh),
        (6, 13, g_hi), (7, 12, g_hi), (8, 11, g_lt), (9, 11, g_hi), (10, 11, g_lt), (11, 10, g_mid),
        (7, 13, g_lt), (8, 12, g_mid), (9, 12, g_mid),
        (25, 13, g_mid), (24, 12, g_lt), (23, 11, g_mid), (22, 11, g_lt), (21, 11, g_mid), (20, 10, g_sh),
        (24, 13, g_sh), (23, 12, g_sh), (22, 12, g_deep),
    ]:
        c.px(x, y, col)

    # 3. Sculpted Shield-Teardrop Elven Locket (shifted up 1px so bottom finial ends at y=29, outline y=30!)
    outer_poly = [
        (15.5, 9.2), (24.0, 15.6), (22.6, 22.8), (15.5, 28.6), (8.4, 22.8), (7.0, 15.6)
    ]
    silver_poly = [
        (15.5, 11.2), (22.0, 16.2), (20.8, 22.0), (15.5, 26.4), (10.2, 22.0), (9.0, 16.2)
    ]
    gem_poly = [
        (15.5, 13.0), (20.2, 16.8), (19.3, 21.3), (15.5, 24.6), (11.7, 21.3), (10.8, 16.8)
    ]

    for y in range(9, 29):
        for x in range(7, 25):
            if _point_in_poly(x + 0.5, y + 0.5, outer_poly):
                diag = (x - 15.5) + (y - 18.0)
                if diag < -6.0:
                    c.px(x, y, g_hi)
                elif diag < -1.0:
                    c.px(x, y, g_lt)
                elif diag < 4.0:
                    c.px(x, y, g_mid)
                elif diag < 8.0:
                    c.px(x, y, g_sh)
                else:
                    c.px(x, y, g_deep)

    for y in range(11, 27):
        for x in range(9, 23):
            if _point_in_poly(x + 0.5, y + 0.5, silver_poly):
                diag = (x - 15.5) + (y - 18.3)
                if diag < -3.5:
                    c.px(x, y, s_hi)
                elif diag < 0.8:
                    c.px(x, y, s_lt)
                elif diag < 4.5:
                    c.px(x, y, s_mid)
                else:
                    c.px(x, y, s_sh)

    for y in range(12, 26):
        for x in range(10, 22):
            if _point_in_poly(x + 0.5, y + 0.5, gem_poly):
                diag = (x - 15.5) + (y - 18.5)
                c.px(x, y, v_mid if diag < 1.0 else v_deep)

    # Crisp compressed 4-point arcane mana star sealed inside the midnight chamber
    for x, y, col in [
        (15, 14, c_sh), (16, 14, c_sh), (15, 22, c_sh), (16, 22, c_sh),
        (12, 18, c_sh), (19, 18, c_sh),
        (15, 15, c_mid), (16, 15, c_mid), (15, 21, c_mid), (16, 21, c_sh),
        (14, 16, c_mid), (15, 16, c_lt), (16, 16, c_lt), (17, 16, c_mid),
        (13, 17, c_mid), (14, 17, c_lt), (15, 17, c_hi), (16, 17, c_hi), (17, 17, c_lt), (18, 17, c_mid),
        (13, 18, c_lt), (14, 18, c_hi), (15, 18, c_hi), (16, 18, c_hi), (17, 18, c_lt), (18, 18, c_mid),
        (13, 19, c_mid), (14, 19, c_lt), (15, 19, c_hi), (16, 19, c_lt), (17, 19, c_mid), (18, 19, c_sh),
        (14, 20, c_mid), (15, 20, c_lt), (16, 20, c_mid), (17, 20, c_sh),
        # 4 subtle diagonal gold corner studs on the silver collar framing the seal
        (11, 15, g_hi), (20, 15, g_lt), (11, 21, g_lt), (20, 21, g_sh),
        # Crisp bottom gold finial (y=28..29 -> outline sits cleanly at y=30!)
        (15, 28, g_lt), (16, 28, g_mid), (15, 29, g_mid), (16, 29, g_deep),
    ]:
        c.px(x, y, col)

    _add_selective_outline(c, default_ink=ink, tl_ink=ink_tl, br_ink=ink, tl_thresh=-8.5)
    return _finalize(c)


# ==============================================================================
# Shared Mathematically Centered 3/4 Finger Ring Band Builder (cx = 15.5)
# ==============================================================================


def _draw_ring_band(
    c: PixelCanvas,
    *,
    band_deep: str,
    band_sh: str,
    band_mid: str,
    band_lt: str,
    band_hi: str,
    cx: float = 15.5,
    cy: float = 19.0,
) -> None:
    """Draw a perfectly centered, dimensional 3/4 finger ring hoop with smooth silhouette."""
    for y in range(7, 30):
        for x in range(4, 28):
            dx = (x + 0.5) - cx
            dy = (y + 0.5) - cy
            ro = math.hypot(dx / 10.1, dy / 9.3)
            ri = math.hypot((dx + 0.35) / 6.6, (dy + 0.55) / 5.95)
            if ro <= 1.0 and ri >= 1.0:
                is_inner_rim = ri < 1.18 and (dx + dy) < 1.8
                if is_inner_rim:
                    c.px(x, y, band_deep if (dx + dy) < -3.0 else band_sh)
                else:
                    lit = dx * 0.72 + dy * 0.69
                    if lit < -5.8:
                        c.px(x, y, band_hi)
                    elif lit < -1.8:
                        c.px(x, y, band_lt)
                    elif lit < 3.4:
                        c.px(x, y, band_mid)
                    elif lit < 7.2:
                        c.px(x, y, band_sh)
                    else:
                        c.px(x, y, band_mid if ro > 0.88 and abs(dx - 3.5) < 3.0 else band_deep)


# ==============================================================================
# 5. Ring of the Mirror Lotus (mirror_lotus_ring.png)
# ==============================================================================


def generate_mirror_lotus_ring() -> PixelCanvas:
    """
    32x32 Polished Mirror-Silver Ring crowned with Himmel's iconic Blooming Mirrored Lotus:
      - Tall pointed central crimson-rose bud flanked by graceful lower-arching outer lotus petals
        (unmistakable open lotus flower silhouette — neither a bow nor a flat tiara!)
      - Pearl-white mirrored specular tips + curved antique-gold calyx setting
    """
    c = PixelCanvas(32, 32)

    ink = "#1D1624"
    ink_tl = "#4A5B73"
    s_deep = "#222A38"
    s_sh = "#4A5B73"
    s_mid = "#859AB3"
    s_lt = "#C2D5E6"
    s_hi = "#F2F9FF"

    r_deep = "#4A0A1B"
    r_sh = "#8C122B"
    r_mid = "#DB233E"
    r_lt = "#FF6B78"
    r_hi = "#FFE3E8"

    g_sh = "#8F4B18"
    g_mid = "#D99626"
    g_lt = "#F7CC52"
    g_hi = "#FFF4B3"

    # 1. Centered Mirror Silver hoop
    _draw_ring_band(
        c,
        band_deep=s_deep, band_sh=s_sh, band_mid=s_mid, band_lt=s_lt, band_hi=s_hi,
        cx=15.5, cy=19.2,
    )

    # 2. Authentic Blooming Mirrored Lotus Silhouette (stepped pyramidal lotus petals!)
    # Lower outward-cupping sepal petals (curving gracefully outward at y=7..11!)
    _fill_poly(c, [(8.2, 7.6), (13.0, 8.2), (14.2, 11.4), (10.4, 11.6)], r_lt)
    _fill_poly(c, [(22.8, 7.6), (20.6, 11.6), (16.8, 11.4), (18.0, 8.2)], r_sh)

    # Mid-height inner-left & inner-right cupped lotus petals (y=4.5..11)
    _fill_poly(c, [(11.2, 4.6), (14.6, 6.4), (14.8, 11.2), (11.6, 10.6)], r_mid)
    _fill_poly(c, [(19.8, 4.6), (19.4, 10.6), (16.2, 11.2), (16.4, 6.4)], r_sh)

    # Tall regal central lotus bud rising cleanly to y=2!
    _fill_poly(c, [(15.5, 2.0), (18.0, 6.0), (17.4, 11.2), (13.6, 11.2), (13.0, 6.0)], r_mid)

    # Hand-placed mirrored lotus shading, pale-silver/rose inner sheen, & gilded calyx cradle
    for x, y, col in [
        # Tall central lotus bud (mirror-pearl peak!)
        (15, 2, r_hi), (15, 3, s_hi), (16, 3, r_hi),
        (14, 4, r_hi), (15, 4, r_hi), (16, 4, r_lt),
        (14, 5, r_lt), (15, 5, r_hi), (16, 5, r_mid), (17, 5, r_sh),
        (14, 6, r_mid), (15, 6, r_lt), (16, 6, r_mid), (17, 6, r_sh),
        (14, 7, r_mid), (15, 7, r_lt), (16, 7, r_sh), (17, 7, r_deep),
        (14, 8, r_sh), (15, 8, r_mid), (16, 8, r_sh),
        # Inner-left cupped petal (separated from center bud by crisp dark crease)
        (11, 5, r_hi), (12, 5, r_hi), (12, 6, r_lt), (13, 6, r_deep),
        (12, 7, r_lt), (13, 7, r_deep), (12, 8, r_mid), (13, 8, r_sh),
        # Inner-right cupped petal
        (19, 5, r_lt), (18, 6, r_deep), (19, 6, r_mid),
        (18, 7, r_deep), (19, 7, r_mid), (18, 8, r_deep), (19, 8, r_sh),
        # Outer-left sweeping lotus petal (bright mirrored pearl-rose tip!)
        (9, 8, s_hi), (10, 8, r_hi), (11, 8, r_lt), (11, 9, r_lt), (12, 9, r_mid), (13, 9, r_sh),
        (10, 9, r_hi), (10, 10, r_mid), (11, 10, r_mid),
        # Outer-right sweeping lotus petal
        (21, 8, r_lt), (20, 8, r_mid), (20, 9, r_mid), (19, 9, r_sh), (18, 9, r_deep),
        (21, 9, r_sh), (20, 10, r_deep),
        # Curved antique-gold lotus calyx cup hugging the bloom base flush to silver band
        (11, 10, g_lt), (12, 10, g_hi), (13, 10, g_hi), (14, 10, g_lt),
        (15, 10, g_hi), (16, 10, g_lt), (17, 10, g_mid), (18, 10, g_mid), (19, 10, g_sh),
        (12, 11, g_mid), (13, 11, g_lt), (14, 11, g_mid), (15, 11, g_lt),
        (16, 11, g_mid), (17, 11, g_sh), (18, 11, g_sh),
    ]:
        c.px(x, y, col)

    _add_selective_outline(c, default_ink=ink, tl_ink=ink_tl, br_ink=ink)
    return _finalize(c)


# ==============================================================================
# 6. Ring of Ordinary Magic Affinity (affinity_ring_ordinary_magic.png)
# ==============================================================================


def generate_affinity_ring_ordinary_magic() -> PixelCanvas:
    """
    32x32 Distinct Arcane Silver & Antique Gold Signet Ring crowned with a faceted
    luminous Arcane Cyan Zoltraak diamond crystal.
    """
    c = PixelCanvas(32, 32)

    ink = "#120F24"
    ink_tl = "#1D5A96"
    s_deep = "#1F243B"
    s_sh = "#3E4C73"
    s_mid = "#778EB5"
    s_lt = "#B9D1E8"
    s_hi = "#EFF8FF"

    g_deep = "#4F2510"
    g_sh = "#8F4B18"
    g_mid = "#D99626"
    g_lt = "#F7CC52"
    g_hi = "#FFF4B3"

    c_deep = "#112A4C"
    c_sh = "#1D5A96"
    c_mid = "#38B2EB"
    c_lt = "#9CEEFF"
    c_hi = "#EEFFFF"

    _draw_ring_band(
        c,
        band_deep=s_deep, band_sh=s_sh, band_mid=s_mid, band_lt=s_lt, band_hi=s_hi,
        cx=15.5, cy=19.2,
    )

    # Symmetric gold shoulder collar & inlaid arcane-cyan shoulder gems
    for x, y, col in [
        (10, 11, g_hi), (11, 10, g_lt), (12, 10, g_hi), (13, 10, g_mid),
        (18, 10, g_mid), (19, 10, g_sh), (20, 11, g_sh), (21, 11, g_deep),
        (7, 15, c_lt), (8, 14, c_mid), (23, 15, c_sh), (22, 14, c_mid),
    ]:
        c.px(x, y, col)

    # Tall Faceted Zoltraak Cyan Diamond Crystal (centered cleanly at x=15.5)
    gt = (15.5, 2.2)
    gr = (20.6, 7.2)
    gb = (15.5, 12.2)
    gl = (10.4, 7.2)

    _fill_poly(c, [gt, (15.5, 7.2), gl], c_hi)
    _fill_poly(c, [gt, gr, (15.5, 7.2)], c_lt)
    _fill_poly(c, [gl, (15.5, 7.2), gb], c_mid)
    _fill_poly(c, [(15.5, 7.2), gr, gb], c_sh)

    _fill_poly(c, [(15.5, 4.3), (18.1, 7.2), (15.5, 10.0), (12.9, 7.2)], c_mid)
    _fill_poly(c, [(15.5, 4.5), (15.5, 7.4), (13.2, 7.2)], c_hi)
    _fill_poly(c, [(15.5, 4.5), (17.8, 7.2), (15.5, 7.4)], c_lt)
    c.px(15, 6, c_hi)
    c.px(15, 7, c_hi)
    c.px(16, 7, c_lt)
    c.px(17, 9, c_deep)
    c.px(18, 8, c_deep)

    # Four sharp antique gold claw prongs gripping the diamond
    for x, y, col in [
        (11, 6, g_hi), (12, 6, g_lt), (11, 9, g_lt), (12, 9, g_mid),
        (19, 6, g_lt), (20, 6, g_mid), (19, 9, g_mid), (20, 9, g_sh),
        (14, 11, g_lt), (15, 11, g_hi), (16, 11, g_mid), (17, 11, g_sh),
        (15, 12, g_mid), (16, 12, g_deep),
    ]:
        c.px(x, y, col)

    _add_selective_outline(c, default_ink=ink, tl_ink=ink_tl, br_ink=ink)
    return _finalize(c)


# ==============================================================================
# 7. Ring of Black Hole Affinity (affinity_ring_black_hole.png)
# ==============================================================================


def generate_affinity_ring_black_hole() -> PixelCanvas:
    """
    32x32 Void-Obsidian & Antique Brass Ring crowned with an unmistakable miniature
    Gargantua Singularity Orb & canon +18 deg tilted golden-amber accretion ring.
    """
    c = PixelCanvas(32, 32)

    ink = "#080612"
    ink_tl = "#4B3E80"
    v_void = "#080612"
    v_deep = "#17122E"
    v_sh = "#2C2252"
    v_mid = "#4B3E80"
    v_lt = "#7B6BB8"
    v_hi = "#B5A6F0"

    a_deep = "#4D1908"
    a_sh = "#A34210"
    a_mid = "#EB8B1E"
    a_lt = "#FFD44D"
    a_hi = "#FFF9CC"

    b_sh = "#8C5119"
    b_mid = "#D49831"
    b_lt = "#F5CE67"

    _draw_ring_band(
        c,
        band_deep=v_deep, band_sh=v_sh, band_mid=v_mid, band_lt=v_lt, band_hi=v_hi,
        cx=15.5, cy=19.2,
    )

    for x, y, col in [
        (7, 15, b_lt), (8, 14, b_mid), (23, 15, b_mid), (24, 16, b_sh),
        (11, 11, b_lt), (12, 11, b_mid), (19, 11, b_mid), (20, 11, b_sh),
    ]:
        c.px(x, y, col)

    # Miniature Gargantua Singularity Crown (+18 deg tilt matching Singularity Shard & Chronos Watch!)
    scx, scy = 15.5, 7.6
    tilt = math.radians(18.0)
    ct, st = math.cos(tilt), math.sin(tilt)

    # Back half of slender tilted glowing accretion disk
    for y in range(2, 14):
        for x in range(6, 26):
            dx = (x + 0.5) - scx
            dy = (y + 0.5) - scy
            u = dx * ct - dy * st
            v = dx * st + dy * ct
            if v >= 0:
                continue
            re = math.hypot(u / 8.8, v / 2.0)
            if 0.42 <= re <= 1.0:
                c.px(x, y, a_lt if re < 0.72 else (a_mid if re < 0.88 else a_sh))

    # Bold circular pitch-black Event Horizon Sphere + crisp photon ring
    for y in range(2, 14):
        for x in range(10, 22):
            dx = (x + 0.5) - scx
            dy = (y + 0.5) - scy
            r = math.hypot(dx, dy)
            if r < 3.35:
                c.px(x, y, v_void)
            elif r < 4.30:
                c.px(x, y, a_hi if (dx + dy) < -1.2 else (a_lt if (dx + dy) < 1.8 else a_mid))

    # Front golden-amber accretion wings flanking the black sphere
    for y in range(3, 14):
        for x in range(6, 26):
            dx = (x + 0.5) - scx
            dy = (y + 0.5) - scy
            u = dx * ct - dy * st
            v = dx * st + dy * ct
            if v < 0:
                continue
            re = math.hypot(u / 9.0, v / 1.9)
            if re <= 1.0 and abs(u) > 3.2:
                c.px(x, y, a_hi if re < 0.55 and u < 0 else (a_lt if re < 0.78 else (a_mid if re < 0.90 else a_sh)))

    # Crisp 1px bright equatorial arc cutting cleanly across front of black sphere
    for u_i in range(-62, 63, 5):
        u = u_i / 10.0
        v = 0.95
        px = int(round(scx + u * ct + v * st - 0.5))
        py = int(round(scy - u * st + v * ct - 0.5))
        c.px(px, py, a_hi if u < 1.5 else a_lt)

    # Compact brass cradle claws neatly below the singularity
    for x, y, col in [
        (11, 10, b_lt), (12, 11, b_mid), (13, 12, b_lt),
        (14, 12, b_lt), (15, 12, b_mid), (16, 12, b_mid), (17, 12, b_sh),
        (18, 11, b_mid), (19, 10, b_sh),
    ]:
        c.px(x, y, col)

    w, h = c.width, c.height
    snap = [[c.get(x, y)[3] > 0 for x in range(w)] for y in range(h)]
    for y in range(h):
        for x in range(w):
            if snap[y][x]:
                continue
            adj_warm = False
            adj_any = False
            for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                if 0 <= nx < w and 0 <= ny < h and snap[ny][nx]:
                    adj_any = True
                    r, g, b, _ = c.get(nx, ny)
                    if r > b + 40:
                        adj_warm = True
            if adj_any:
                c.px(x, y, a_deep if adj_warm else (ink_tl if (x + y) < 26 and not adj_warm else ink))

    return _finalize(c)


# ==============================================================================
# 8. Horn of Corruption (horn_of_corruption.png — Fierce Curved Demon Horn)
# ==============================================================================


def generate_horn_of_corruption() -> PixelCanvas:
    """
    32x32 Severed Demonic Horn of Qual:
      - Bold sweeping C-hook curved demon horn with crisp sculpted transverse bone ridges
      - Jagged fractured bone rim framing the glowing corrupted magenta-violet severed base
      - Clean detached primordial mana sparks drifting off the severed fracture
    """
    c = PixelCanvas(32, 32)

    ink = "#160A24"
    ink_tl = "#4A4035"
    h_char = "#241D1B"
    h_deep = "#3E342C"
    h_sh = "#635547"
    h_mid = "#8F7F6A"
    h_lt = "#BFAEA0"
    h_hi = "#E8DEC8"

    v_deep = "#351554"
    v_mid = "#7B2CBF"
    m_sh = "#75143D"
    m_mid = "#D42670"
    m_lt = "#FF64C8"
    m_hi = "#FFE8FA"

    def horn_center(t: float) -> Tuple[float, float, float]:
        p0 = (9.0, 23.2)
        p1 = (18.8, 24.6)
        p2 = (28.0, 15.8)
        p3 = (24.2, 4.0)
        mt = 1.0 - t
        x = (mt**3) * p0[0] + 3 * (mt**2) * t * p1[0] + 3 * mt * (t**2) * p2[0] + (t**3) * p3[0]
        y = (mt**3) * p0[1] + 3 * (mt**2) * t * p1[1] + 3 * mt * (t**2) * p2[1] + (t**3) * p3[1]
        ridge_bulge = 0.45 * math.sin(t * math.pi * 11.0) * (1.0 - 0.55 * t)
        r = 4.9 * ((1.0 - t) ** 0.72) + 0.52 + ridge_bulge
        return x, y, r

    samples: List[Tuple[float, float, float, float, float, float]] = []
    n_samp = 160
    pts = [horn_center(i / (n_samp - 1)) for i in range(n_samp)]
    for i in range(n_samp):
        t = i / (n_samp - 1)
        x, y, r = pts[i]
        i0 = max(0, i - 1)
        i1 = min(n_samp - 1, i + 1)
        tx = pts[i1][0] - pts[i0][0]
        ty = pts[i1][1] - pts[i0][1]
        tl = math.hypot(tx, ty) + 1e-9
        nx, ny = -ty / tl, tx / tl
        if nx * (-0.7) + ny * (-0.7) < 0:
            nx, ny = -nx, -ny
        samples.append((t, x, y, r, nx, ny))

    for y in range(2, 30):
        for x in range(2, 30):
            best_dn = 999.0
            best = None
            for t, sx, sy, sr, nx, ny in samples:
                d = math.hypot((x + 0.5) - sx, (y + 0.5) - sy)
                dn = d / sr
                if dn < best_dn:
                    best_dn = dn
                    best = (t, sx, sy, sr, nx, ny)
            if best is None or best_dn > 1.0:
                continue
            t, sx, sy, sr, nx, ny = best
            dx = (x + 0.5) - sx
            dy = (y + 0.5) - sy
            s = (dx * nx + dy * ny) / (sr + 1e-9)

            # Deeply carved transverse growth rings for unmistakable ribbed bone texture!
            wave = math.sin(t * math.pi * 11.0)
            is_groove = wave < -0.38 and 0.14 < t < 0.82
            is_crest = wave > 0.52 and 0.14 < t < 0.78

            tip_dark = 1.9 if t > 0.82 else (1.1 if t > 0.68 else (0.45 if t > 0.54 else 0.0))
            lit = s * 2.1 + (0.48 if is_crest else 0.0) - (1.35 if is_groove else 0.0) - tip_dark

            if t < 0.12:
                c.px(x, y, h_deep if s > 0.25 else v_deep)
            elif lit > 1.35:
                c.px(x, y, h_hi)
            elif lit > 0.55:
                c.px(x, y, h_lt)
            elif lit > -0.25:
                c.px(x, y, h_mid)
            elif lit > -0.95:
                c.px(x, y, h_sh)
            elif lit > -1.65:
                c.px(x, y, h_deep)
            else:
                c.px(x, y, h_char)

    # Angled hollow severed base glowing with primordial corrupted Zoltraak mana
    for y in range(18, 29):
        for x in range(5, 14):
            dx = (x + 0.5) - 8.6
            dy = (y + 0.5) - 23.2
            u = dx * 0.88 - dy * 0.47
            v = dx * 0.47 + dy * 0.88
            rcut = math.hypot(u / 2.8, v / 4.6)
            if rcut <= 1.0:
                if rcut < 0.36:
                    c.px(x, y, m_hi)
                elif rcut < 0.62:
                    c.px(x, y, m_lt if u < 0.4 else m_mid)
                elif rcut < 0.82:
                    c.px(x, y, m_mid if v < 1.0 else m_sh)
                else:
                    c.px(x, y, v_deep if u > 0 else v_mid)

    # Fractured dark bone rim teeth overlapping the severed glow + glowing corruption fissures
    for x, y, col in [
        # Jagged bone shards framing the severed base (breaks smooth oval look -> real shattered horn!)
        (8, 19, h_lt), (9, 19, h_hi), (10, 19, h_lt), (11, 20, h_mid), (10, 21, h_sh),
        (6, 22, h_deep), (7, 22, h_sh), (9, 27, h_char), (10, 26, h_deep), (11, 26, h_sh),
        # Glowing corruption lightning fissures creeping up along the lower horn ridges
        (11, 23, m_lt), (12, 23, m_hi), (13, 22, m_lt), (14, 22, m_mid), (15, 21, m_lt),
        (16, 21, m_mid), (17, 20, m_sh), (18, 20, m_mid), (19, 19, m_sh),
        (12, 24, m_mid), (13, 25, m_mid), (14, 24, m_sh), (15, 23, m_sh),
        # Razor glint on hooked charred tip
        (25, 5, h_lt), (24, 4, h_hi),
    ]:
        c.px(x, y, col)

    _add_selective_outline(c, default_ink=ink, tl_ink=ink_tl, br_ink=ink, tl_thresh=-5.0)

    # Cleanly separated floating primordial mana ember drifting off the severed fracture
    for x, y, col in [
        (4, 27, m_mid), (5, 27, m_hi), (5, 28, m_lt),
    ]:
        c.px(x, y, col)

    return _finalize(c, clean_orphans=True)


# ==============================================================================
# 9. Qual's Core of Corruption (corruption_core.png — Demonic Heart Core Relic)
# ==============================================================================


def generate_corruption_core() -> PixelCanvas:
    """
    32x32 Qual's Core of Corruption:
      - Menacing horned obsidian-violet claw cage cradling Qual's pulsing mana heart
      - True hollow tarnished-gold pendant bail tucked cleanly between twin demon horns
      - Razor-sharp 1px vertical obsidian slit pupil centered cleanly on x=15 inside blazing core!
    """
    c = PixelCanvas(32, 32)

    ink = "#11071C"
    ink_tl = "#4E2475"
    o_deep = "#1B0E2B"
    o_sh = "#3D1C5E"
    o_mid = "#6D30A1"
    o_lt = "#A45AD9"
    o_hi = "#DDA3FF"

    m_deep = "#2E081C"
    m_sh = "#75143D"
    m_mid = "#C92460"
    m_eye = "#EB30FF"
    m_lt = "#FF78C4"
    m_hi = "#FFE8FA"

    g_deep = "#4F2510"
    g_sh = "#8F4B18"
    g_mid = "#D99626"
    g_lt = "#F7CC52"
    g_hi = "#FFF4B3"

    # Centered cleanly on x=15.0 (integer pixel column) so the 1px vertical demon slit is dead-symmetric!
    cx, cy = 15.0, 16.5

    # 1. Compact Tarnished-Gold Pendant Bail (y=2..6, crisp hollow 1x2 window at x=15, y=3..4!)
    for x, y, col in [
        (14, 2, g_hi), (15, 2, g_hi), (16, 2, g_lt),
        (13, 3, g_hi), (17, 3, g_mid),
        (13, 4, g_lt), (17, 4, g_sh),
        (13, 5, g_mid), (14, 5, g_hi), (15, 5, g_hi), (16, 5, g_lt), (17, 5, g_sh),
        (14, 6, g_lt), (15, 6, g_mid), (16, 6, g_sh),
    ]:
        c.px(x, y, col)
    bail_hole = [(14, 3), (15, 3), (16, 3), (14, 4), (15, 4), (16, 4)]
    # Wait: keep (15, 3) and (15, 4) truly transparent, and let (14,3)/(16,3) be the inner gold loop?
    # Better: gold ring at x=13 and x=17, transparent cutout at x=14..16 -> let's make gold at x=13,17 and (15,3..4) transparent!
    bail_hole = [(15, 3), (15, 4)]
    # Fill (14,3),(16,3) with inner gold bevel so the ring is crisp and (15,3..4) is a clean 1x2 slot!
    c.px(14, 3, g_lt)
    c.px(16, 3, g_sh)
    c.px(14, 4, g_mid)
    c.px(16, 4, g_deep)

    # 2. Inner Pulsing Faceted Mana Heart Crystal (symmetric around x=15.0)
    heart_poly = [
        (15.5, 6.8), (23.4, 13.6), (21.8, 21.6), (15.5, 28.4), (9.2, 21.6), (7.6, 13.6)
    ]
    for y in range(7, 29):
        for x in range(7, 25):
            if not _point_in_poly(x + 0.5, y + 0.5, heart_poly):
                continue
            dx = x - cx
            dy = y - cy
            r = math.hypot(dx / 6.4, dy / 7.8)
            if r < 0.22:
                c.px(x, y, m_hi)
            elif r < 0.42:
                c.px(x, y, m_lt if (dx + dy) < 1.0 else m_eye)
            elif r < 0.62:
                c.px(x, y, m_eye if (dx * dy) < 0 else m_mid)
            elif r < 0.80:
                c.px(x, y, m_mid if (dx + dy) < 1.5 else m_sh)
            else:
                c.px(x, y, m_deep)

    # Razor-Sharp Symmetric Qual Slit-Eye Mana Vortex (centered cleanly on x=15!)
    for x, y, col in [
        (15, 11, m_mid),
        (14, 12, m_mid), (15, 12, m_lt), (16, 12, m_eye),
        (13, 13, m_eye), (14, 13, m_lt), (15, 13, m_hi), (16, 13, m_lt), (17, 13, m_eye),
        (12, 14, m_mid), (13, 14, m_lt), (14, 14, m_hi), (15, 14, o_deep), (16, 14, m_hi), (17, 14, m_lt), (18, 14, m_mid),
        (12, 15, m_eye), (13, 15, m_hi), (14, 15, m_hi), (15, 15, ink), (16, 15, m_hi), (17, 15, m_hi), (18, 15, m_eye),
        (11, 16, m_mid), (12, 16, m_lt), (13, 16, m_hi), (14, 16, m_hi), (15, 16, ink), (16, 16, m_hi), (17, 16, m_hi), (18, 16, m_lt), (19, 16, m_mid),
        (12, 17, m_eye), (13, 17, m_hi), (14, 17, m_hi), (15, 17, ink), (16, 17, m_hi), (17, 17, m_hi), (18, 17, m_eye),
        (12, 18, m_mid), (13, 18, m_lt), (14, 18, m_hi), (15, 18, o_deep), (16, 18, m_hi), (17, 18, m_lt), (18, 18, m_mid),
        (13, 19, m_eye), (14, 19, m_lt), (15, 19, m_hi), (16, 19, m_lt), (17, 19, m_eye),
        (14, 20, m_mid), (15, 20, m_lt), (16, 20, m_mid),
        (15, 21, m_eye),
        # Upper-left crystal specular facet
        (11, 11, m_lt), (12, 10, m_hi), (12, 11, m_lt),
    ]:
        c.px(x, y, col)

    # 3. Fierce Horned Obsidian-Violet Demon Claw Cage (mirrored around x=15.5)
    left_horn = [
        (7.6, 4.0), (9.6, 7.6), (11.8, 9.8), (10.0, 12.6), (6.8, 10.6), (5.6, 6.8)
    ]
    right_horn = [
        (23.4, 4.0), (25.4, 6.8), (24.2, 10.6), (21.0, 12.6), (19.2, 9.8), (21.4, 7.6)
    ]
    left_rib = [
        (5.2, 14.2), (9.0, 14.6), (9.2, 19.6), (13.2, 25.8), (14.8, 28.8),
        (13.0, 29.5), (8.0, 24.4), (4.6, 18.4)
    ]
    right_rib = [
        (25.8, 14.2), (26.4, 18.4), (23.0, 24.4), (18.0, 29.5), (16.2, 28.8),
        (17.8, 25.8), (21.8, 19.6), (22.0, 14.6)
    ]

    for poly, is_left in ((left_horn, True), (right_horn, False), (left_rib, True), (right_rib, False)):
        for y in range(4, 30):
            for x in range(4, 28):
                if not _point_in_poly(x + 0.5, y + 0.5, poly):
                    continue
                dist_cx = abs(x - cx)
                if dist_cx < 6.4 and 9 < y < 25:
                    c.px(x, y, o_hi if (is_left and y < 18) else o_lt)
                elif is_left and y < 17:
                    c.px(x, y, o_lt if x < 9 else o_mid)
                elif y < 20:
                    c.px(x, y, o_mid if is_left else o_sh)
                else:
                    c.px(x, y, o_sh if is_left else o_deep)

    for x, y, col in [
        (7, 5, o_hi), (8, 5, o_lt), (23, 5, o_lt), (22, 5, o_mid),
        (9, 14, o_hi), (10, 15, o_lt), (11, 15, o_mid),
        (21, 14, o_lt), (20, 15, o_mid), (19, 15, o_sh),
        (9, 20, o_lt), (10, 20, o_hi), (11, 21, o_mid),
        (21, 20, o_mid), (20, 20, o_lt), (19, 21, o_sh),
        (10, 10, g_hi), (11, 10, g_lt), (11, 11, g_mid),
        (19, 10, g_lt), (20, 10, g_mid), (19, 11, g_sh),
        # Sharp bottom tarnished-gold spike finial centered on x=15!
        (14, 28, g_lt), (15, 28, g_hi), (16, 28, g_mid),
        (15, 29, g_mid),
    ]:
        c.px(x, y, col)

    _add_selective_outline(c, default_ink=ink, tl_ink=ink_tl, br_ink=ink, preserve_transparent=bail_hole)
    return _finalize(c)


# ==============================================================================
# Entrypoint
# ==============================================================================


GENERATORS = [
    ("ordinary_grimoire.png", generate_ordinary_grimoire),
    ("elder_sage_grimoire.png", generate_elder_sage_grimoire),
    ("chronos_dilatation_watch_clean.png", generate_chronos_watch),
    ("mana_concealment_pendant.png", generate_mana_concealment_pendant),
    ("mirror_lotus_ring.png", generate_mirror_lotus_ring),
    ("affinity_ring_ordinary_magic.png", generate_affinity_ring_ordinary_magic),
    ("affinity_ring_black_hole.png", generate_affinity_ring_black_hole),
    ("horn_of_corruption.png", generate_horn_of_corruption),
    ("corruption_core.png", generate_corruption_core),
]


def main() -> int:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    exit_code = 0
    for filename, fn in GENERATORS:
        canvas = fn()
        out_path = OUT_DIR / filename
        canvas.save(out_path)
        rep = inspect_texture(out_path, category="item")
        print(
            f"[{rep['status']:4s}] {out_path.relative_to(BASE_DIR)} "
            f"({rep['width']}x{rep['height']}, colors={rep['colors']}, "
            f"semiAlpha={rep['semi_transparent_pixels']}, orphans={rep.get('orphan_pixels', 0)})"
        )
        for err in rep.get("errors", []):
            print(f"       ERROR: {err}")
        for warn in rep.get("warnings", []):
            print(f"       WARN : {warn}")
        if rep["status"] == "FAIL":
            exit_code = 1
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())

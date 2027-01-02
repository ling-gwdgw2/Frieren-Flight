# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Procedural Pixel-Art UV Atlas (64x64) & Vanilla `java_block` 3D Model Generator
for Frieren's Staff (`frieren_staff.png` + `frieren_staff.json`).

Design principles:
  - Preserves exact iconic silhouette, overall bounds ([3.84, -11.4, 6.98]..[13.74, 29.45, 9.02]),
    and all 8 `display` transform slots (safe for both player hands and FrierenEchoEntity).
  - Uniform ~3.0 px / model-unit texel density across all 67 cubes (eliminates the legacy 22x
    vertical shaft stretch and 31-47x micro-pixel compression on rings & ribbon edges).
  - Tight 20-color `frieren_relic` hue-shifted palette (zero semi-alpha, zero #000000 wireframes).
  - Coordinate-matched slice UV mapping across the 4-bar octagonal ruby crown, pavilion, and gold
    bezel on BOTH front (+Z) and back (-Z) faces (zero dark corners, zero nested squashed rubies).
  - Seamless borderless forged gold crescent strips rotated around the C-curve, unified crimson
    silk wraps, tucked hanging ribbons, and ring-segmented mahogany octagonal shaft.

Pure Python 3 + Pillow (zero numpy).
Usage:
  python tools/generate_frieren_staff.py
"""

from __future__ import annotations

import sys
from pathlib import Path
from typing import Dict, List, Sequence, Tuple

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

from tools.model3d_kit import Model3DBuilder  # noqa: E402
from tools.pixel_art_kit import PixelCanvas  # noqa: E402

ASSETS_ROOT = ROOT / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic"
TEX_OUT = ASSETS_ROOT / "textures" / "item" / "frieren_staff.png"
MODEL_OUT = ASSETS_ROOT / "models" / "item" / "frieren_staff.json"

TEX_SIZE = 64

# ------------------------------------------------------------------------------
# 1. Curated 20-Color `frieren_relic` Hue-Shifted Palette
# ------------------------------------------------------------------------------
# Mahogany Wood (5 shades)
W0 = (0x21, 0x09, 0x0C, 255)  # Deep mahogany crease
W1 = (0x3D, 0x12, 0x16, 255)  # Shadow mahogany
W2 = (0x5E, 0x1E, 0x20, 255)  # Mid mahogany
W3 = (0x82, 0x31, 0x2C, 255)  # Warm mahogany grain
W4 = (0xA8, 0x4A, 0x3E, 255)  # Specular wood sheen

# Ceremonial Antique Gold (5 shades)
G0 = (0x4A, 0x24, 0x0B, 255)  # Deep rust-bronze crease
G1 = (0x85, 0x4A, 0x15, 255)  # Warm bronze-gold shadow
G2 = (0xC4, 0x83, 0x21, 255)  # Rich forged gold midtone
G3 = (0xEC, 0xC0, 0x46, 255)  # Bright gold highlight
G4 = (0xFF, 0xF2, 0xA8, 255)  # Pale specular gold glint

# Faceted Ruby Gem (6 shades)
R0 = (0x38, 0x05, 0x10, 255)  # Deepest ruby shadow core
R1 = (0x78, 0x0E, 0x20, 255)  # Rich dark crimson pavilion
R2 = (0xC9, 0x1A, 0x36, 255)  # Saturated ruby midtone
R3 = (0xF7, 0x4D, 0x64, 255)  # Bright rose-ruby facet
R4 = (0xFF, 0xC4, 0xCC, 255)  # Crystal pink highlight
R5 = (0xFF, 0xF5, 0xF7, 255)  # Specular star glint

# Crimson Woven Silk Ribbon (4 shades)
C0 = (0x3B, 0x07, 0x11, 255)  # Deep velvet fold shadow
C1 = (0x7D, 0x0D, 0x22, 255)  # Dark crimson cloth
C2 = (0xB5, 0x1B, 0x31, 255)  # Classic crimson silk
C3 = (0xE0, 0x3A, 0x4B, 255)  # Warm crimson highlight

RGBA = Tuple[int, int, int, int]
Rect = Tuple[int, int, int, int]  # (x0, y0, x1, y1) exclusive in 64x64 pixel coords

# ------------------------------------------------------------------------------
# 2. Non-Overlapping 64x64 UV Island Table (every island gets 1px opaque pad)
# ------------------------------------------------------------------------------
ISLANDS: Dict[str, Rect] = {
    # Left column (x = 0..16): Mahogany Shaft & Crimson Silk Ribbons
    "wood_a":        (1, 1, 5, 27),    # 4x26  (padded 0..6, 0..28)
    "wood_b":        (7, 1, 11, 27),   # 4x26  (padded 6..12, 0..28)
    "wood_cap":      (13, 1, 16, 4),   # 3x3   (padded 12..17, 0..5)
    "silk_wrap":     (1, 30, 7, 35),   # 6x5   (padded 0..8, 29..36)  pure crimson diagonal wrap
    "silk_side":     (9, 30, 13, 34),  # 4x4   (padded 8..14, 29..35)
    "ribbon_a":      (1, 38, 4, 54),   # 3x16  (padded 0..5, 37..55)
    "ribbon_a_edge": (6, 38, 7, 54),   # 1x16  (padded 5..8, 37..55)
    "ribbon_b":      (9, 38, 11, 50),  # 2x12  (padded 8..12, 37..51)
    "ribbon_b_edge": (13, 38, 14, 50), # 1x12  (padded 12..15, 37..51)

    # Dedicated neck knot collar (crimson silk + refined bottom gold trim)
    "silk_knot":     (17, 35, 23, 40), # 6x5   (padded 16..24, 34..41)

    # Middle column (x = 18..37, y = 0..24): Forged Gold Crescent, Rings, Collars, Finials
    "gold_arc_face":  (19, 1, 26, 4),   # 7x3  (padded 18..27, 0..5)
    "gold_arc_outer": (19, 6, 26, 9),   # 7x3  (padded 18..27, 5..10)
    "gold_arc_inner": (19, 11, 26, 14), # 7x3  (padded 18..27, 10..15)
    "gold_ring_thin": (19, 16, 25, 18), # 6x2  (padded 18..26, 15..19)
    "gold_collar_med":(19, 20, 26, 23), # 7x3  (padded 18..27, 19..24)
    "gold_arc_cap":   (28, 1, 31, 4),   # 3x3  (padded 27..32, 0..5)
    "gold_fluted":    (28, 6, 32, 11),  # 4x5  (padded 27..33, 5..12)
    "gold_spire":     (28, 13, 31, 18), # 3x5  (padded 27..32, 12..19)
    "gold_prong":     (34, 1, 36, 7),   # 2x6  (padded 33..37, 0..8)
    "gold_crest":     (34, 9, 37, 12),  # 3x3  (padded 33..38, 8..13)

    # Right & Bottom: Dual-Sided Octagonal Ruby Centerpiece + Borderless Gold Bezel
    "ruby_crown_0":    (39, 1, 47, 9),   # 8x8   (padded 38..48, 0..10)
    "ruby_crown_45_s": (49, 1, 57, 9),   # 8x8   (padded 48..58, 0..10)  south (+Z)
    "ruby_crown_45_n": (53, 25, 61, 33), # 8x8   (padded 52..62, 24..34) north (-Z)
    "ruby_body_0":     (39, 11, 51, 23), # 12x12 (padded 38..52, 10..24)
    "ruby_body_45_s":  (25, 35, 37, 47), # 12x12 (padded 24..38, 34..48) south (+Z)
    "ruby_body_45_n":  (39, 35, 51, 47), # 12x12 (padded 38..52, 34..48) north (-Z)
    "ruby_side":       (53, 11, 59, 14), # 6x3   (padded 52..60, 10..15)
    "bezel_edge":      (53, 16, 59, 19), # 6x3   (padded 52..60, 15..20)
    "ruby_bezel_0":    (17, 49, 31, 63), # 14x14 (padded 16..32, 48..64)
    "ruby_bezel_45_s": (33, 49, 47, 63), # 14x14 (padded 32..48, 48..64) south (+Z)
    "ruby_bezel_45_n": (49, 49, 63, 63), # 14x14 (padded 48..64, 48..64) north (-Z)
}


def _assert_no_island_overlaps() -> None:
    """Verify every padded island lies within [0, 64] and never overlaps another island."""
    items = list(ISLANDS.items())
    for i, (na, (ax0, ay0, ax1, ay1)) in enumerate(items):
        pax0, pay0, pax1, pay1 = ax0 - 1, ay0 - 1, ax1 + 1, ay1 + 1
        assert 0 <= pax0 and pay0 >= 0 and pax1 <= TEX_SIZE and pay1 <= TEX_SIZE, (
            f"Padded island '{na}' out of bounds: {(pax0, pay0, pax1, pay1)}"
        )
        for nb, (bx0, by0, bx1, by1) in items[i + 1:]:
            pbx0, pby0, pbx1, pby1 = bx0 - 1, by0 - 1, bx1 + 1, by1 + 1
            if pax0 < pbx1 and pax1 > pbx0 and pay0 < pby1 and pay1 > pby0:
                raise AssertionError(
                    f"Padded island overlap between '{na}' {(pax0, pay0, pax1, pay1)} "
                    f"and '{nb}' {(pbx0, pby0, pbx1, pby1)}"
                )


def _uv_px(x0: float, y0: float, x1: float, y1: float) -> List[float]:
    """Convert 64x64 pixel coords into Minecraft [0..16] UV floats."""
    s = 16.0 / float(TEX_SIZE)
    return [round(x0 * s, 4), round(y0 * s, 4), round(x1 * s, 4), round(y1 * s, 4)]


def uv_island(name: str, inset: float = 0.0) -> List[float]:
    x0, y0, x1, y1 = ISLANDS[name]
    return _uv_px(x0 + inset, y0 + inset, x1 - inset, y1 - inset)


def uv_sub(name: str, fx0: float, fy0: float, fx1: float, fy1: float) -> List[float]:
    """Fractional sub-rect inside an island (0..1 on each axis)."""
    x0, y0, x1, y1 = ISLANDS[name]
    w, h = x1 - x0, y1 - y0
    return _uv_px(x0 + fx0 * w, y0 + fy0 * h, x0 + fx1 * w, y0 + fy1 * h)


def _paint_island_from_grid(canvas: PixelCanvas, name: str, grid: Sequence[str], legend: Dict[str, RGBA]) -> None:
    """Paint an island from an ASCII pixel grid and replicate edge pixels into its 1px padding ring."""
    x0, y0, x1, y1 = ISLANDS[name]
    w, h = x1 - x0, y1 - y0
    assert len(grid) == h, f"Island '{name}' expects height {h}, got {len(grid)}"
    for ry, row in enumerate(grid):
        assert len(row) == w, f"Island '{name}' row {ry} expects width {w}, got {len(row)}"
        for rx, ch in enumerate(row):
            canvas.px(x0 + rx, y0 + ry, legend[ch])
    _pad_island(canvas, name)


def _pad_island(canvas: PixelCanvas, name: str) -> None:
    """Replicate edge pixels 1px outward so UV sampling never bleeds transparency or neighbors."""
    x0, y0, x1, y1 = ISLANDS[name]
    for x in range(x0, x1):
        if y0 - 1 >= 0:
            canvas.px(x, y0 - 1, canvas.get(x, y0))
        if y1 < TEX_SIZE:
            canvas.px(x, y1, canvas.get(x, y1 - 1))
    for y in range(max(0, y0 - 1), min(TEX_SIZE, y1 + 1)):
        cy = min(max(y, y0), y1 - 1)
        if x0 - 1 >= 0:
            canvas.px(x0 - 1, y, canvas.get(x0, cy))
        if x1 < TEX_SIZE:
            canvas.px(x1, y, canvas.get(x1 - 1, cy))


# ------------------------------------------------------------------------------
# 3. Pixel-Art Atlas Painting (64x64)
# ------------------------------------------------------------------------------
def _viewer_coords(rx: int, ry: int, w: int, h: int, rot_mode: str) -> Tuple[float, float]:
    """Map island pixel (rx, ry) into viewer-aligned (vx right, vy up) normalized [-1, 1] space.

    rot_mode:
      - "0"    : 0-deg bars (both north & south view u->right, v->down identically!)
      - "45_s" : +45 deg Z-rotated bar viewed from south (+Z) -> CCW +45 deg in viewer space
      - "45_n" : +45 deg Z-rotated bar viewed from north (-Z) -> CW  -45 deg in viewer space
    """
    cx = (w - 1) * 0.5
    cy = (h - 1) * 0.5
    rad = w * 0.5
    lx = (rx - cx) / rad
    ly = -(ry - cy) / rad  # +Y is up
    if rot_mode == "45_s":
        return ((lx - ly) * 0.7071, (lx + ly) * 0.7071)
    if rot_mode == "45_n":
        return ((lx + ly) * 0.7071, (-lx + ly) * 0.7071)
    return (lx, ly)


def _paint_faceted_ruby(
    canvas: PixelCanvas,
    name: str,
    rot_mode: str,
    is_crown: bool,
) -> None:
    """Paint a crisp, luminous, borderless faceted ruby island (zero dark corner triangles!)."""
    x0, y0, x1, y1 = ISLANDS[name]
    w, h = x1 - x0, y1 - y0

    for ry in range(h):
        for rx in range(w):
            vx, vy = _viewer_coords(rx, ry, w, h, rot_mode)
            r_oct = max(abs(vx), abs(vy), (abs(vx) + abs(vy)) * 0.7071)
            # Directional top-left key light in viewer space
            light = (-0.64 * vx) + (0.77 * vy)

            if is_crown:
                # Raised luminous crystal crown table (R1..R5, never overly dark R0 on front!)
                if r_oct < 0.60:
                    if light > 0.36:
                        col = R5
                    elif light > 0.14:
                        col = R4
                    elif light > -0.22:
                        col = R3
                    else:
                        col = R2
                else:
                    if light > 0.44:
                        col = R4
                    elif light > 0.08:
                        col = R3
                    elif light > -0.34:
                        col = R2
                    else:
                        col = R1
                # Warm internal refraction bounce in lower-right facet
                if (0.14 < vx < 0.58) and (-0.58 < vy < -0.14) and (0.34 < r_oct < 0.72):
                    col = R3
            else:
                # Outer faceted pavilion ring surrounding the crown (borderless rich crimson!)
                if r_oct < 0.68:
                    col = R3 if light > 0.10 else (R2 if light > -0.40 else R1)
                elif r_oct < 0.88:
                    if light > 0.46:
                        col = R4
                    elif light > 0.10:
                        col = R3
                    elif light > -0.28:
                        col = R2
                    elif light > -0.70:
                        col = R1
                    else:
                        col = R0
                else:
                    if light > 0.30:
                        col = R2
                    elif light > -0.32:
                        col = R1
                    else:
                        col = R0
                # Crisp lower-right pavilion ruby fire catchlight
                if (0.28 < vx < 0.72) and (-0.72 < vy < -0.28) and (0.56 < r_oct < 0.85):
                    col = R3

            canvas.px(x0 + rx, y0 + ry, col)

    # Hand-sharpen the signature star catchlight on the 0-deg crown table
    if is_crown and rot_mode == "0":
        canvas.px(x0 + 2, y0 + 2, R5)
        canvas.px(x0 + 3, y0 + 2, R4)
        canvas.px(x0 + 2, y0 + 3, R4)
        canvas.px(x0 + 5, y0 + 5, R3)

    _pad_island(canvas, name)


def _paint_octagonal_bezel(canvas: PixelCanvas, name: str, rot_mode: str) -> None:
    """Paint a seamless, luminous beveled gold octagonal bezel (zero dark seams)."""
    x0, y0, x1, y1 = ISLANDS[name]
    w, h = x1 - x0, y1 - y0

    for ry in range(h):
        for rx in range(w):
            vx, vy = _viewer_coords(rx, ry, w, h, rot_mode)
            r_oct = max(abs(vx), abs(vy), (abs(vx) + abs(vy)) * 0.7071)
            light = (-0.64 * vx) + (0.77 * vy)

            if r_oct < 0.73:
                # Inner recessed bezel seat under ruby body
                col = G1 if light > -0.15 else G0
            elif r_oct < 0.90:
                # Raised golden crown ridge (luminous G1..G4 so bezel pops clearly around ruby)
                if light > 0.48:
                    col = G4
                elif light > 0.06:
                    col = G3
                elif light > -0.40:
                    col = G2
                else:
                    col = G1
            else:
                # Outer chamfered rim of the bezel
                if light > 0.40:
                    col = G3
                elif light > -0.12:
                    col = G2
                else:
                    col = G1

            canvas.px(x0 + rx, y0 + ry, col)

    _pad_island(canvas, name)


def generate_staff_atlas() -> PixelCanvas:
    _assert_no_island_overlaps()
    canvas = PixelCanvas(TEX_SIZE, TEX_SIZE)

    # 1. Mahogany Shaft Grain A (4x26) — Cardinal faces (0 deg)
    wood_leg = {"0": W0, "1": W1, "2": W2, "3": W3, "4": W4}
    wood_a_grid = [
        "1231",
        "1321",
        "1220",
        "1321",
        "2321",
        "1221",
        "1341",
        "1231",
        "0221",
        "1321",
        "1231",
        "1221",
        "2320",
        "1321",
        "1231",
        "1321",
        "1221",
        "0331",
        "1231",
        "1321",
        "2341",
        "1231",
        "1220",
        "1321",
        "1231",
        "1221",
    ]
    _paint_island_from_grid(canvas, "wood_a", wood_a_grid, wood_leg)

    # 2. Mahogany Shaft Grain B (4x26) — Diagonal 45-deg faces (cohesive vertical wood grain)
    wood_b_grid = [
        "1220",
        "1231",
        "1221",
        "0221",
        "1231",
        "1221",
        "1321",
        "1220",
        "1231",
        "1221",
        "0231",
        "1221",
        "1321",
        "1221",
        "1220",
        "1231",
        "1221",
        "1321",
        "0221",
        "1231",
        "1221",
        "1220",
        "1321",
        "1221",
        "0221",
        "1221",
    ]
    _paint_island_from_grid(canvas, "wood_b", wood_b_grid, wood_leg)

    # 3. Wood End-Cap (3x3)
    _paint_island_from_grid(canvas, "wood_cap", ["010", "121", "010"], wood_leg)

    # 4. Crimson Silk Crescent Wrap (6x5) — PURE cohesive diagonal woven crimson cloth (NO yellow stripes!)
    silk_leg = {"0": C0, "1": C1, "2": C2, "3": C3, "g": G2, "G": G3, "d": G1}
    silk_wrap_grid = [
        "232123",
        "123212",
        "212321",
        "121232",
        "112121",
    ]
    _paint_island_from_grid(canvas, "silk_wrap", silk_wrap_grid, silk_leg)

    # 5. Neck Knot Band (6x5) — Woven crimson silk + subtle antique gold woven trim along lower edge
    silk_knot_grid = [
        "232232",
        "123221",
        "212312",
        "121221",
        "dGgGgd",
    ]
    _paint_island_from_grid(canvas, "silk_knot", silk_knot_grid, silk_leg)

    # 6. Crimson Silk Side / Knot Front (4x4) — Soft folded crimson cloth
    silk_side_grid = [
        "2321",
        "1232",
        "2121",
        "1011",
    ]
    _paint_island_from_grid(canvas, "silk_side", silk_side_grid, silk_leg)

    # 7. Hanging Ribbon Tail A (3x16) + Thin Edge (1x16) — Smooth vertical crimson silk drape
    ribbon_a_grid = [
        "110",  # Soft cast shadow tucked directly under neck knot
        "221",
        "321",
        "321",
        "321",
        "221",
        "231",
        "231",
        "321",
        "321",
        "221",
        "221",
        "221",
        "gGd",  # Subtle embroidered gold-thread hem near ribbon tip
        "221",
        "110",  # Crisp crimson tail end
    ]
    _paint_island_from_grid(canvas, "ribbon_a", ribbon_a_grid, silk_leg)

    ribbon_a_edge_grid = ["0", "1", "1", "2", "2", "1", "1", "2", "2", "1", "1", "1", "1", "g", "1", "0"]
    _paint_island_from_grid(canvas, "ribbon_a_edge", ribbon_a_edge_grid, silk_leg)

    # 8. Hanging Ribbon Tail B (2x12) + Thin Edge (1x12) — Shaded crimson drape behind Tail A
    ribbon_b_grid = [
        "10",
        "11",
        "21",
        "21",
        "21",
        "11",
        "21",
        "21",
        "11",
        "gd",
        "11",
        "10",
    ]
    _paint_island_from_grid(canvas, "ribbon_b", ribbon_b_grid, silk_leg)

    ribbon_b_edge_grid = ["0", "1", "1", "1", "1", "1", "1", "1", "1", "d", "1", "0"]
    _paint_island_from_grid(canvas, "ribbon_b_edge", ribbon_b_edge_grid, silk_leg)

    # 9. Forged Gold Crescent Strips (7x3 each) — Smooth hammered ceremonial gold, ZERO checkerboard speckles!
    gold_leg = {"0": G0, "1": G1, "2": G2, "3": G3, "4": G4}

    # Front/back face of crescent: Row 0 = sleek bright outer bevel, Row 1 = forged mid gold, Row 2 = warm inner bevel
    gold_arc_face_grid = [
        "3344333",
        "2232222",
        "1221211",
    ]
    _paint_island_from_grid(canvas, "gold_arc_face", gold_arc_face_grid, gold_leg)

    # Outer spine rim of crescent: smooth gleaming forged gold ridge
    gold_arc_outer_grid = [
        "2333332",
        "3344433",
        "2233222",
    ]
    _paint_island_from_grid(canvas, "gold_arc_outer", gold_arc_outer_grid, gold_leg)

    # Inner rim facing the ruby: warm shaded antique gold inner bevel
    gold_arc_inner_grid = [
        "1222221",
        "1122211",
        "0111110",
    ]
    _paint_island_from_grid(canvas, "gold_arc_inner", gold_arc_inner_grid, gold_leg)

    # Crescent end-cap (3x3)
    _paint_island_from_grid(canvas, "gold_arc_cap", ["232", "221", "110"], gold_leg)

    # 10. Thin Gold Shaft Rings & Collar Bands (6x2) — Chunky 2px beveled gold matching Minecraft blocks
    gold_ring_thin_grid = [
        "334433",
        "122121",
    ]
    _paint_island_from_grid(canvas, "gold_ring_thin", gold_ring_thin_grid, gold_leg)

    # 11. Medium Gold Collars / Neck Flange / Pommel Collar (7x3)
    gold_collar_med_grid = [
        "3344433",
        "2212122",
        "1211121",
    ]
    _paint_island_from_grid(canvas, "gold_collar_med", gold_collar_med_grid, gold_leg)

    # 12. Fluted Gold Pommel Cap & Cradle Stem (4x5)
    gold_fluted_grid = [
        "3432",
        "2321",
        "2321",
        "2321",
        "1210",
    ]
    _paint_island_from_grid(canvas, "gold_fluted", gold_fluted_grid, gold_leg)

    # 13. Tapered Gold Spire / Crescent Tips / Pommel Tip (3x5)
    gold_spire_grid = [
        "343",
        "342",
        "232",
        "231",
        "121",
    ]
    _paint_island_from_grid(canvas, "gold_spire", gold_spire_grid, gold_leg)

    # 14. Turned Antique Bronze-Gold Gem Prongs / Spokes (2x6)
    gold_prong_grid = [
        "10",
        "31",
        "32",
        "32",
        "21",
        "10",
    ]
    _paint_island_from_grid(canvas, "gold_prong", gold_prong_grid, gold_leg)

    # 15. Sculpted Gold Spine Crest Diamond (3x3)
    gold_crest_grid = [
        "342",
        "331",
        "210",
    ]
    _paint_island_from_grid(canvas, "gold_crest", gold_crest_grid, gold_leg)

    # 16. Ruby Side Facet Edge (6x3)
    ruby_leg = {"0": R0, "1": R1, "2": R2, "3": R3, "4": R4, "5": R5}
    ruby_side_grid = [
        "123221",
        "122321",
        "011210",
    ]
    _paint_island_from_grid(canvas, "ruby_side", ruby_side_grid, ruby_leg)

    # 17. Octagonal Bezel Outer Flat Edge (6x3)
    bezel_edge_grid = [
        "334433",
        "221122",
        "121121",
    ]
    _paint_island_from_grid(canvas, "bezel_edge", bezel_edge_grid, gold_leg)

    # 18. Dual-Sided Seamless Slice-Matched Octagonal Ruby & Gold Bezel Islands
    _paint_faceted_ruby(canvas, "ruby_crown_0", rot_mode="0", is_crown=True)
    _paint_faceted_ruby(canvas, "ruby_crown_45_s", rot_mode="45_s", is_crown=True)
    _paint_faceted_ruby(canvas, "ruby_crown_45_n", rot_mode="45_n", is_crown=True)

    _paint_faceted_ruby(canvas, "ruby_body_0", rot_mode="0", is_crown=False)
    _paint_faceted_ruby(canvas, "ruby_body_45_s", rot_mode="45_s", is_crown=False)
    _paint_faceted_ruby(canvas, "ruby_body_45_n", rot_mode="45_n", is_crown=False)

    _paint_octagonal_bezel(canvas, "ruby_bezel_0", rot_mode="0")
    _paint_octagonal_bezel(canvas, "ruby_bezel_45_s", rot_mode="45_s")
    _paint_octagonal_bezel(canvas, "ruby_bezel_45_n", rot_mode="45_n")

    return canvas


# ------------------------------------------------------------------------------
# 4. Exact Original Display Transforms (100% Preserved)
# ------------------------------------------------------------------------------
DISPLAY_TRANSFORMS = {
    "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [0.0, 2.5, 1.2], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand":  {"rotation": [0, 90, 0], "translation": [0.0, 2.5, 1.2], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 18], "translation": [1.2, 2.8, 1.0], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand":  {"rotation": [0, 90, -18], "translation": [1.2, 2.8, 1.0], "scale": [0.68, 0.68, 0.68]},
    "ground":                {"rotation": [0, 0, 0], "translation": [0.0, 5.5, 0.0], "scale": [0.48, 0.48, 0.48]},
    "gui":                   {"rotation": [12, -26, -45], "translation": [0.0, -0.5, 0.0], "scale": [0.56, 0.56, 0.56]},
    "fixed":                 {"rotation": [0, 0, -45], "translation": [-0.35, -0.35, 0.0], "scale": [0.52, 0.52, 0.52]},
    "head":                  {"rotation": [0, 180, 0], "translation": [0.0, 11.0, 6.5], "scale": [0.85, 0.85, 0.85]},
}


# ------------------------------------------------------------------------------
# 5. Vanilla `java_block` 3D Model Builder
# ------------------------------------------------------------------------------
def _add_oct_bar_stack(
    mb: Model3DBuilder,
    prefix: str,
    diameter: float,
    thickness: float,
    cx: float,
    cy: float,
    cz: float,
    island_0: str,
    island_45_s: str,
    island_45_n: str,
    edge_island: str,
    z_step: float = 0.01,
) -> None:
    """Build a true regular octagon prism along Z using 4 intersecting bars (0/90/45/135 deg)
    with EXACT coordinate-matched center UV slices on BOTH south (+Z) and north (-Z) faces."""
    bar_w = round(diameter * 0.41421356, 4)  # D * tan(22.5 deg)
    half_d = diameter * 0.5
    half_w = bar_w * 0.5
    half_t = thickness * 0.5

    f_lo = (1.0 - (bar_w / diameter)) * 0.5
    f_hi = 1.0 - f_lo

    uv_h_0 = uv_sub(island_0, 0.0, f_lo, 1.0, f_hi)
    uv_v_0 = uv_sub(island_0, f_lo, 0.0, f_hi, 1.0)
    uv_h_45s = uv_sub(island_45_s, 0.0, f_lo, 1.0, f_hi)
    uv_v_45s = uv_sub(island_45_s, f_lo, 0.0, f_hi, 1.0)
    uv_h_45n = uv_sub(island_45_n, 0.0, f_lo, 1.0, f_hi)
    uv_v_45n = uv_sub(island_45_n, f_lo, 0.0, f_hi, 1.0)

    uv_edge = uv_island(edge_island)

    # Bar A: 0 deg horizontal (frontmost Z)
    ta = half_t
    mb.add_box(
        f"{prefix}_a",
        [cx - half_d, cy - half_w, cz - ta],
        [cx + half_d, cy + half_w, cz + ta],
        {"north": uv_h_0, "south": uv_h_0, "east": uv_edge, "west": uv_edge, "up": uv_edge, "down": uv_edge},
        face_rotations={"east": 90, "west": 90},
    )

    # Bar B: 0 deg vertical (Z inset by z_step; pixel-identical in overlap square!)
    tb = half_t - z_step
    mb.add_box(
        f"{prefix}_b",
        [cx - half_w, cy - half_d, cz - tb],
        [cx + half_w, cy + half_d, cz + tb],
        {"north": uv_v_0, "south": uv_v_0, "east": uv_edge, "west": uv_edge, "up": uv_edge, "down": uv_edge},
        face_rotations={"east": 90, "west": 90},
    )

    # Bar C: 45 deg horizontal (separate south & north 45-deg islands for dual-sided lighting!)
    tc = half_t - (2.0 * z_step)
    mb.add_box(
        f"{prefix}_c",
        [cx - half_d, cy - half_w, cz - tc],
        [cx + half_d, cy + half_w, cz + tc],
        {"north": uv_h_45n, "south": uv_h_45s, "east": uv_edge, "west": uv_edge, "up": uv_edge, "down": uv_edge},
        rot_axis="z",
        rot_angle=45.0,
        rot_origin=[cx, cy, cz],
        face_rotations={"east": 90, "west": 90},
    )

    # Bar D: 45 deg vertical
    td = half_t - (3.0 * z_step)
    mb.add_box(
        f"{prefix}_d",
        [cx - half_w, cy - half_d, cz - td],
        [cx + half_w, cy + half_d, cz + td],
        {"north": uv_v_45n, "south": uv_v_45s, "east": uv_edge, "west": uv_edge, "up": uv_edge, "down": uv_edge},
        rot_axis="z",
        rot_angle=45.0,
        rot_origin=[cx, cy, cz],
        face_rotations={"east": 90, "west": 90},
    )


def build_staff_model() -> Model3DBuilder:
    mb = Model3DBuilder(
        texture_ref="zoltraak_cinematic:item/frieren_staff",
        texture_size=(TEX_SIZE, TEX_SIZE),
        gui_light="front",
    )
    mb.set_display(DISPLAY_TRANSFORMS)

    # ------------------------------------------------------------------
    # A. Ring-Segmented Mahogany Octagonal Shaft (4 segments -> exact 3.0 px/u!)
    # ------------------------------------------------------------------
    shaft_segments = [
        ("shaft_seg0", -8.60, -2.95, 0.00, 0.66),
        ("shaft_seg1", -2.95,  5.62, 0.00, 1.00),
        ("shaft_seg2",  5.62, 10.82, 0.15, 0.76),
        ("shaft_seg3", 10.82, 14.35, 0.40, 0.82),
    ]
    uv_wcap = uv_island("wood_cap")
    for sname, y0, y1, fy0, fy1 in shaft_segments:
        uv_wa = uv_sub("wood_a", 0.0, fy0, 0.85, fy1)
        uv_wb = uv_sub("wood_b", 0.0, fy0, 0.85, fy1)
        mb.add_box(
            f"{sname}_a",
            [7.48, y0, 7.48],
            [8.52, y1, 8.52],
            {"north": uv_wa, "south": uv_wa, "east": uv_wa, "west": uv_wa, "up": uv_wcap, "down": uv_wcap},
        )
        mb.add_box(
            f"{sname}_b",
            [7.48, y0 + 0.01, 7.48],
            [8.52, y1 - 0.01, 8.52],
            {"north": uv_wb, "south": uv_wb, "east": uv_wb, "west": uv_wb, "up": uv_wcap, "down": uv_wcap},
            rot_axis="y",
            rot_angle=45.0,
            rot_origin=[8.0, (y0 + y1) * 0.5, 8.0],
        )

    # ------------------------------------------------------------------
    # B. Shaft Gold Rings (3 octagonal bands, chunky 2px beveled gold)
    # ------------------------------------------------------------------
    uv_ring_side = uv_sub("gold_ring_thin", 0.0, 0.0, 0.67, 1.0)
    uv_gcap = uv_island("gold_arc_cap")
    for idx, (ry0, ry1) in enumerate([(-3.22, -2.72), (5.38, 5.88), (10.58, 11.08)]):
        mb.add_box(
            f"shaft_ring_{idx}_a",
            [7.38, ry0, 7.38],
            [8.62, ry1, 8.62],
            {"north": uv_ring_side, "south": uv_ring_side, "east": uv_ring_side, "west": uv_ring_side, "up": uv_gcap, "down": uv_gcap},
        )
        mb.add_box(
            f"shaft_ring_{idx}_b",
            [7.38, ry0 + 0.01, 7.38],
            [8.62, ry1 - 0.01, 8.62],
            {"north": uv_ring_side, "south": uv_ring_side, "east": uv_ring_side, "west": uv_ring_side, "up": uv_gcap, "down": uv_gcap},
            rot_axis="y",
            rot_angle=45.0,
            rot_origin=[8.0, (ry0 + ry1) * 0.5, 8.0],
        )

    # ------------------------------------------------------------------
    # C. Pommel Assembly (bottom finial, bounds down to y=-11.40)
    # ------------------------------------------------------------------
    uv_col_med = uv_sub("gold_collar_med", 0.0, 0.0, 0.72, 1.0)
    uv_fluted = uv_island("gold_fluted")
    uv_spire = uv_island("gold_spire")

    mb.add_box(
        "pommel_collar",
        [7.22, -8.80, 7.22],
        [8.78, -8.10, 8.78],
        {"north": uv_col_med, "south": uv_col_med, "east": uv_col_med, "west": uv_col_med, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "pommel_collar_oct",
        [7.22, -8.78, 7.22],
        [8.78, -8.12, 8.78],
        {"north": uv_col_med, "south": uv_col_med, "east": uv_col_med, "west": uv_col_med, "up": uv_gcap, "down": uv_gcap},
        rot_axis="y",
        rot_angle=45.0,
        rot_origin=[8.0, -8.45, 8.0],
    )
    mb.add_box(
        "pommel_cap",
        [7.36, -10.30, 7.36],
        [8.64, -8.80, 8.64],
        {"north": uv_fluted, "south": uv_fluted, "east": uv_fluted, "west": uv_fluted, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "pommel_cap_oct",
        [7.36, -10.28, 7.36],
        [8.64, -8.82, 8.64],
        {"north": uv_fluted, "south": uv_fluted, "east": uv_fluted, "west": uv_fluted, "up": uv_gcap, "down": uv_gcap},
        rot_axis="y",
        rot_angle=45.0,
        rot_origin=[8.0, -9.55, 8.0],
    )
    mb.add_box(
        "pommel_tip",
        [7.64, -11.40, 7.64],
        [8.36, -10.30, 8.36],
        {"north": uv_spire, "south": uv_spire, "east": uv_spire, "west": uv_spire, "up": uv_gcap, "down": uv_gcap},
        rot_axis="y",
        rot_angle=45.0,
        rot_origin=[8.0, -10.85, 8.0],
        face_rotations={"north": 180, "south": 180, "east": 180, "west": 180},
    )

    # ------------------------------------------------------------------
    # D. Neck Collar, Flange & Cradle Stem (y = 13.80 .. 17.10)
    # ------------------------------------------------------------------
    uv_neck_ring = uv_sub("gold_ring_thin", 0.0, 0.0, 0.83, 1.0)
    uv_flange_wide = uv_island("gold_collar_med")
    uv_flange_side = uv_sub("gold_collar_med", 0.0, 0.0, 0.78, 1.0)

    mb.add_box(
        "neck_ring_lower",
        [7.22, 13.80, 7.22],
        [8.78, 14.40, 8.78],
        {"north": uv_neck_ring, "south": uv_neck_ring, "east": uv_neck_ring, "west": uv_neck_ring, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "neck_spool",
        [7.34, 14.40, 7.34],
        [8.66, 15.30, 8.66],
        {"north": uv_fluted, "south": uv_fluted, "east": uv_fluted, "west": uv_fluted, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "neck_flange_a",
        [6.95, 15.25, 7.15],
        [9.05, 16.05, 8.85],
        {"north": uv_flange_wide, "south": uv_flange_wide, "east": uv_flange_side, "west": uv_flange_side, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "neck_flange_b",
        [7.12, 15.28, 7.12],
        [8.88, 16.02, 8.88],
        {"north": uv_flange_side, "south": uv_flange_side, "east": uv_flange_side, "west": uv_flange_side, "up": uv_gcap, "down": uv_gcap},
        rot_axis="y",
        rot_angle=45.0,
        rot_origin=[8.0, 15.65, 8.0],
    )
    mb.add_box(
        "cradle_stem",
        [7.38, 16.00, 7.44],
        [8.62, 17.10, 8.56],
        {"north": uv_fluted, "south": uv_fluted, "east": uv_fluted, "west": uv_fluted, "up": uv_gcap, "down": uv_gcap},
    )

    # ------------------------------------------------------------------
    # E. Continuous Forged Gold Crescent Arch (13 segments + 2 tips)
    # ------------------------------------------------------------------
    uv_af = uv_island("gold_arc_face")
    uv_ao = uv_island("gold_arc_outer")
    uv_ai = uv_island("gold_arc_inner")

    crescent_defs = [
        ("crescent_seg_00", [3.84, 17.93, 7.56], [5.79, 18.71, 8.44], -45.0, [4.82, 18.32, 8.0], "bot"),
        ("crescent_seg_01", [5.20, 16.87, 7.53], [7.35, 17.81, 8.47], -22.5, [6.28, 17.34, 8.0], "bot"),
        ("crescent_seg_02", [6.89, 16.48, 7.47], [9.11, 17.52, 8.53],   0.0, [8.00, 17.00, 8.0], "bot"),
        ("crescent_seg_03", [8.65, 16.82, 7.50], [10.80, 17.86, 8.50], 22.5, [9.72, 17.34, 8.0], "bot"),
        ("crescent_seg_04", [10.11, 17.79, 7.48],[12.21, 18.85, 8.52], 45.0, [11.18, 18.32, 8.0], "bot"),
        ("crescent_seg_05", [11.62, 18.75, 7.49],[12.70, 20.85, 8.51],-22.5, [12.16, 19.78, 8.0], "right"),
        ("crescent_seg_06", [11.93, 20.38, 7.45],[13.07, 22.62, 8.55],  0.0, [12.50, 21.50, 8.0], "right"),
        ("crescent_seg_07", [11.62, 22.15, 7.49],[12.70, 24.25, 8.51], 22.5, [12.16, 23.22, 8.0], "right"),
        ("crescent_seg_08", [10.11, 24.15, 7.48],[12.21, 25.21, 8.52],-45.0, [11.18, 24.68, 8.0], "top"),
        ("crescent_seg_09", [8.65, 25.14, 7.50], [10.80, 26.18, 8.50],-22.5, [9.72, 25.66, 8.0], "top"),
        ("crescent_seg_10", [6.89, 25.48, 7.47], [9.11, 26.52, 8.53],   0.0, [8.00, 26.00, 8.0], "top"),
        ("crescent_seg_11", [5.20, 25.19, 7.53], [7.35, 26.13, 8.47],  22.5, [6.28, 25.66, 8.0], "top"),
        ("crescent_seg_12", [3.84, 24.29, 7.56], [5.79, 25.07, 8.44],  45.0, [4.82, 24.68, 8.0], "top"),
    ]
    for cname, fr, to, ang, orig, zone in crescent_defs:
        if zone == "top":
            fuv = {"north": uv_af, "south": uv_af, "up": uv_ao, "down": uv_ai, "east": uv_gcap, "west": uv_gcap}
            frot = {}
        elif zone == "bot":
            fuv = {"north": uv_af, "south": uv_af, "down": uv_ao, "up": uv_ai, "east": uv_gcap, "west": uv_gcap}
            frot = {"north": 180, "south": 180}
        else:
            fuv = {"north": uv_af, "south": uv_af, "east": uv_ao, "west": uv_ai, "up": uv_gcap, "down": uv_gcap}
            frot = {"north": 270, "south": 90, "east": 90, "west": 90}

        mb.add_box(
            cname,
            fr,
            to,
            fuv,
            rot_axis="z" if abs(ang) > 1e-6 else None,
            rot_angle=ang,
            rot_origin=orig,
            face_rotations=frot,
        )

    mb.add_box(
        "crescent_tip_top",
        [3.96, 23.20, 7.66],
        [4.60, 24.64, 8.34],
        {"north": uv_spire, "south": uv_spire, "east": uv_spire, "west": uv_spire, "up": uv_gcap, "down": uv_gcap},
        rot_axis="z",
        rot_angle=-22.5,
        rot_origin=[4.28, 23.92, 8.0],
        face_rotations={"north": 180, "south": 180, "east": 180, "west": 180},
    )
    mb.add_box(
        "crescent_tip_bot",
        [3.96, 18.36, 7.66],
        [4.60, 19.80, 8.34],
        {"north": uv_spire, "south": uv_spire, "east": uv_spire, "west": uv_spire, "up": uv_gcap, "down": uv_gcap},
        rot_axis="z",
        rot_angle=22.5,
        rot_origin=[4.28, 19.08, 8.0],
    )

    # ------------------------------------------------------------------
    # F. Top Finial Spire, Outer Right Spine Crest & 3 Ruby Support Prongs
    # ------------------------------------------------------------------
    uv_fin_base = uv_sub("gold_ring_thin", 0.0, 0.0, 0.83, 1.0)
    uv_fin_col = uv_sub("gold_collar_med", 0.14, 0.0, 0.86, 1.0)
    mb.add_box(
        "finial_base",
        [7.22, 26.42, 7.48],
        [8.78, 27.05, 8.52],
        {"north": uv_fin_base, "south": uv_fin_base, "east": uv_ring_side, "west": uv_ring_side, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "finial_collar",
        [7.44, 27.05, 7.56],
        [8.56, 27.75, 8.44],
        {"north": uv_fin_col, "south": uv_fin_col, "east": uv_fin_col, "west": uv_fin_col, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "finial_spire_mid",
        [7.62, 27.75, 7.66],
        [8.38, 28.65, 8.34],
        {"north": uv_spire, "south": uv_spire, "east": uv_spire, "west": uv_spire, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "finial_spire_tip",
        [7.78, 28.55, 7.78],
        [8.22, 29.45, 8.22],
        {"north": uv_spire, "south": uv_spire, "east": uv_spire, "west": uv_spire, "up": uv_gcap, "down": uv_gcap},
        rot_axis="y",
        rot_angle=45.0,
        rot_origin=[8.0, 29.0, 8.0],
    )

    uv_crest = uv_island("gold_crest")
    mb.add_box(
        "spine_crest_right",
        [12.96, 21.06, 7.60],
        [13.74, 21.94, 8.40],
        uv_crest,
        rot_axis="z",
        rot_angle=45.0,
        rot_origin=[13.30, 21.50, 8.0],
    )

    uv_prong = uv_island("gold_prong")
    mb.add_box(
        "gem_prong_top",
        [7.72, 23.65, 7.68],
        [8.28, 25.70, 8.32],
        {"north": uv_prong, "south": uv_prong, "east": uv_prong, "west": uv_prong, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "gem_prong_bot",
        [7.72, 17.30, 7.68],
        [8.28, 19.35, 8.32],
        {"north": uv_prong, "south": uv_prong, "east": uv_prong, "west": uv_prong, "up": uv_gcap, "down": uv_gcap},
    )
    mb.add_box(
        "gem_prong_right",
        [10.15, 21.22, 7.68],
        [12.20, 21.78, 8.32],
        {"north": uv_prong, "south": uv_prong, "up": uv_prong, "down": uv_prong, "east": uv_gcap, "west": uv_gcap},
        face_rotations={"north": 90, "south": 90, "up": 90, "down": 90},
    )

    # ------------------------------------------------------------------
    # G. Dual-Sided Seamless Octagonal Ruby Centerpiece + Borderless Gold Bezel
    # ------------------------------------------------------------------
    _add_oct_bar_stack(
        mb,
        prefix="ruby_bezel",
        diameter=4.36,
        thickness=0.92,
        cx=8.0,
        cy=21.5,
        cz=8.0,
        island_0="ruby_bezel_0",
        island_45_s="ruby_bezel_45_s",
        island_45_n="ruby_bezel_45_n",
        edge_island="bezel_edge",
        z_step=0.01,
    )
    _add_oct_bar_stack(
        mb,
        prefix="ruby_body",
        diameter=3.84,
        thickness=1.48,
        cx=8.0,
        cy=21.5,
        cz=8.0,
        island_0="ruby_body_0",
        island_45_s="ruby_body_45_s",
        island_45_n="ruby_body_45_n",
        edge_island="ruby_side",
        z_step=0.01,
    )
    _add_oct_bar_stack(
        mb,
        prefix="ruby_crown",
        diameter=2.62,
        thickness=2.04,
        cx=8.0,
        cy=21.5,
        cz=8.0,
        island_0="ruby_crown_0",
        island_45_s="ruby_crown_45_s",
        island_45_n="ruby_crown_45_n",
        edge_island="ruby_side",
        z_step=0.01,
    )

    # ------------------------------------------------------------------
    # H. Pure Flowing Crimson Silk Crescent Wraps & Tucked Hanging Ribbons
    # ------------------------------------------------------------------
    uv_sw = uv_sub("silk_wrap", 0.0, 0.0, 0.67, 1.0)
    uv_sk = uv_island("silk_knot")
    uv_ss = uv_island("silk_side")

    wrap_defs = [
        ("ribbon_wrap_0", [8.74, 16.60, 7.42], [9.74, 17.78, 8.58],  22.5, [9.24, 17.19, 8.0]),
        ("ribbon_wrap_1", [10.02, 17.19, 7.41],[11.02, 18.37, 8.59], 45.0, [10.52, 17.78, 8.0]),
        ("ribbon_wrap_2", [11.04, 18.14, 7.42],[12.04, 19.32, 8.58], 45.0, [11.54, 18.73, 8.0]),
        ("ribbon_wrap_3", [11.63, 19.46, 7.41],[12.81, 20.46, 8.59],-22.5, [12.22, 19.96, 8.0]),
    ]
    for wname, fr, to, ang, orig in wrap_defs:
        frot = {"north": 90, "south": 90} if wname == "ribbon_wrap_3" else {}
        mb.add_box(
            wname,
            fr,
            to,
            {"north": uv_sw, "south": uv_sw, "east": uv_sw, "west": uv_sw, "up": uv_ss, "down": uv_ss},
            rot_axis="z",
            rot_angle=ang,
            rot_origin=orig,
            face_rotations=frot,
        )

    mb.add_box(
        "ribbon_knot_band",
        [7.14, 14.35, 7.14],
        [8.86, 15.20, 8.86],
        {"north": uv_sk, "south": uv_sk, "east": uv_sk, "west": uv_sk, "up": uv_ss, "down": uv_ss},
    )
    mb.add_box(
        "ribbon_knot_front",
        [7.08, 14.25, 7.08],
        [7.78, 15.05, 7.70],
        uv_ss,
        rot_axis="z",
        rot_angle=22.5,
        rot_origin=[7.40, 14.62, 7.40],
    )

    uv_ra = uv_island("ribbon_a")
    uv_rae = uv_island("ribbon_a_edge")
    uv_rb = uv_island("ribbon_b")
    uv_rbe = uv_island("ribbon_b_edge")

    mb.add_box(
        "ribbon_tail_a1",
        [6.82, 9.25, 7.26],
        [7.54, 14.75, 7.56],
        {"north": uv_ra, "south": uv_ra, "east": uv_rae, "west": uv_rae, "up": uv_ss, "down": uv_ss},
        rot_axis="z",
        rot_angle=-22.5,
        rot_origin=[7.22, 14.65, 7.41],
    )
    mb.add_box(
        "ribbon_tail_b1",
        [7.06, 10.65, 8.36],
        [7.70, 14.65, 8.64],
        {"north": uv_rb, "south": uv_rb, "east": uv_rbe, "west": uv_rbe, "up": uv_ss, "down": uv_ss},
        rot_axis="z",
        rot_angle=-22.5,
        rot_origin=[7.42, 14.55, 8.50],
    )

    return mb


def main() -> int:
    atlas = generate_staff_atlas()
    atlas.save(TEX_OUT)

    model = build_staff_model()
    model.save(MODEL_OUT)

    colors = set()
    for y in range(TEX_SIZE):
        for x in range(TEX_SIZE):
            p = atlas.get(x, y)
            if p[3] > 0:
                colors.add(p)

    print(f"[OK] Saved {TEX_OUT} ({TEX_SIZE}x{TEX_SIZE}, {len(colors)} colors)")
    print(f"[OK] Saved {MODEL_OUT} ({len(model.elements)} cubes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

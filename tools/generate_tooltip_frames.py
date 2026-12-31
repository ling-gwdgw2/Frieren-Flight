# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Procedural Clean-Room 16-Bit Pixel-Art Custom Tooltip Frame Atlas Generator
for Zoltraak: Cinematic Edition.

Generates:
  src/main/resources/assets/zoltraak_cinematic/textures/gui/tooltip_frames.png (128x256 RGBA)

Atlas Layout (5 horizontal 128x32 bands in power-of-two 128x256 sheet, 1 band per mod theme):
  Band 0 (y=0..31):    FRIEREN   — Ordinary Magic & Frieren's Relics (Gold Crescent + Ruby + Cyan)
  Band 1 (y=32..63):   QUAL      — Corrupted Demon & Elder Sage (Obsidian + Bone Horns + Magenta Void)
  Band 2 (y=64..95):   GARGANTUA — Black Hole & Chronos (Brass Astrolabe + Event Horizon + Gold Disk)
  Band 3 (y=96..127):  EXPLOSION — Crimson Demon Magic (Crimson-Gold + Sky Ring + Flame Spire)
  Band 4 (y=128..159): SPIEGEL   — Water-Mirror Demon & First-Class Privilege (Mirror Silver + Amethyst + Gold)

Per-band sprite regions (local to y0 = band * 32):
  - Top Center Crown    : (0, 0)   48x11  (top rail at local y=6; protrudes 6px up, 4px down -> Thai-safe)
  - Bottom Center Finial: (48, 0)  34x10  (bottom rail at local y=3; protrudes 3px up, 6px down)
  - Top-Left Corner     : (0, 16)  11x11  (metallic arm intersection at local (3, 3))
  - Top-Right Corner    : (12, 16) 11x11  (metallic arm intersection at local (7, 3))
  - Bottom-Left Corner  : (24, 16) 11x11  (metallic arm intersection at local (3, 7))
  - Bottom-Right Corner : (36, 16) 11x11  (metallic arm intersection at local (7, 7))
  - Title Divider Gem   : (48, 16) 15x5   (horizontal bar centered at local y=2)
  - Left Side Clasp     : (64, 16) 7x11   (vertical rail strictly at local x=3)
  - Right Side Clasp    : (72, 16) 7x11   (vertical rail strictly at local x=3)

Usage:
  python tools/generate_tooltip_frames.py
"""

from __future__ import annotations

import sys
from pathlib import Path
from typing import Dict, List, Sequence

BASE_DIR = Path(__file__).resolve().parent.parent
if str(BASE_DIR) not in sys.path:
    sys.path.insert(0, str(BASE_DIR))

from tools.pixel_art_kit import PixelCanvas

OUT_PATH = BASE_DIR / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "textures" / "gui" / "tooltip_frames.png"


def _blit_grid(
    atlas: PixelCanvas,
    x0: int,
    y0: int,
    rows: Sequence[str],
    legend: Dict[str, str],
) -> None:
    for ry, row in enumerate(rows):
        for rx, ch in enumerate(row):
            if ch in (".", " "):
                continue
            atlas.px(x0 + rx, y0 + ry, legend[ch])


def _mirror_x(rows: Sequence[str]) -> List[str]:
    return [r[::-1] for r in rows]


def _mirror_y(rows: Sequence[str]) -> List[str]:
    return list(rows)[::-1]


def _build_sym_rows(half_rows: Sequence[str], even_width: bool = True) -> List[str]:
    out = []
    for r in half_rows:
        if even_width:
            out.append(r + r[::-1])
        else:
            out.append(r + r[:-1][::-1])
    return out


# ==============================================================================
# Band 0: FRIEREN — Antique Gold Crescent Moon + Faceted Crimson Ruby + Cyan Glints
# ==============================================================================

FRIEREN_PAL = {
    "K": "#1A1024",
    "D": "#5C2C10",
    "M": "#BA7A1E",
    "L": "#F2C34B",
    "H": "#FFF4B8",
    "c": "#1D5A96",
    "C": "#47C3FF",
    "W": "#EEFFFF",
    "r": "#6E0E24",
    "R": "#E02648",
    "P": "#FF9EB0",
}

FRIEREN_TOP_FULL = [
    ".................KK..........KK.................",
    "................KHLK..KKKK..KLMK................",
    "................KLMK.KPRRRK.KMDK................",
    "...........KK...KHLKKPPRRRrKKLMK...KK...........",
    "....KK....KHLK..KMLKKPRRRRrkKMDK..KLMK....KK....".replace("k", "K"),
    "..KKLMK..KLMKDK.KHLK.KrRRrK.KLMK.KDKMDK..KMDKK..",
    "KKHLLMMKKLLDKMLKLLMDKKHLLMDKKDMLLKMDKLLKKMMLLHKK",
    "KKDMMLLKKMDKKHLLMDKKCCKHHKCCKKDMLKMDKKMDKLLMMDKK",
    "..KKKDDKKK..KMDKDMKKcWKLLKWcKKMDKDMK..KKKDDKKK..",
    ".............KKK.KKK.KKMMKK.KKK.KKK.............",
    ".......................KK.......................",
]

FRIEREN_BOT_HALF = [
    ".............KKKK",
    "....KK......KHLKC",
    "..KKLMK...KKLLKCW",
    "KKHLLMMKKHLLMDKCW",
    "KKDMMMMKKMDMMKKCC",
    "..KKKDDKKK.KMDKcC",
    "............KKKDK",
    ".............KHLK",
    "..............KMK",
    "...............KK",
]

FRIEREN_CORNER_TL = [
    "..KKK......",
    ".KHLKK.....",
    "KHLHLMKKKKK",
    "KLMKDMLLMMK",
    "KKDKDKKKKKK",
    ".KKMK......",
    "..KMK......",
    "..KLK......",
    "..KMK......",
    "..KDK......",
    "..KKK......",
]

FRIEREN_DIV_HALF = [
    "......KK",
    "....KKCW",
    "KKLMKCWC",
    "....KKCC",
    "......KK",
]

FRIEREN_SIDE_L = [
    "..KKK..",
    "..KMK..",
    ".KHLK..",
    "KLcWK..",
    "KMCWK..",
    "KMCCK..",
    "KLcCK..",
    ".KMDK..",
    "..KMK..",
    "..KDK..",
    "..KKK..",
]


# ==============================================================================
# Band 1: QUAL — Obsidian-Violet + Curved Demon Bone Horns & Abyssal Magenta Core
# ==============================================================================

QUAL_PAL = {
    "K": "#0D0514",
    "V": "#08030F",
    "O": "#2E1547",
    "P": "#652E94",
    "p": "#A360D9",
    "b": "#5C4E42",
    "B": "#9C8D78",
    "I": "#DBD0BC",
    "W": "#F7F2E6",
    "m": "#6E103B",
    "M": "#D92B75",
    "H": "#FF94CC",
    "S": "#FFF0FA",
}

QUAL_TOP_HALF = [
    ".............KKK........",
    "............KWWBK.......",
    "...........KWIbK...KKKKK",
    "...........KIBbK..KmMMHS",
    "....KK....KBIbKK.KmMSVVV",
    "..KKOPK...KBIbK..KmMHVVV",
    "KKpPOOPKKKBIbKOPKKmMHVVV",
    "KKOOOOOKKpPBbKOOPKmMMMSV",
    "..KKKOOKKKbBbKKOOKKmMMMH",
    "..........KKK..KKK..KmMm",
    ".....................KKK",
]

QUAL_BOT_HALF = [
    ".............KKKK",
    "....KK......KpPOm",
    "..KKOPK...KKpPKmH",
    "KKpPOOPKKPOOKmHSV",
    "KKOOKOKKKOOK.KmMV",
    "..KK.KKKKKK...KmM",
    "..............KmM",
    "...............Km",
    "...............Km",
    "................K",
]

QUAL_CORNER_TL = [
    "KK.........",
    "KWIK.......",
    ".KIBKKKKKKK",
    ".KbPOPPOOPK",
    "..KPOKKKKKK",
    "..KPK......",
    "..KPK......",
    "..KOK......",
    "..KOK......",
    "..KOK......",
    "..KKK......",
]

QUAL_DIV_HALF = [
    "......KK",
    "....KKMS",
    "KKOPKMVV",
    "....KKMM",
    "......KK",
]

QUAL_SIDE_L = [
    "..KKK..",
    "..KOK..",
    ".KpPK..",
    "KPMHK..",
    "KOMSK..",
    "KOMVK..",
    "KPMHK..",
    ".KOPK..",
    "..KOK..",
    "..KOK..",
    "..KKK..",
]


# ==============================================================================
# Band 2: GARGANTUA — Chronos Brass Astrolabe + Schwarzschild Event Horizon & Disk
# ==============================================================================

GARGANTUA_PAL = {
    "K": "#0A0717",
    "V": "#05030A",
    "d": "#4D250D",
    "B": "#9E5E1B",
    "G": "#E8A838",
    "Y": "#FFE066",
    "W": "#FFFCE0",
    "u": "#261B4D",
    "U": "#4F3B91",
    "L": "#9680E0",
}

GARGANTUA_TOP_HALF = [
    ".....................KKK",
    "...................KKGYY",
    "..................KGYWWV",
    "...........KK....KGYWVVV",
    "....KK....KGLK..KGYWVVVV",
    "..KKBGK..KBGdK.KGGWVVVVV",
    "KKYGGGBKKGBdKGGGYWWYYYYY",
    "KKdBBGGKKdBKKdGGYYWVVVVV",
    "..KKKddKKK..KKdK.KGYWWVV",
    "..................KKGYYY",
    ".....................KUK",
]

GARGANTUA_BOT_HALF = [
    "..............KKK",
    "....KK.......KGYK",
    "..KKBGK...KKGGLWK",
    "KKYGGGBKKYGGdKULW",
    "KKdBBBBKKdBBBKULY",
    "..KKKddKKK.KdKUGK",
    "............KKGYK",
    ".............KGYK",
    "..............KBG",
    "...............KK",
]

GARGANTUA_CORNER_TL = [
    "..KKK......",
    ".KYGK......",
    "KYLGGBKKKKK",
    "KGBKdGGGBBK",
    "KKdKdKKKKKK",
    ".KKBK......",
    "..KGK......",
    "..KBK......",
    "..KGK......",
    "..KdK......",
    "..KKK......",
]

GARGANTUA_DIV_HALF = [
    "......KK",
    "....KKYW",
    "KKBGKYVV",
    "....KKYG",
    "......KK",
]

GARGANTUA_SIDE_L = [
    "..KKK..",
    "..KBK..",
    ".KYGK..",
    "KGUWK..",
    "KBGYK..",
    "KBUWK..",
    "KGGYK..",
    ".KBGK..",
    "..KBK..",
    "..KdK..",
    "..KKK..",
]


# ==============================================================================
# Band 3: EXPLOSION — Forged Crimson-Gold & Ruby Sky-Ring Flame Crown
# ==============================================================================

EXPLOSION_PAL = {
    "K": "#17050B",
    "d": "#5C1422",
    "R": "#A82032",
    "F": "#E85B26",
    "G": "#FFB03B",
    "W": "#FFF5C7",
    "b": "#693210",
    "B": "#C97C1E",
    "L": "#F7C94E",
}

EXPLOSION_TOP_HALF = [
    "......................KW",
    ".....................KGW",
    "....................KFGW",
    "...........KK....KKKRFGW",
    "....KK....KGLK..KGRFKGGW",
    "..KKBLF..KBLbK..KFGWKGFW",
    "KKLBBFFKKBBbKFGFKRFGKGWW",
    "KKbRRBBKKbRKKRFFKRRGKGWW",
    "..KKKddKKK..KddKKdRFKFGW",
    ".................KKdKRFG",
    "......................KK",
]

EXPLOSION_BOT_HALF = [
    "..............KKK",
    "....KK.......KRFK",
    "..KKBLF...KKBLFGW",
    "KKLBBFFKKLBBbRFGW",
    "KKbRRRRKKbRRbKRFG",
    "..KKKddKKK.KbKRFK",
    "............KKFGK",
    ".............KRFK",
    "..............KFK",
    "...............KK",
]

EXPLOSION_CORNER_TL = [
    "..KKK......",
    ".KGLK......",
    "KGFBBLKKKKK",
    "KBRKbRFFRRK",
    "KKdKbKKKKKK",
    ".KKBK......",
    "..KFK......",
    "..KRK......",
    "..KBK......",
    "..KdK......",
    "..KKK......",
]

EXPLOSION_DIV_HALF = [
    "......KK",
    "....KKGW",
    "KKBFKFGW",
    "....KKFG",
    "......KK",
]

EXPLOSION_SIDE_L = [
    "..KKK..",
    "..KRK..",
    ".KGLK..",
    "KBFWK..",
    "KRFGK..",
    "KBFWK..",
    "KRFGK..",
    ".KBRK..",
    "..KRK..",
    "..KdK..",
    "..KKK..",
]

# ==============================================================================
# Band 4: SPIEGEL — Water-Mirror Silver + Faceted Amethyst Prism + Antique Gold
# ==============================================================================

SPIEGEL_PAL = {
    "K": "#140D26",  # deep mirror-violet ink outline
    "s": "#4A5C7A",  # cool mirror silver shadow
    "S": "#8AA4C7",  # liquid mirror silver mid
    "L": "#CDE2F7",  # bright mirror silver highlight
    "W": "#F5FAFF",  # diamond white specular
    "a": "#3F1A6E",  # deep amethyst shadow
    "A": "#7C3CC7",  # royal amethyst
    "P": "#BD7CFF",  # bright lavender prism
    "c": "#44C2F2",  # water-mirror cyan
    "C": "#A8F2FF",  # bright cyan spark
    "g": "#7A4314",  # antique gold shadow
    "G": "#E0A634",  # ceremonial gold mid
    "Y": "#FFF09C",  # gold highlight
}

# 24 chars half -> 48 chars symmetric (top rail at local y=6)
SPIEGEL_TOP_HALF = [
    "......................KK",
    "....................KKPW",
    "............KK.....KPaCW",
    "..........KKLSK...KPaCCW",
    "....KK...KLSssKK.KPaPCCW",
    "..KKLSK.KLSSaPaKKKGYCCWW",
    "KKWLSSKKLSSaAPPKGGYGCWCW",
    "KKsSLLKKsSsaPPaKKgGGcCCW",
    "..KKKsKKK.KaaAaKKKsScCCC",
    "...........KKKK.KKKsaPPC",
    "....................KKPK",
]

# 17 chars half -> 34 chars symmetric (bottom rail at local y=3)
SPIEGEL_BOT_HALF = [
    ".............KKKK",
    "....KK......KLSKa",
    "..KKLSK...KKLLKPC",
    "KKWLSSSKKWLSSsKWC",
    "KKsSSLLKKsSSKKcCW",
    "..KKKsKKK.KsKPaCC",
    "...........KKKAPC",
    ".............KGWY",
    "..............KPP",
    "...............KK",
]

# 11x11 Top-Left Corner (metallic arm intersection at local (3,3))
SPIEGEL_CORNER_TL = [
    "..KKKKKK...",
    ".KWLSSsKK..",
    "KWLPaaLSKK.",
    "KLSaCGaSSKK",
    "KSsaGaaKKKK",
    "KKssKKK....",
    ".KLSK......",
    "..KSK......",
    "..KsK......",
    "..KKK......",
    "...........",
]

# 8 chars half (odd mirror -> 15 chars)
SPIEGEL_DIV_HALF = [
    "......KK",
    "....KKPW",
    "KKSLKPCW",
    "....KKaC",
    "......KK",
]

# 7x11 Left Side Clasp (vertical rail strictly at local x=3)
SPIEGEL_SIDE_L = [
    "..KKK..",
    "..KSK..",
    ".KWLK..",
    "KSPCK..",
    "KAPWK..",
    "KSPCK..",
    "KAGLK..",
    ".KsSK..",
    "..KSK..",
    "..KsK..",
    "..KKK..",
]


def _build_gargantua_top() -> List[str]:
    rows = _build_sym_rows(GARGANTUA_TOP_HALF, True)
    r_list = [list(r) for r in rows]
    for x in range(17, 25):
        r_list[6][x] = "W"
    for x in range(25, 31):
        r_list[6][x] = "Y"
    r_list[5][18] = "Y"
    r_list[7][29] = "Y"
    return ["".join(r) for r in r_list]


BANDS = [
    (0, "FRIEREN", FRIEREN_PAL, FRIEREN_TOP_FULL, _build_sym_rows(FRIEREN_BOT_HALF, True), FRIEREN_CORNER_TL, _build_sym_rows(FRIEREN_DIV_HALF, False), FRIEREN_SIDE_L),
    (1, "QUAL", QUAL_PAL, _build_sym_rows(QUAL_TOP_HALF, True), _build_sym_rows(QUAL_BOT_HALF, True), QUAL_CORNER_TL, _build_sym_rows(QUAL_DIV_HALF, False), QUAL_SIDE_L),
    (2, "GARGANTUA", GARGANTUA_PAL, _build_gargantua_top(), _build_sym_rows(GARGANTUA_BOT_HALF, True), GARGANTUA_CORNER_TL, _build_sym_rows(GARGANTUA_DIV_HALF, False), GARGANTUA_SIDE_L),
    (3, "EXPLOSION", EXPLOSION_PAL, _build_sym_rows(EXPLOSION_TOP_HALF, True), _build_sym_rows(EXPLOSION_BOT_HALF, True), EXPLOSION_CORNER_TL, _build_sym_rows(EXPLOSION_DIV_HALF, False), EXPLOSION_SIDE_L),
    (4, "SPIEGEL", SPIEGEL_PAL, _build_sym_rows(SPIEGEL_TOP_HALF, True), _build_sym_rows(SPIEGEL_BOT_HALF, True), SPIEGEL_CORNER_TL, _build_sym_rows(SPIEGEL_DIV_HALF, False), SPIEGEL_SIDE_L),
]


def generate_atlas() -> PixelCanvas:
    atlas = PixelCanvas(128, 256)
    for band, name, pal, top, bot, tl, div, side_l in BANDS:
        y0 = band * 32
        assert len(top) == 11 and all(len(r) == 48 for r in top), f"Invalid top crown dims for {name}"
        assert len(bot) == 10 and all(len(r) == 34 for r in bot), f"Invalid bottom finial dims for {name}"
        assert len(tl) == 11 and all(len(r) == 11 for r in tl), f"Invalid corner dims for {name}"
        assert len(div) == 5 and all(len(r) == 15 for r in div), f"Invalid divider dims for {name}"
        assert len(side_l) == 11 and all(len(r) == 7 for r in side_l), f"Invalid side clasp dims for {name}"

        _blit_grid(atlas, 0, y0, top, pal)
        _blit_grid(atlas, 48, y0, bot, pal)
        tr = _mirror_x(tl)
        bl = _mirror_y(tl)
        br = _mirror_y(tr)
        _blit_grid(atlas, 0, y0 + 16, tl, pal)
        _blit_grid(atlas, 12, y0 + 16, tr, pal)
        _blit_grid(atlas, 24, y0 + 16, bl, pal)
        _blit_grid(atlas, 36, y0 + 16, br, pal)
        _blit_grid(atlas, 48, y0 + 16, div, pal)
        _blit_grid(atlas, 64, y0 + 16, side_l, pal)
        _blit_grid(atlas, 72, y0 + 16, _mirror_x(side_l), pal)

    atlas.binarize_alpha(128)
    px = atlas.img.load()
    for y in range(256):
        for x in range(128):
            if px[x, y][3] == 0:
                px[x, y] = (0, 0, 0, 0)
    return atlas


def main() -> int:
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    atlas = generate_atlas()
    atlas.save(OUT_PATH)
    px = atlas.img.load()
    colors = set()
    semi = 0
    for y in range(256):
        for x in range(128):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            if a < 255:
                semi += 1
            colors.add((r, g, b))
    print(f"[PASS] {OUT_PATH.relative_to(BASE_DIR)} (128x256, colors={len(colors)}, semiAlpha={semi})")
    return 1 if semi > 0 else 0


if __name__ == "__main__":
    raise SystemExit(main())

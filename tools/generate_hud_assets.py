# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Clean-Room 16-Bit Pixel-Art HUD Atlas & Flight Mob Effect Generator
for Zoltraak: Cinematic Edition.

Generates:
  1. src/main/resources/assets/zoltraak_cinematic/textures/gui/zoltraak_hud.png (256x256 RGBA)
     - Qual Boss Health Bar (228x28 curved bone-horn & obsidian-violet frame, 192x8 fills for
       Delayed Damage Trail / Phase 1-2 / Phase 3 / seamless 32px-tiling Phase 4 Void Plasma,
       192x10 rim threshold diamond pips at 20%/40%/75%, 3 swappable 12x9 Demon-Eye crown jewels,
       and a 64x11 dynamic-width obsidian Phase Pill badge)
     - Flight Magic Status Bar HUD (176x26 connected Frieren feathered wings + antique gold
       medallion + standalone 14x6 Frieren crescent-ruby top clasp overlay + airy 12px navy-glass
       telemetry tray, 132x6 cyan/amber/crimson mana fills, 132x6 quarter-tick glass overlay,
       3 swappable 14x13 wing emblem states, and 5 crisp 7x7 telemetry mini-icons)
  2. src/main/resources/assets/zoltraak_cinematic/textures/mob_effect/flight.png (32x32 RGBA)
     - Authentic 32x32 16-bit Frieren angelic feathered wings + golden crescent-ruby sigil +
       glowing levitation halo ring (13 hue-shifted colors, binary alpha, 0 orphans)

Usage:
  python tools/generate_hud_assets.py
"""

from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Dict, List, Sequence

REPO_ROOT = Path(__file__).resolve().parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from tools.pixel_art_kit import PixelCanvas, inspect_texture

HUD_ATLAS_OUT = (
    REPO_ROOT
    / "src"
    / "main"
    / "resources"
    / "assets"
    / "zoltraak_cinematic"
    / "textures"
    / "gui"
    / "zoltraak_hud.png"
)

SPIEGEL_HUD_OUT = (
    REPO_ROOT
    / "src"
    / "main"
    / "resources"
    / "assets"
    / "zoltraak_cinematic"
    / "textures"
    / "gui"
    / "spiegel_hud.png"
)

FLIGHT_EFFECT_OUT = (
    REPO_ROOT
    / "src"
    / "main"
    / "resources"
    / "assets"
    / "zoltraak_cinematic"
    / "textures"
    / "mob_effect"
    / "flight.png"
)


def _blit_grid(c: PixelCanvas, x0: int, y0: int, rows: Sequence[str], legend: Dict[str, str]) -> None:
    for ry, row in enumerate(rows):
        for rx, ch in enumerate(row):
            if ch in (".", " "):
                continue
            c.px(x0 + rx, y0 + ry, legend[ch])


def _mirror_x(rows: Sequence[str]) -> List[str]:
    return [r[::-1] for r in rows]


def _sym_rows(half: Sequence[str], even: bool = True) -> List[str]:
    return [r + (r[::-1] if even else r[:-1][::-1]) for r in half]


# ==============================================================================
# 1. QUAL BOSS HEALTH BAR (228x28 Frame + 192x8 Fills + Rim Pips + Demon Eyes)
# ==============================================================================

QUAL_PAL = {
    "K": "#0A0312",  # abyssal ink outline
    "V": "#080310",  # pitch-black void trough / pupil
    "o": "#1A0A2E",  # recessed obsidian shadow
    "O": "#341654",  # dark obsidian armor
    "P": "#682E9C",  # royal obsidian purple
    "p": "#AC68E6",  # lit obsidian bevel
    "L": "#DEC0FF",  # lavender top-left glint
    "b": "#594A3E",  # bone horn shadow
    "B": "#9E8D78",  # weathered Qual bone
    "I": "#DFD4BE",  # lit bone ivory
    "W": "#FCF7EC",  # bone specular tip
    "g": "#5E2F10",  # antique bronze shadow
    "G": "#BD7D22",  # antique bronze mid
    "Y": "#F5CC58",  # gold highlight
    "m": "#660E38",  # deep crimson-magenta
    "M": "#D62472",  # Qual blazing magenta
    "H": "#FF8CC9",  # electric orchid highlight
    "S": "#FFF4FA",  # white-magenta spark
    "a": "#4A148C",  # amethyst dark
    "A": "#8E3BE0",  # amethyst mid
    "E": "#D496FF",  # amethyst bright
}

# Left Horn Endcap (24x28) — Inner fill starts flush at x=18 (y=11..18 = 8px tall)
QUAL_LEFT_CAP = [
    "....KKK.................",
    "...KWWBK................",
    "..KWIbK.................",
    ".KWIbK..................",
    ".KIBbK..................",
    "KBIbK...................",
    "KBIbK.....KKKKKK........",
    "KBIbKK..KKLpPPPOKKKKKKKK",
    "KbIBbKKKpPPPOOOOPPPPpPPP",
    ".KbIBbKpPOmMMmOPOOOOOOOO",
    "..KbBbKPOmMHSMmOPGGGGGGG",
    "...KKKPOOmMHVMmOPOVVVVVV",
    "....KKOOOmMMMMmOOGVVVVVV",
    ".....KOOOmMHSMmOOGVVVVVV",
    ".....KOOOmMMMMmOOGVVVVVV",
    "....KKpPOmMHSMmOOGVVVVVV",
    "...KWIbPOOmMMmOOOGVVVVVV",
    "..KIBbKPOOmMMmOOOGVVVVVV",
    "..KbBbKKpPOOOOOOPOVVVVVV",
    "...KKK..KKOPPPOPOGGGGGGg",
    "..........KKKKKPOOOOOOOO",
    "...............KKKKKKKKK",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
]

# Top-Center Qual Horned Demon-Eye Crest (44x13, symmetric 22+22) at x=92..135, y=0..12
QUAL_TOP_CROWN_HALF = [
    "...........KK.........",
    "..........KWWK........",
    ".........KWIbK....KKKK",
    "........KIBbK...KKpPPA",
    "...KK...KBIbK..KpPOaAE",
    ".KKpPK..KBIbKKKpPOaAEV",
    "KLpPOOKKKBIbKPPPOaAESV",
    "KKOOOOOKKpPBbPOOOaAEVV",
    ".KKpPPPKKKbBbKPPPaAESV",
    "..KGGGGKKKbGKKGGGKaAEV",
    "GGGGGGGGGGGYGGGGGGKaAK",
    "VVVVVVVVVVVVVVVVVVKKaK",
    "......................",
]

# Bottom Center Obsidian Fang Clasp (30x9, symmetric 15+15) at x=99..128, y=19..27
QUAL_BOT_CLASP_HALF = [
    "GGGGGGGGGGYGMHK",
    "OOOOOOKpPOKmHSm",
    "KKKKKKKPOOKmMVM",
    "......KOOOKmMMM",
    ".......KOPKmMMm",
    "........KKKmMmK",
    "..........KmMK.",
    "...........KK..",
    "...............",
]

# Swappable Center Demon-Eye Jewels (12x9, symmetric 6+6) placed at x=108..119, y=3..11
QUAL_EYE_P12 = _sym_rows([
    "..KKKK",
    ".KaAAE",
    "KaAEEV",
    "KaAESV",
    "KaAEVV",
    "KaAESV",
    ".KaAEV",
    "..KaAK",
    "...KKK",
], True)

QUAL_EYE_P3 = _sym_rows([
    "..KKKK",
    ".KmMMH",
    "KmMHHV",
    "KmMHSV",
    "KmMHVV",
    "KmMHSV",
    ".KmMHV",
    "..KmMK",
    "...KKK",
], True)

QUAL_EYE_P4 = _sym_rows([
    "..KKKK",
    ".KMHHS",
    "KMHSSV",
    "KHSSWV",
    "KHSSWV",
    "KMHSSV",
    ".KMHSV",
    "..KMHK",
    "...KKK",
], True)


def _draw_qual_boss_bar_into_atlas(atlas: PixelCanvas) -> None:
    # 1. Main 228x28 Ornate Horned Frame at (0, 0)
    for x in range(18, 210):
        atlas.px(x, 7, QUAL_PAL["K"])
        atlas.px(x, 8, QUAL_PAL["p"] if (x % 8 in (0, 1)) else QUAL_PAL["P"])
        atlas.px(x, 9, QUAL_PAL["O"])
        atlas.px(x, 10, QUAL_PAL["Y"] if (x % 16 == 0) else QUAL_PAL["G"])
        atlas.px(x, 11, QUAL_PAL["o"])
        for y in range(12, 18):
            atlas.px(x, y, QUAL_PAL["V"])
        atlas.px(x, 18, QUAL_PAL["o"])
        atlas.px(x, 19, QUAL_PAL["g"] if (x % 16 != 0) else QUAL_PAL["G"])
        atlas.px(x, 20, QUAL_PAL["O"])
        atlas.px(x, 21, QUAL_PAL["K"])

    _blit_grid(atlas, 0, 0, QUAL_LEFT_CAP, QUAL_PAL)
    _blit_grid(atlas, 204, 0, _mirror_x(QUAL_LEFT_CAP), QUAL_PAL)
    _blit_grid(atlas, 92, 0, _sym_rows(QUAL_TOP_CROWN_HALF, True), QUAL_PAL)
    _blit_grid(atlas, 99, 19, _sym_rows(QUAL_BOT_CLASP_HALF, True), QUAL_PAL)

    # 2. Health Fill Strips (192x8 at y=32, 42, 52; 224x8 seamless 32px-periodic strip at y=62)
    def paint_fill(y0: int, width: int, rows_ramp: Sequence[str], facet_hi: str, facet_lo: str) -> None:
        for x in range(width):
            for dy in range(8):
                col = rows_ramp[dy]
                diag = (x + dy * 2) % 16
                if dy in (1, 2) and diag in (0, 1):
                    col = facet_hi
                elif dy in (5, 6) and diag in (8, 9):
                    col = facet_lo
                atlas.px(x, y0 + dy, col)

    # y=32: Delayed White-Rose Damage Trail Ghost Fill
    paint_fill(
        32, 192,
        ["#FFFFFF", "#FFF2FA", "#FFD9EE", "#F5B0D6", "#DF88BA", "#C2669B", "#994576", "#6E2B54"],
        "#FFFFFF", "#CC72A5",
    )
    # y=42: Phase 1-2 Qual Crimson-Magenta Fill
    paint_fill(
        42, 192,
        ["#FFB5E0", "#F25CA5", "#D62472", "#BD1B62", "#9E1552", "#7D0F42", "#5C0B32", "#3B0621"],
        "#FFE0F2", "#851147",
    )
    # y=52: Phase 3 Empowered Electric Orchid-Crimson Fill
    paint_fill(
        52, 192,
        ["#FFF2FA", "#FF91CE", "#FA3B8F", "#E32277", "#C21763", "#96104E", "#6B0B39", "#450625"],
        "#FFFFFF", "#A31254",
    )
    # y=62: Phase 4 Overdrive Void-Core Jagged Zoltraak Plasma (224x8, exact 32px periodic cycle)
    bolt_y = [
        4, 4, 3, 2, 2, 3, 4, 5,
        5, 4, 3, 2, 1, 2, 3, 4,
        5, 6, 5, 4, 3, 3, 2, 3,
        4, 5, 4, 3, 2, 3, 4, 5,
    ]
    branch_y = [
        -1, -1, -1, -1, 5, 6, -1, -1,
        -1, -1, -1, -1, -1, 5, 5, -1,
        -1, -1, -1, 2, 1, -1, -1, -1,
        -1, -1, 6, 6, -1, -1, -1, -1,
    ]
    for x in range(224):
        cy = bolt_y[x % 32]
        by_b = branch_y[x % 32]
        for dy in range(8):
            if dy == 0:
                col = "#FFF2FA" if (x % 4 != 0) else "#FF8CC9"
            elif dy == 7:
                col = "#7D0F42" if (x % 4 != 0) else "#450625"
            elif dy == cy:
                col = "#FFFFFF" if (x % 2 == 0) else "#FFD1EC"
            elif abs(dy - cy) == 1:
                col = "#FA3B8F" if ((x + dy) % 2 == 0) else "#C21763"
            elif by_b >= 0 and dy == by_b:
                col = "#FF8CC9"
            else:
                col = "#140524" if ((x + dy * 3) % 4 == 0) else "#090212"
            atlas.px(x, 62 + dy, col)

    # 3. Overlay Rim Phase Threshold Pips (192x10) at (0, 74) — 20% / 40% / 75%
    notches = [
        (round(192 * 0.20), "#FFF2B2", "#F5CC58", "#D62472"),
        (round(192 * 0.40), "#E8C8FF", "#AC68E6", "#582485"),
        (round(192 * 0.75), "#F5D98E", "#BD7D22", "#5E2F10"),
    ]
    for nx, c_hi, c_mid, c_lo in notches:
        atlas.px(nx - 1, 74, QUAL_PAL["K"])
        atlas.px(nx, 74, c_hi)
        atlas.px(nx + 1, 74, QUAL_PAL["K"])
        atlas.px(nx, 75, c_mid)
        atlas.px(nx, 76, QUAL_PAL["K"])
        atlas.px(nx, 74 + 7, QUAL_PAL["K"])
        atlas.px(nx, 74 + 8, c_lo)
        atlas.px(nx - 1, 74 + 9, QUAL_PAL["K"])
        atlas.px(nx, 74 + 9, c_mid)
        atlas.px(nx + 1, 74 + 9, QUAL_PAL["K"])

    # 4. Swappable Demon-Eye Crown Jewels (12x9) at y=74, x=192 / 208 / 224
    _blit_grid(atlas, 192, 74, QUAL_EYE_P12, QUAL_PAL)
    _blit_grid(atlas, 208, 74, QUAL_EYE_P3, QUAL_PAL)
    _blit_grid(atlas, 224, 74, QUAL_EYE_P4, QUAL_PAL)

    # 5. Dynamic-Width Obsidian Phase Pill Badge Frame (64x11) at (0, 88)
    for x in range(64):
        for y in range(11):
            if x in (0, 63) and y in (0, 10):
                continue
            if y == 0 or y == 10 or x == 0 or x == 63:
                atlas.px(x, 88 + y, QUAL_PAL["K"])
            elif y == 1 or x == 1:
                atlas.px(x, 88 + y, QUAL_PAL["p"] if y == 1 else QUAL_PAL["P"])
            elif y == 9 or x == 62:
                atlas.px(x, 88 + y, QUAL_PAL["O"])
            else:
                atlas.px(x, 88 + y, QUAL_PAL["V"])
    for sx, sy in ((2, 2), (61, 2), (2, 8), (61, 8)):
        atlas.px(sx, 88 + sy, QUAL_PAL["G"])


# ==============================================================================
# 2. FLIGHT MAGIC STATUS BAR HUD (176x26 Connected Winged Frieren Panel)
# ==============================================================================

FRIEREN_PAL = {
    "K": "#100D22",  # twilight indigo ink outline
    "V": "#0A0F24",  # deep sky-void panel background
    "n": "#131C3D",  # midnight glass top
    "N": "#1E2E61",  # glass inner rim
    "d": "#572A0E",  # antique gold shadow
    "G": "#BF7F1F",  # antique gold mid
    "Y": "#F5C64C",  # bright gold highlight
    "H": "#FFF5BD",  # specular gold
    "s": "#4A6180",  # silver feather shadow
    "S": "#8CA8C9",  # silver feather mid
    "L": "#D2E6FA",  # silver feather bright
    "W": "#F7FCFF",  # pure white feather tip
    "c": "#16387A",  # deep arcane blue
    "C": "#2A7AE0",  # vibrant azure
    "B": "#54CCFF",  # glowing arcane cyan
    "A": "#BDF7FF",  # bright ice-cyan
    "a": "#6E320E",  # amber shadow
    "O": "#EB8F22",  # amber mid
    "Q": "#FFE26A",  # amber bright
    "r": "#660E24",  # ruby / critical shadow
    "R": "#E0284F",  # ruby / critical crimson
    "P": "#FFA8BC",  # ruby / critical highlight
}

FLIGHT_LEFT_WING_MEDALLION = [
    "...................KKKKKK.........",
    "....KK...........KKHYGGGYKK.......",
    "..KKWWK........KKHYdVVVVdGYKKKKKKK",
    ".KWWLLSK......KHYdVVnnnnVVdGYHGGYY",
    "KWWLLSSSK....KHYdVnnnnnnnnVdGGVVVV",
    ".KLLSSSSsKK.KGYdVnnnnnnnnnnVdGVVVV",
    "..KSSssssGGKKYdVnnnnnnnnnnnnVGVVVV",
    ".KKWWLLSSYGYGYdVnnnnnnnnnnnnVGVVVV",
    "KWWLLSSssGGdGYdVnnnnnnnnnnnnVGVVVV",
    ".KLLSSSssGGdGYdVnnnnnnnnnnnnVGVVVV",
    "..KSSsssKKGdGYdVnnnnnnnnnnnnVGGGGG",
    "...KKWWLSsKGdGdVnnnnnnnnnnnnVGNNNN",
    "..KWWLLSSsKGdGdVnnnnnnnnnnnnVGnnnn",
    "...KLLSSssKGdGdVnnnnnnnnnnnnVGnnnn",
    "....KSSssK.KGdGVnnnnnnnnnnnnVGnnnn",
    ".....KKKK..KGdGVnnnnnnnnnnnnVGnnnn",
    "...........KGdGVnnnnnnnnnnnnVGnnnn",
    "...........KGdGVnnnnnnnnnnnnVGnnnn",
    "............KGdVnnnnnnnnnnVdVGnnnn",
    "............KGdVVnnnnnnnnVdGVGnnnn",
    ".............KGdVVnnnnnnVdGGVGnnnn",
    "..............KGYdVVVVVVdGGdVGnnnn",
    "...............KKGYYGGGYGdGGVGNNNN",
    ".................KKdGGGGdKKdGGGGGd",
    "...................KKKKKK..KKKKKKK",
    "..................................",
]

FLIGHT_RIGHT_WING_CAP = [
    "..................",
    "...........KK.....",
    "KKKKKKK...KWWKK...",
    "YGGHYdGK.KSLLWWK..",
    "VVVVdGGYKSSSLLWWK.",
    "VVVVdGYGKKsSSSSLLK",
    "VVVVdGYGGGYssssSSK",
    "VVVVdGYGYGSSLLWWKK",
    "VVVVdGYGGssSSLLWWK",
    "VVVVdGYGGssSSSLLK.",
    "GGGGdGYGKKsssSSK..",
    "NNNNdGYGK.KsSLWWK.",
    "nnnnNdGGK.KsSSLLWK",
    "nnnnNdGGK.KssSSLLK",
    "nnnnNdGGK..KssSSK.",
    "nnnnNdGGK...KKKK..",
    "nnnnNdGGK.........",
    "nnnnNdGGK.........",
    "nnnnNdGGK.........",
    "nnnnNdGGK.........",
    "nnnnNdGGK.........",
    "nnnnNdGGK.........",
    "NNNNdGGK..........",
    "GGGGdGGK..........",
    "KKKKKKKK..........",
    "..................",
]

FRIEREN_TOP_CREST = [
    "....KKKKKK....",
    "..KKHPRRHYKK..",
    ".KHdPRRRRdHYK.",
    "KGYdKRRRRKdGYK",
    ".KKGGKrrKGGKK.",
    "....KKKKKK....",
]

WING_EMBLEM_ACTIVE = [
    ".WW........WW.",
    "WAAW..YY..WAAW",
    "WAAAW.RR.WAAAW",
    ".BAAAWWWAAAAB.",
    "..BBAAWWAAAB..",
    "..CCBBAAABCC..",
    "...cCCBBCCc...",
    ".....cBBc.....",
    ".....cCCc.....",
    "..cCCBBBBCCc..",
    ".CBBAAAAAAABC.",
    "..cCCWWWWCCc..",
    "....cccccc....",
]

WING_EMBLEM_STANDBY = [
    ".LL........LL.",
    "LSSL..GG..LSSL",
    "LSSSL.rr.LSSSL",
    ".sSSSLLLLSSSs.",
    "..ssSSLLSSss..",
    "..ccssSSsscc..",
    "...cccSSccc...",
    ".....cSSc.....",
    ".....cCCc.....",
    "..cccSSSSccc..",
    ".cSSLLLLLLSSc.",
    "..cccSSSSccc..",
    "....cccccc....",
]

WING_EMBLEM_WARN = [
    ".QQ........QQ.",
    "QOOQ..HH..QOOQ",
    "QOOOQ.PP.QOOOQ",
    ".ROOOQQQQOOOR.",
    "..RROOQQOORR..",
    "..rRROOOORRr..",
    "...rrROORrr...",
    ".....rOOr.....",
    ".....rRRr.....",
    "..rRROOOORRr..",
    ".ROOQQQQQQOOR.",
    "..rRRPPPPRRr..",
    "....rrrrrr....",
]

ICON_MANA_CYAN = [
    "...K...",
    "..KAK..",
    ".KAWBK.",
    ".KBBBK.",
    ".KBCBK.",
    "..KCK..",
    "...K...",
]
ICON_MANA_AMBER = [
    "...K...",
    "..KQK..",
    ".KQOQK.",
    ".KOOOK.",
    ".KOaOK.",
    "..KaK..",
    "...K...",
]
ICON_MANA_RED = [
    "...K...",
    "..KPK..",
    ".KPRPK.",
    ".KRRRK.",
    ".KRrRK.",
    "..KrK..",
    "...K...",
]
ICON_ALTITUDE = [
    "...K...",
    "..KHK..",
    ".KHYHK.",
    "KGYKYGK",
    ".KKYKK.",
    "..KGK..",
    "..KKK..",
]
ICON_SPEED = [
    "....KK.",
    "..KKWLK",
    ".KWLSSK",
    "KWLSSK.",
    ".KKSSK.",
    "..KssK.",
    "...KK..",
]


def _draw_flight_hud_into_atlas(atlas: PixelCanvas) -> None:
    y_base = 112
    for x in range(30, 162):
        atlas.px(x, y_base + 2, FRIEREN_PAL["K"])
        atlas.px(x, y_base + 3, FRIEREN_PAL["H"] if (x % 16 == 0) else (FRIEREN_PAL["Y"] if x < 95 else FRIEREN_PAL["G"]))
        atlas.px(x, y_base + 4, FRIEREN_PAL["n"])
        for dy in range(5, 9):
            atlas.px(x, y_base + dy, FRIEREN_PAL["V"])
        atlas.px(x, y_base + 9, FRIEREN_PAL["n"])
        atlas.px(x, y_base + 10, FRIEREN_PAL["Y"] if (x % 12 == 0) else FRIEREN_PAL["G"])
        atlas.px(x, y_base + 11, FRIEREN_PAL["N"])
        for dy in range(12, 22):
            atlas.px(x, y_base + dy, FRIEREN_PAL["V"] if dy >= 18 else FRIEREN_PAL["n"])
        atlas.px(x, y_base + 22, FRIEREN_PAL["N"])
        atlas.px(x, y_base + 23, FRIEREN_PAL["G"] if (x % 16 == 0) else FRIEREN_PAL["d"])
        atlas.px(x, y_base + 24, FRIEREN_PAL["K"])

    _blit_grid(atlas, 0, y_base, FLIGHT_LEFT_WING_MEDALLION, FRIEREN_PAL)
    _blit_grid(atlas, 158, y_base, FLIGHT_RIGHT_WING_CAP, FRIEREN_PAL)

    # Mana Bar Fill Strips (132x6 each) at y=146, 154, 162
    def paint_mana_fill(y0: int, ramp: Sequence[str], sheen: str, shadow: str) -> None:
        for x in range(132):
            for dy in range(6):
                col = ramp[dy]
                diag = (x - dy * 2) % 12
                if dy == 1 and diag in (0, 1):
                    col = sheen
                elif dy == 4 and diag in (5, 6):
                    col = shadow
                atlas.px(x, y0 + dy, col)

    paint_mana_fill(
        146,
        ["#EEFFFF", "#A8F5FF", "#54CCFF", "#2C8CE6", "#1F5FB8", "#123478"],
        "#FFFFFF", "#184C9E",
    )
    paint_mana_fill(
        154,
        ["#FFF9CC", "#FFE26A", "#FFB536", "#E8861E", "#B55510", "#6B2B08"],
        "#FFFFFF", "#9E460C",
    )
    paint_mana_fill(
        162,
        ["#FFF0F5", "#FFA8BC", "#FF4F72", "#DC244A", "#A31434", "#5C0A1E"],
        "#FFFFFF", "#870F2B",
    )

    # Quarter-Tick Glass Sheen Overlay (132x6) at y=172
    for frac in (0.25, 0.50, 0.75):
        tx = round(132 * frac)
        atlas.px(tx, 172, FRIEREN_PAL["Y"])
        atlas.px(tx, 173, FRIEREN_PAL["K"])
        atlas.px(tx, 176, FRIEREN_PAL["K"])
        atlas.px(tx, 177, FRIEREN_PAL["d"])

    # Wing Medallion States (14x13 each) at y=192, x=0 / 20 / 40
    _blit_grid(atlas, 0, 192, WING_EMBLEM_ACTIVE, FRIEREN_PAL)
    _blit_grid(atlas, 20, 192, WING_EMBLEM_STANDBY, FRIEREN_PAL)
    _blit_grid(atlas, 40, 192, WING_EMBLEM_WARN, FRIEREN_PAL)

    # Telemetry Mini-Icons (7x7 each) at y=192, x=64, 72, 80, 90, 98
    _blit_grid(atlas, 64, 192, ICON_MANA_CYAN, FRIEREN_PAL)
    _blit_grid(atlas, 72, 192, ICON_MANA_AMBER, FRIEREN_PAL)
    _blit_grid(atlas, 80, 192, ICON_MANA_RED, FRIEREN_PAL)
    _blit_grid(atlas, 90, 192, ICON_ALTITUDE, FRIEREN_PAL)
    _blit_grid(atlas, 98, 192, ICON_SPEED, FRIEREN_PAL)

    # Standalone Frieren Crescent-Ruby Top Clasp Overlay (14x6) at (112, 192)
    # Drawn AFTER mana fill & quarter-ticks so it is never sliced by the mana bar.
    _blit_grid(atlas, 112, 192, FRIEREN_TOP_CREST, FRIEREN_PAL)


# ==============================================================================
# 3. REMASTERED 32x32 16-BIT mob_effect/flight.png
# ==============================================================================

def generate_mob_effect_flight() -> PixelCanvas:
    c = PixelCanvas(32, 32)
    pal = {
        "K": "#0E183B",
        "d": "#183375",
        "C": "#276FD4",
        "B": "#52C5FF",
        "A": "#B8F6FF",
        "W": "#FFFFFF",
        "g": "#6E3310",
        "G": "#C78322",
        "Y": "#F7CC52",
        "H": "#FFF6BD",
        "r": "#7A102B",
        "R": "#E62954",
        "P": "#FF9EB5",
    }
    half = [
        "................",
        "................",
        "....KKK.........",
        "...KWWWK........",
        "..KWWAAWK.......",
        ".KWWAAABWK......",
        ".KWAAABBBWK..KK.",
        "..KAAABBBBWKKHYK",
        ".KKWAAABBBBWKYgK",
        "KWWAAABBBBBWKPRR",
        "KWAAABBBBBCCKRRR",
        ".KAAABBBBCCCKGRR",
        "..KBBBBBCCCBKYGr",
        ".KKWABBBCCCBKHYG",
        "KWAAABBBCCCBBKgY",
        ".KAAABBBCCCdBKKK",
        "..KBBBBBCCddBBWK",
        "...KKCBBCCddBAWK",
        "....KCCCdddCBBWK",
        ".....KCCdddCKAWK",
        "......KKddCK.KAA",
        "........KKK..KWW",
        ".............KAA",
        ".....KKKK...KKBB",
        "...KKCBBBKKKCBAA",
        "..KCBAWWAAABAAWW",
        "..KCBAAWWWWWWWWW",
        "...KCCBBAAAAAAAA",
        "....KKCCCBBBBBBB",
        "......KKKKCCCCCC",
        "..........KKKKKK",
        "................",
    ]
    _blit_grid(c, 0, 0, _sym_rows(half, even=True), pal)

    # Top-left directional ruby shading + crisp 5-pixel 4-point arcane sparkles
    c.px(18, 9, pal["R"])
    c.px(18, 10, pal["r"])
    c.px(17, 11, pal["r"])
    for sx, sy, core, arm in ((28, 3, pal["W"], pal["A"]), (3, 21, pal["H"], pal["Y"])):
        c.px(sx, sy, core)
        c.px(sx - 1, sy, arm)
        c.px(sx + 1, sy, arm)
        c.px(sx, sy - 1, arm)
        c.px(sx, sy + 1, arm)

    c.binarize_alpha(128)
    c.clean_orphans()
    return c


# ==============================================================================
# 4. SPIEGEL WATER-MIRROR BOSS BAR ATLAS (256x128 RGBA — Frieren Echo & Spiegel Core)
# ==============================================================================

SPIEGEL_HUD_PAL = {
    "K": "#0D081C",  # deep abyssal mirror-ink outline
    "V": "#0B0718",  # recessed dark mirror trough
    "o": "#1C1236",  # inner obsidian-violet bezel
    "s": "#4A5C7A",  # cool mirror silver shadow
    "S": "#86A0C4",  # mirror silver mid
    "L": "#CCE2F7",  # bright mirror silver highlight
    "W": "#F5FAFF",  # pure prism specular white
    "a": "#3F1A6E",  # deep amethyst
    "A": "#7C3CC7",  # royal amethyst
    "P": "#BD7CFF",  # bright lavender prism
    "c": "#2682BD",  # water-mirror cyan shadow
    "C": "#6BE4FF",  # water-mirror cyan glow
    "g": "#663610",  # antique gold shadow
    "G": "#CE9228",  # antique gold mid
    "Y": "#FCE47C",  # sunlit gold highlight
    "r": "#8A1940",  # exposed rose-crimson shadow
    "R": "#F04678",  # exposed rose-crimson bright
}

# Left Faceted Mirror-Crystal Wing Endcap (24x28) — inner fill starts flush at x=18 (y=11..18)
SPIEGEL_LEFT_CAP = [
    "........................",
    "......KKK...............",
    ".....KWWLK..............",
    "....KWLPPK..............",
    "...KWLPAAK..............",
    "..KWLPAAaK..............",
    ".KWLPaAAaK..KKKKKK......",
    "KWLSSaPPaKKKLLSSsKKKKKKK",
    "KsLLSSPPaKKLSSssSSLLSSLL",
    ".KsLSSPPaKLsSaAAaSssssss",
    "..KssSPaKLSaAPWWPaSGGGGG",
    "...KKKSSKSSaAPCCPaSoVVVV",
    "....KKSSKSSaACWWCaSoVVVV",
    ".....KSSKSSaAPCCPaSoVVVV",
    ".....KSSKSSaAPPPPaSoVVVV",
    "....KKssKSSaAAAAaaSoVVVV",
    "...KKsSSKLsSaAAaaSSoVVVV",
    "..KssLSSKLsSSaaSSsSoVVVV",
    ".KsSLSSaKKsSSssSSsSoVVVV",
    "KWsSLaaaKKKgGGGGGGgggggg",
    ".KWLaAAaK..KssssssSSSSSS",
    "..KWaAAK....KKKKKKKKKKKK",
    "...KWaAK................",
    "....KWK.................",
    ".....K..................",
    "........................",
    "........................",
    "........................",
]

# Center Top Mirror-Crown Housing (half=22 -> 44x12 placed at x=92, y=0)
SPIEGEL_TOP_CROWN_HALF = [
    "...................KKK",
    ".................KKWWL",
    "...............KKWLPPP",
    ".............KKWLPPAAA",
    ".........KKKKLSSaAAKKK",
    ".......KKLSSsSsaAKKKKK",
    ".....KKLSSssSsaAKKoooo",
    "KKKKKLSSsGGYsaaAKoVVVV",
    "LSSsLSSsGYGGSaaAKoVVVV",
    "ssSsSssGggGGSSaAKoVVVV",
    "GGGGGGggggGGSSaaKoVVVV",
    "oooooooGGGGGSSaaKoVVVV",
]

# Center Bottom Mirror-Lotus Clasp (half=15 -> 30x9 placed at x=99, y=19)
SPIEGEL_BOT_CLASP_HALF = [
    "ggggggGGGGGYYGG",
    "ssSSSSssGGGGgGG",
    "KKKKKKsSSaAAgGK",
    ".....KKsSaPPaGK",
    ".......KsaPPPKK",
    "........KsaPCK.",
    ".........KKCWK.",
    "...........KWK.",
    "............KK.",
]

# 4 Swappable 12x9 Central Crystal Crown Gems (placed at y=94, x=192, 208, 224, 240)
SPIEGEL_GEM_SEALED = _sym_rows([
    "..KKKK",
    ".KaAAP",
    "KaAPPW",
    "KaAPCW",
    "KaAPCW",
    "KaAPPW",
    ".KaAPP",
    "..KaAK",
    "...KKK",
], True)

SPIEGEL_GEM_BLINDSPOT = _sym_rows([
    "..KKKK",
    ".KcCCW",
    "KcCWWW",
    "KcCWCC",
    "KcCWWW",
    "KcCWWC",
    ".KcCCW",
    "..KcCK",
    "...KKK",
], True)

SPIEGEL_GEM_HEIGHT = _sym_rows([
    "..KKKK",
    ".KGYYW",
    "KGYPWW",
    "KGPPYW",
    "KGPPYW",
    "KGYPWW",
    ".KGYYW",
    "..KGGK",
    "...KKK",
], True)

SPIEGEL_GEM_EXPOSED = _sym_rows([
    "..KKKK",
    ".KrRRY",
    "KrRYWW",
    "KrRWWY",
    "KrRWWY",
    "KrRYWW",
    ".KrRRY",
    "..KrRK",
    "...KKK",
], True)


def generate_spiegel_hud_atlas() -> PixelCanvas:
    assert all(len(r) == 24 for r in SPIEGEL_LEFT_CAP), "SPIEGEL_LEFT_CAP must be 24px wide"
    assert all(len(r) == 22 for r in SPIEGEL_TOP_CROWN_HALF), "SPIEGEL_TOP_CROWN_HALF must be 22px wide"
    assert all(len(r) == 15 for r in SPIEGEL_BOT_CLASP_HALF), "SPIEGEL_BOT_CLASP_HALF must be 15px wide"

    atlas = PixelCanvas(256, 128)

    # 1. Main 228x28 Water-Mirror Silver-Amethyst-Gold Frame at (0, 0)
    for x in range(18, 210):
        atlas.px(x, 7, SPIEGEL_HUD_PAL["K"])
        atlas.px(x, 8, SPIEGEL_HUD_PAL["L"] if (x % 8 in (0, 1)) else SPIEGEL_HUD_PAL["S"])
        atlas.px(x, 9, SPIEGEL_HUD_PAL["s"])
        atlas.px(x, 10, SPIEGEL_HUD_PAL["Y"] if (x % 16 == 0) else SPIEGEL_HUD_PAL["G"])
        atlas.px(x, 11, SPIEGEL_HUD_PAL["o"])
        for y in range(12, 18):
            atlas.px(x, y, SPIEGEL_HUD_PAL["V"])
        atlas.px(x, 18, SPIEGEL_HUD_PAL["o"])
        atlas.px(x, 19, SPIEGEL_HUD_PAL["g"] if (x % 16 != 0) else SPIEGEL_HUD_PAL["G"])
        atlas.px(x, 20, SPIEGEL_HUD_PAL["s"])
        atlas.px(x, 21, SPIEGEL_HUD_PAL["K"])

    _blit_grid(atlas, 0, 0, SPIEGEL_LEFT_CAP, SPIEGEL_HUD_PAL)
    _blit_grid(atlas, 204, 0, _mirror_x(SPIEGEL_LEFT_CAP), SPIEGEL_HUD_PAL)
    _blit_grid(atlas, 92, 0, _sym_rows(SPIEGEL_TOP_CROWN_HALF, True), SPIEGEL_HUD_PAL)
    _blit_grid(atlas, 99, 19, _sym_rows(SPIEGEL_BOT_CLASP_HALF, True), SPIEGEL_HUD_PAL)

    # 2. Health Fill Strips (192x8 or 224x8 seamless 32px-periodic scrolling)
    def paint_fill(y0: int, width: int, rows_ramp: Sequence[str], facet_hi: str, facet_lo: str) -> None:
        for x in range(width):
            for dy in range(8):
                col = rows_ramp[dy]
                diag = (x + dy * 2) % 16
                if dy in (1, 2) and diag in (0, 1):
                    col = facet_hi
                elif dy in (5, 6) and diag in (8, 9):
                    col = facet_lo
                atlas.px(x, y0 + dy, col)

    # y=32: Delayed Silver-White Damage Trail
    paint_fill(
        32, 192,
        ["#FFFFFF", "#EFF8FF", "#D5EBFA", "#B4D2EB", "#8FAFD1", "#6D8BB3", "#4E688F", "#344869"],
        "#FFFFFF", "#7B98BD",
    )
    # y=42: Phase I / Shielded Cool Amethyst-Silver Mirror Fill
    paint_fill(
        42, 192,
        ["#F0E0FF", "#CFA6FA", "#A16BE8", "#8349CE", "#6B35B2", "#51238E", "#3B186B", "#260E4A"],
        "#FAF5FF", "#5E2B9E",
    )
    # y=52: Phase II Prismatic Water-Ripple Cyan-Amethyst Fill
    paint_fill(
        52, 192,
        ["#F2FFFF", "#A4EEFF", "#6BD2FA", "#6F94F2", "#7E5EE0", "#613BB8", "#46268C", "#2D165E"],
        "#FFFFFF", "#5330A3",
    )
    # y=62: Phase III / Height of Magic Animated Violet-Gold Wave (224x8, 32px periodic)
    for x in range(224):
        wave_y = int(round(3.5 + 1.8 * math.sin(2.0 * math.pi * (x % 32) / 32.0)))
        for dy in range(8):
            if dy == 0:
                col = "#FFF8CC" if (x % 4 != 0) else "#F5CC58"
            elif dy == 7:
                col = "#3B156E" if (x % 4 != 0) else "#1F0A3D"
            elif dy == wave_y:
                col = "#FFFBE0" if (x % 2 == 0) else "#FCE078"
            elif abs(dy - wave_y) == 1:
                col = "#C878FF" if ((x + dy) % 2 == 0) else "#8C42E6"
            else:
                col = "#4E1D94" if ((x + dy * 2) % 4 == 0) else "#2C0E59"
            atlas.px(x, 62 + dy, col)

    # y=72: Core Exposed Shattered Rose-Gold Vulnerable Fill
    paint_fill(
        72, 192,
        ["#FFF2DC", "#FFD09C", "#FF8FA6", "#F04A7A", "#CC2E5E", "#9E1C46", "#731133", "#4A0A21"],
        "#FFF8E8", "#B32452",
    )
    # y=82: Blindspot Active Animated Icy-Cyan Silver Refraction Flash (224x8, 32px periodic)
    for x in range(224):
        diag_band = (x * 2) % 32
        for dy in range(8):
            d = abs(((x + dy * 3) % 32) - 16)
            if dy == 0:
                col = "#FFFFFF"
            elif dy == 7:
                col = "#1D5E8F"
            elif d <= 2:
                col = "#F5FFFF"
            elif d <= 5:
                col = "#9CEEFF"
            elif diag_band < 8:
                col = "#59C9F7"
            else:
                col = "#3694D6" if (dy < 4) else "#256FA8"
            atlas.px(x, 82 + dy, col)

    # 3. Echo Phase Threshold Rim Pips (192x10 at y=94) — 25% & 60%
    for nx, c_hi, c_mid, c_lo in [
        (round(192 * 0.25), "#FFF4B2", "#F5CC58", "#8C42E6"),
        (round(192 * 0.60), "#E0F8FF", "#6BE4FF", "#4A5C7A"),
    ]:
        atlas.px(nx - 1, 94, SPIEGEL_HUD_PAL["K"])
        atlas.px(nx, 94, c_hi)
        atlas.px(nx + 1, 94, SPIEGEL_HUD_PAL["K"])
        atlas.px(nx, 95, c_mid)
        atlas.px(nx, 96, SPIEGEL_HUD_PAL["K"])
        atlas.px(nx, 94 + 7, SPIEGEL_HUD_PAL["K"])
        atlas.px(nx, 94 + 8, c_lo)
        atlas.px(nx - 1, 94 + 9, SPIEGEL_HUD_PAL["K"])
        atlas.px(nx, 94 + 9, c_mid)
        atlas.px(nx + 1, 94 + 9, SPIEGEL_HUD_PAL["K"])

    # 4. 4 Swappable 12x9 Crystal Crown Gems at y=94 (x=192, 208, 224, 240)
    _blit_grid(atlas, 192, 94, SPIEGEL_GEM_SEALED, SPIEGEL_HUD_PAL)
    _blit_grid(atlas, 208, 94, SPIEGEL_GEM_BLINDSPOT, SPIEGEL_HUD_PAL)
    _blit_grid(atlas, 224, 94, SPIEGEL_GEM_HEIGHT, SPIEGEL_HUD_PAL)
    _blit_grid(atlas, 240, 94, SPIEGEL_GEM_EXPOSED, SPIEGEL_HUD_PAL)

    # 5. Dynamic-Width Amethyst-Silver Status Pill Badge (84x11 at x=0, y=108)
    for x in range(84):
        for y in range(11):
            if x in (0, 83) and y in (0, 10):
                continue
            if y == 0 or y == 10 or x == 0 or x == 83:
                atlas.px(x, 108 + y, SPIEGEL_HUD_PAL["K"])
            elif y == 1 or x == 1:
                atlas.px(x, 108 + y, SPIEGEL_HUD_PAL["L"] if (x < 42) else SPIEGEL_HUD_PAL["S"])
            elif y == 9 or x == 82:
                atlas.px(x, 108 + y, SPIEGEL_HUD_PAL["s"])
            elif y == 2 or y == 8:
                atlas.px(x, 108 + y, SPIEGEL_HUD_PAL["a"])
            else:
                atlas.px(x, 108 + y, SPIEGEL_HUD_PAL["o"] if (y < 5) else SPIEGEL_HUD_PAL["V"])

    atlas.binarize_alpha(128)
    px = atlas.img.load()
    for y in range(128):
        for x in range(256):
            if px[x, y][3] == 0:
                px[x, y] = (0, 0, 0, 0)
    return atlas


def main() -> int:
    assert all(len(r) == 24 for r in QUAL_LEFT_CAP), "QUAL_LEFT_CAP rows must all be 24 chars"
    assert all(len(r) == 22 for r in QUAL_TOP_CROWN_HALF), "QUAL_TOP_CROWN_HALF rows must all be 22 chars"
    assert all(len(r) == 34 for r in FLIGHT_LEFT_WING_MEDALLION), "FLIGHT_LEFT_WING_MEDALLION rows must all be 34 chars"
    atlas = PixelCanvas(256, 256)
    _draw_qual_boss_bar_into_atlas(atlas)
    _draw_flight_hud_into_atlas(atlas)
    atlas.binarize_alpha(128)
    px = atlas.img.load()
    for y in range(256):
        for x in range(256):
            if px[x, y][3] == 0:
                px[x, y] = (0, 0, 0, 0)

    HUD_ATLAS_OUT.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(HUD_ATLAS_OUT)

    spiegel_atlas = generate_spiegel_hud_atlas()
    SPIEGEL_HUD_OUT.parent.mkdir(parents=True, exist_ok=True)
    spiegel_atlas.save(SPIEGEL_HUD_OUT)

    mob_flight = generate_mob_effect_flight()
    FLIGHT_EFFECT_OUT.parent.mkdir(parents=True, exist_ok=True)
    mob_flight.save(FLIGHT_EFFECT_OUT)

    rep_m = inspect_texture(FLIGHT_EFFECT_OUT, category="mob_effect")
    cols = set()
    semi = 0
    for y in range(256):
        for x in range(256):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            if a < 255:
                semi += 1
            cols.add((r, g, b))

    spx = spiegel_atlas.img.load()
    scols = set()
    ssemi = 0
    for y in range(128):
        for x in range(256):
            r, g, b, a = spx[x, y]
            if a == 0:
                continue
            if a < 255:
                ssemi += 1
            scols.add((r, g, b))

    print(f"[PASS] {HUD_ATLAS_OUT.relative_to(REPO_ROOT)} (256x256, colors={len(cols)}, semiA={semi})")
    print(f"[PASS] {SPIEGEL_HUD_OUT.relative_to(REPO_ROOT)} (256x128, colors={len(scols)}, semiA={ssemi})")
    print(
        f"[{rep_m['status']}] {FLIGHT_EFFECT_OUT.relative_to(REPO_ROOT)} "
        f"({rep_m['width']}x{rep_m['height']}, colors={rep_m['colors']}, "
        f"semiA={rep_m['semi_transparent_pixels']}, orphans={rep_m['orphan_pixels']})"
    )
    return 0 if (semi == 0 and ssemi == 0 and rep_m["status"] == "PASS") else 1


if __name__ == "__main__":
    raise SystemExit(main())

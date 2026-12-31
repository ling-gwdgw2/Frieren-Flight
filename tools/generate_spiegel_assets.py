# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Clean-Room Spiegel Phase C Procedural Asset Studio for Zoltraak: Cinematic Edition
(NeoForge 1.21.1 & Forge 1.20.1, MC 26.4 Data-Driven Ready).

Generates:
  1. GeckoLib 4 Spiegel Core Crystal:
       - assets/zoltraak_cinematic/geo/entity/spiegel_core.geo.json
       - assets/zoltraak_cinematic/animations/entity/spiegel_core.animation.json
       - assets/zoltraak_cinematic/textures/entity/spiegel_core.png (256x256 RGBA)
       - assets/zoltraak_cinematic/textures/entity/spiegel_core_glowmask.png (256x256 RGBA, strict 0 outside)
  2. Bespoke 3D Spiegel Mirror Pedestal (3 States via tools/model3d_kit.py):
       - assets/zoltraak_cinematic/models/block/spiegel_pedestal.json (state=0 SEALED)
       - assets/zoltraak_cinematic/models/block/spiegel_pedestal_active.json (state=1 ACTIVE)
       - assets/zoltraak_cinematic/models/block/spiegel_pedestal_dormant.json (state=2 DORMANT)
       - assets/zoltraak_cinematic/textures/block/spiegel_pedestal.png (64x64 4x4 UV atlas)
  3. Anime-Faithful Frieren Echo 64x64 Slim Minecraft Skin:
       - assets/zoltraak_cinematic/textures/entity/frieren_echo.png (64x64 RGBA, Alex slim UV)
  4. Studio 32x32 16-Bit RPG Item Sprites:
       - assets/zoltraak_cinematic/textures/item/spiegel_shard.png (32x32, binary alpha, <=22 colors)
       - assets/zoltraak_cinematic/textures/item/first_class_privilege.png (32x32, binary alpha, <=24 colors)

Usage:
  python tools/generate_spiegel_assets.py
"""

from __future__ import annotations

import json
import math
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence, Tuple

from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from tools.model3d_kit import Model3DBuilder, validate_model
from tools.pixel_art_kit import PixelCanvas, inspect_texture

RES = REPO_ROOT / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic"

SPIEGEL_GEO_PATH = RES / "geo" / "entity" / "spiegel_core.geo.json"
SPIEGEL_ANIM_PATH = RES / "animations" / "entity" / "spiegel_core.animation.json"
SPIEGEL_TEX_PATH = RES / "textures" / "entity" / "spiegel_core.png"
SPIEGEL_GLOW_PATH = RES / "textures" / "entity" / "spiegel_core_glowmask.png"

PEDESTAL_SEALED_JSON = RES / "models" / "block" / "spiegel_pedestal.json"
PEDESTAL_ACTIVE_JSON = RES / "models" / "block" / "spiegel_pedestal_active.json"
PEDESTAL_DORMANT_JSON = RES / "models" / "block" / "spiegel_pedestal_dormant.json"
PEDESTAL_TEX_PATH = RES / "textures" / "block" / "spiegel_pedestal.png"

FRIEREN_ECHO_SKIN_PATH = RES / "textures" / "entity" / "frieren_echo.png"
SHARD_TEX_PATH = RES / "textures" / "item" / "spiegel_shard.png"
PRIVILEGE_TEX_PATH = RES / "textures" / "item" / "first_class_privilege.png"

ATLAS_W = 256
ATLAS_H = 256


def _rgba(hex_str: str, a: int = 255) -> Tuple[int, int, int, int]:
    h = hex_str.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# Official Water-Mirror / Spiegel 16-Bit Hue-Shifted Ramps
AMETHYST = [_rgba("#1B0C30"), _rgba("#3F1A6E"), _rgba("#7435B8"), _rgba("#AF68F0"), _rgba("#E5C4FF"), _rgba("#FBF5FF")]
SILVER = [_rgba("#1E2636"), _rgba("#465873"), _rgba("#8098B8"), _rgba("#C2D8ED"), _rgba("#F0F8FF")]
GOLD = [_rgba("#4A220E"), _rgba("#8C4B16"), _rgba("#D49428"), _rgba("#F7CE56"), _rgba("#FFF6BD")]
CYAN_MIRROR = [_rgba("#10324E"), _rgba("#1E6FA6"), _rgba("#4AC2F2"), _rgba("#A4EEFF"), _rgba("#F0FFFF")]
SLATE = [_rgba("#181B24"), _rgba("#2E3444"), _rgba("#4B556B"), _rgba("#75839E"), _rgba("#A9B8CF")]


# ==============================================================================
# 1. GECKOLIB 4 SPIEGEL CORE CRYSTAL (Geo + Animations + 256x256 Atlas + Glowmask)
# ==============================================================================

CORE_BONES: List[Dict[str, Any]] = [
    {"name": "root", "pivot": [0, 0, 0]},
    {"name": "core_anchor", "parent": "root", "pivot": [0, 18, 0]},
    {"name": "crystal_body", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "inner_eye", "parent": "crystal_body", "pivot": [0, 18, 0]},
    {"name": "ring_outer", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "ring_inner", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shield_plate_0", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shield_plate_1", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shield_plate_2", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shield_plate_3", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shard_orbit_0", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shard_orbit_1", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shard_orbit_2", "parent": "core_anchor", "pivot": [0, 18, 0]},
    {"name": "shard_orbit_3", "parent": "core_anchor", "pivot": [0, 18, 0]},
]


def _core_cube(
    name: str,
    parent: str,
    mat: str,
    origin: Sequence[float],
    size: Sequence[int],
    rotation: Optional[Sequence[float]] = None,
    pivot: Optional[Sequence[float]] = None,
) -> Dict[str, Any]:
    sx, sy, sz = int(size[0]), int(size[1]), int(size[2])
    c: Dict[str, Any] = {
        "name": name,
        "parent": parent,
        "mat": mat,
        "origin": [round(float(v), 3) for v in origin],
        "size": [sx, sy, sz],
    }
    if rotation is not None and any(abs(v) > 1e-4 for v in rotation):
        c["rotation"] = [round(float(v), 2) for v in rotation]
    if pivot is not None:
        c["pivot"] = [round(float(v), 3) for v in pivot]
    return c


def build_spiegel_core_cubes() -> List[Dict[str, Any]]:
    cubes: List[Dict[str, Any]] = []

    # A. Multi-faceted stepped amethyst bipyramid crystal body (centered at y=18, spans y=4..32)
    # Central waist & rotated diamond bevel core
    cubes.append(_core_cube("core_waist_a", "crystal_body", "crystal_main", [-5, 14, -5], [10, 8, 10]))
    cubes.append(_core_cube("core_waist_b", "crystal_body", "crystal_facet", [-4, 15, -4], [8, 6, 8], rotation=[0, 45, 0], pivot=[0, 18, 0]))
    # Upper spire tiers
    cubes.append(_core_cube("core_up_1", "crystal_body", "crystal_main", [-4, 22, -4], [8, 4, 8]))
    cubes.append(_core_cube("core_up_2", "crystal_body", "crystal_bright", [-3, 26, -3], [6, 3, 6], rotation=[0, 45, 0], pivot=[0, 27.5, 0]))
    cubes.append(_core_cube("core_up_3", "crystal_body", "crystal_bright", [-2, 29, -2], [4, 3, 4]))
    cubes.append(_core_cube("core_up_tip", "crystal_body", "crystal_tip", [-1, 32, -1], [2, 3, 2]))
    # Lower spire tiers
    cubes.append(_core_cube("core_dn_1", "crystal_body", "crystal_deep", [-4, 10, -4], [8, 4, 8]))
    cubes.append(_core_cube("core_dn_2", "crystal_body", "crystal_deep", [-3, 7, -3], [6, 3, 6], rotation=[0, 45, 0], pivot=[0, 8.5, 0]))
    cubes.append(_core_cube("core_dn_3", "crystal_body", "crystal_main", [-2, 4, -2], [4, 3, 4]))
    cubes.append(_core_cube("core_dn_tip", "crystal_body", "crystal_tip", [-1, 1, -1], [2, 3, 2]))

    # Ornate antique-gold crystal filigree collar ribs clasping the waist
    for idx, (ox, oz, w, d) in enumerate([(-6, -1, 12, 2), (-1, -6, 2, 12)]):
        cubes.append(_core_cube(f"core_collar_{idx}", "crystal_body", "gold_filigree", [ox, 17, oz], [w, 2, d]))
    for idx, (sx, sz) in enumerate([(1, 1), (-1, 1), (1, -1), (-1, -1)]):
        cubes.append(_core_cube(
            f"core_claw_{idx}", "crystal_body", "gold_filigree",
            [sx * 4 - 1, 13, sz * 4 - 1], [2, 10, 2],
            rotation=[sz * 10, 0, -sx * 10], pivot=[sx * 4, 18, sz * 4]
        ))

    # B. Luminous Mirror-Eye Core Heart (glows through waist faces)
    cubes.append(_core_cube("eye_heart_f", "inner_eye", "eye_glow", [-2, 16, -6], [4, 4, 1]))
    cubes.append(_core_cube("eye_heart_b", "inner_eye", "eye_glow", [-2, 16, 5], [4, 4, 1]))
    cubes.append(_core_cube("eye_heart_l", "inner_eye", "eye_glow", [5, 16, -2], [1, 4, 4]))
    cubes.append(_core_cube("eye_heart_r", "inner_eye", "eye_glow", [-6, 16, -2], [1, 4, 4]))

    # C. Outer Astrolabe Gold Ring (octagonal segmented hoop, radius ~14px, tilted 24 deg)
    for i in range(8):
        ang = i * 45.0
        rad = math.radians(ang)
        cx = math.cos(rad) * 14.0
        cz = math.sin(rad) * 14.0
        cubes.append(_core_cube(
            f"outer_ring_{i}", "ring_outer", "gold_ring",
            [cx - 1.0, 17.0, cz - 5.0], [2, 2, 10],
            rotation=[0, -ang, 0], pivot=[cx, 18.0, cz]
        ))
    # 4 cardinal silver diamond clasps on outer ring
    for i, (cx, cz) in enumerate([(14, 0), (-14, 0), (0, 14), (0, -14)]):
        cubes.append(_core_cube(f"outer_gem_{i}", "ring_outer", "mirror_rune", [cx - 1.5, 16.5, cz - 1.5], [3, 3, 3]))

    # D. Inner Mirror-Silver Ring (octagonal segmented hoop, radius ~10.5px)
    for i in range(8):
        ang = i * 45.0 + 22.5
        rad = math.radians(ang)
        cx = math.cos(rad) * 10.5
        cz = math.sin(rad) * 10.5
        cubes.append(_core_cube(
            f"inner_ring_{i}", "ring_inner", "silver_ring",
            [cx - 1.0, 17.5, cz - 4.0], [2, 1, 8],
            rotation=[0, -ang, 0], pivot=[cx, 18.0, cz]
        ))

    # E. 4 Protective Water-Mirror Shield Plates (fold open when Blindspot / Exposed!)
    plate_dirs = [(0, -11, 0), (11, 0, -90), (0, 11, 180), (-11, 0, 90)]
    for i, (px, pz, ry) in enumerate(plate_dirs):
        bone = f"shield_plate_{i}"
        cubes.append(_core_cube(
            f"plate_glass_{i}", bone, "shield_mirror",
            [px - 3, 13, pz - 1], [6, 10, 2],
            rotation=[0, ry, 0], pivot=[px, 18, pz]
        ))
        cubes.append(_core_cube(
            f"plate_trim_t_{i}", bone, "gold_filigree",
            [px - 4, 23, pz - 1], [8, 1, 2],
            rotation=[0, ry, 0], pivot=[px, 18, pz]
        ))
        cubes.append(_core_cube(
            f"plate_trim_b_{i}", bone, "gold_filigree",
            [px - 4, 12, pz - 1], [8, 1, 2],
            rotation=[0, ry, 0], pivot=[px, 18, pz]
        ))

    # F. 4 Floating Orbiting Amethyst Splinter Shards
    shard_coords = [(9, 27, 9), (-9, 25, 9), (-9, 11, -9), (9, 9, -9)]
    for i, (sx, sy, sz) in enumerate(shard_coords):
        bone = f"shard_orbit_{i}"
        cubes.append(_core_cube(
            f"shard_body_{i}", bone, "crystal_bright",
            [sx - 1, sy - 3, sz - 1], [2, 6, 2],
            rotation=[18 if i % 2 == 0 else -18, i * 45, 14 if i < 2 else -14],
            pivot=[sx, sy, sz]
        ))
        cubes.append(_core_cube(
            f"shard_ring_{i}", bone, "mirror_rune",
            [sx - 1.5, sy - 0.5, sz - 1.5], [3, 1, 3],
            rotation=[0, i * 45, 0], pivot=[sx, sy, sz]
        ))

    return cubes


def _pack_box_uvs(cubes: List[Dict[str, Any]]) -> Tuple[int, int]:
    """Pack integer Bedrock box-UV footprints cleanly inside 256x256 with 1px gutter."""
    items = []
    for c in cubes:
        sx, sy, sz = c["size"]
        bw = 2 * (sx + sz)
        bh = sy + sz
        items.append((bh, bw, c))
    items.sort(key=lambda t: (-t[0], -t[1]))

    x, y, row_h = 1, 1, 0
    max_x, max_y = 0, 0
    for bh, bw, c in items:
        if x + bw + 1 > ATLAS_W:
            x = 1
            y += row_h + 1
            row_h = 0
        if y + bh + 1 > ATLAS_H:
            raise RuntimeError(f"Spiegel Core UV overflow at {c['name']}: y={y + bh}")
        c["uv"] = [x, y]
        c["bw"] = bw
        c["bh"] = bh
        x += bw + 1
        row_h = max(row_h, bh)
        max_x = max(max_x, x)
        max_y = max(max_y, y + bh)
    return max_x, max_y


def _paint_spiegel_core_textures(cubes: List[Dict[str, Any]]) -> Tuple[Image.Image, Image.Image]:
    tex = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    tpx = tex.load()
    gpx = glow.load()

    def fill_face(fx: int, fy: int, fw: int, fh: int, mat: str, is_top: bool = False, is_bottom: bool = False) -> None:
        for ly in range(fh):
            for lx in range(fw):
                px, py = fx + lx, fy + ly
                if not (0 <= px < ATLAS_W and 0 <= py < ATLAS_H):
                    continue
                u = (lx + 0.5) / max(1, fw)
                v = (ly + 0.5) / max(1, fh)
                edge = (lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1)
                top_edge = (lx == 0 or ly == 0)

                if mat in ("crystal_main", "crystal_facet", "crystal_bright", "crystal_deep", "crystal_tip"):
                    diag = abs((u - 0.5) * 1.15 + (v - 0.5) * 0.85)
                    if mat == "crystal_tip":
                        col = AMETHYST[5] if top_edge else AMETHYST[4]
                        gpx[px, py] = AMETHYST[4]
                    elif edge:
                        col = AMETHYST[4] if top_edge else AMETHYST[0]
                        if top_edge:
                            gpx[px, py] = AMETHYST[3]
                    elif diag < 0.16:
                        col = AMETHYST[4] if mat != "crystal_deep" else AMETHYST[3]
                        if mat in ("crystal_bright", "crystal_facet"):
                            gpx[px, py] = AMETHYST[4]
                    elif v < 0.35 or is_top:
                        col = AMETHYST[3] if mat != "crystal_deep" else AMETHYST[2]
                    elif is_bottom or v > 0.72:
                        col = AMETHYST[1]
                    else:
                        col = AMETHYST[2]
                    tpx[px, py] = col

                elif mat == "eye_glow":
                    dx = abs(u - 0.5) * 2.0
                    dy = abs(v - 0.5) * 2.0
                    d = dx + dy
                    if d < 0.55:
                        col = CYAN_MIRROR[4]
                        gcol = CYAN_MIRROR[4]
                    elif d < 0.95:
                        col = CYAN_MIRROR[3]
                        gcol = CYAN_MIRROR[3]
                    else:
                        col = AMETHYST[3]
                        gcol = AMETHYST[4]
                    tpx[px, py] = col
                    gpx[px, py] = gcol

                elif mat in ("gold_filigree", "gold_ring"):
                    if edge:
                        col = GOLD[4] if top_edge else GOLD[0]
                    elif v < 0.35 or is_top:
                        col = GOLD[3]
                    elif is_bottom:
                        col = GOLD[1]
                    else:
                        col = GOLD[2]
                    tpx[px, py] = col

                elif mat == "silver_ring":
                    if edge:
                        col = SILVER[4] if top_edge else SILVER[0]
                    elif v < 0.4 or is_top:
                        col = SILVER[3]
                    else:
                        col = SILVER[2]
                    tpx[px, py] = col

                elif mat == "mirror_rune":
                    if edge:
                        tpx[px, py] = GOLD[2]
                    else:
                        tpx[px, py] = CYAN_MIRROR[3]
                        gpx[px, py] = CYAN_MIRROR[3]

                elif mat == "shield_mirror":
                    if edge:
                        tpx[px, py] = SILVER[4] if top_edge else AMETHYST[1]
                    elif abs(u - 0.5) < 0.18 and 0.22 < v < 0.78:
                        tpx[px, py] = CYAN_MIRROR[3]
                        gpx[px, py] = CYAN_MIRROR[3]
                    elif ((lx + ly) % 4) == 0 and v < 0.55:
                        tpx[px, py] = SILVER[4]
                    else:
                        tpx[px, py] = SILVER[2] if v < 0.6 else AMETHYST[2]

    for c in cubes:
        u0, v0 = c["uv"]
        sx, sy, sz = c["size"]
        mat = c["mat"]
        # Bedrock box-UV layout:
        # top: (u0+sz, v0, sx, sz), bottom: (u0+sz+sx, v0, sx, sz)
        # right: (u0, v0+sz, sz, sy), front: (u0+sz, v0+sz, sx, sy)
        # left: (u0+sz+sx, v0+sz, sz, sy), back: (u0+2*sz+sx, v0+sz, sx, sy)
        fill_face(u0 + sz, v0, sx, sz, mat, is_top=True)
        fill_face(u0 + sz + sx, v0, sx, sz, mat, is_bottom=True)
        fill_face(u0, v0 + sz, sz, sy, mat)
        fill_face(u0 + sz, v0 + sz, sx, sy, mat)
        fill_face(u0 + sz + sx, v0 + sz, sz, sy, mat)
        fill_face(u0 + 2 * sz + sx, v0 + sz, sx, sy, mat)

    return tex, glow


def build_spiegel_core_animations() -> Dict[str, Any]:
    return {
        "idle_sealed": {
            "loop": True,
            "animation_length": 4.0,
            "bones": {
                "core_anchor": {
                    "position": {"0.0": [0, 0.0, 0], "2.0": [0, 2.4, 0], "4.0": [0, 0.0, 0]},
                },
                "crystal_body": {
                    "rotation": {"0.0": [0, 0, 0], "2.0": [0, 180, 0], "4.0": [0, 360, 0]},
                },
                "ring_outer": {
                    "rotation": {"0.0": [24, 0, 8], "2.0": [24, -180, -8], "4.0": [24, -360, 8]},
                },
                "ring_inner": {
                    "rotation": {"0.0": [-28, 0, -12], "2.0": [-28, 180, 12], "4.0": [-28, 360, -12]},
                },
                "shield_plate_0": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, 360, 0]}},
                "shield_plate_1": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, 360, 0]}},
                "shield_plate_2": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, 360, 0]}},
                "shield_plate_3": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, 360, 0]}},
                "shard_orbit_0": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, -360, 0]}},
                "shard_orbit_1": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, -360, 0]}},
                "shard_orbit_2": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, 360, 0]}},
                "shard_orbit_3": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, 360, 0]}},
            },
        },
        "blindspot_open": {
            "loop": True,
            "animation_length": 1.2,
            "bones": {
                "core_anchor": {
                    "position": {"0.0": [0, 1.0, 0], "0.6": [0, 3.0, 0], "1.2": [0, 1.0, 0]},
                },
                "crystal_body": {
                    "rotation": {"0.0": [0, 0, 0], "0.6": [0, 180, 0], "1.2": [0, 360, 0]},
                },
                "ring_outer": {
                    "rotation": {"0.0": [48, 0, 14], "0.6": [48, -180, -14], "1.2": [48, -360, 14]},
                },
                "ring_inner": {
                    "rotation": {"0.0": [-52, 0, -16], "0.6": [-52, 180, 16], "1.2": [-52, 360, -16]},
                },
                "shield_plate_0": {"position": {"0.0": [0, 0, -4], "0.6": [0, 0, -6], "1.2": [0, 0, -4]}},
                "shield_plate_1": {"position": {"0.0": [4, 0, 0], "0.6": [6, 0, 0], "1.2": [4, 0, 0]}},
                "shield_plate_2": {"position": {"0.0": [0, 0, 4], "0.6": [0, 0, 6], "1.2": [0, 0, 4]}},
                "shield_plate_3": {"position": {"0.0": [-4, 0, 0], "0.6": [-6, 0, 0], "1.2": [-4, 0, 0]}},
            },
        },
        "exposed_vulnerable": {
            "loop": True,
            "animation_length": 0.9,
            "bones": {
                "core_anchor": {
                    "position": {"0.0": [0, -1.0, 0], "0.45": [0, 1.5, 0], "0.9": [0, -1.0, 0]},
                },
                "crystal_body": {
                    "rotation": {"0.0": [8, 0, -8], "0.45": [-8, 180, 8], "0.9": [8, 360, -8]},
                },
                "ring_outer": {
                    "scale": {"0.0": [1.22, 0.35, 1.22], "0.45": [1.30, 0.25, 1.30], "0.9": [1.22, 0.35, 1.22]},
                    "rotation": {"0.0": [68, 0, 22], "0.9": [68, -360, 22]},
                },
                "ring_inner": {
                    "scale": {"0.0": [1.18, 0.35, 1.18], "0.45": [1.26, 0.25, 1.26], "0.9": [1.18, 0.35, 1.18]},
                    "rotation": {"0.0": [-70, 0, -24], "0.9": [-70, 360, -24]},
                },
                "shield_plate_0": {"position": {"0.0": [0, -6, -8]}, "rotation": {"0.0": [-48, 0, 0]}},
                "shield_plate_1": {"position": {"0.0": [8, -6, 0]}, "rotation": {"0.0": [0, 0, -48]}},
                "shield_plate_2": {"position": {"0.0": [0, -6, 8]}, "rotation": {"0.0": [48, 0, 0]}},
                "shield_plate_3": {"position": {"0.0": [-8, -6, 0]}, "rotation": {"0.0": [0, 0, 48]}},
                "shard_orbit_0": {"position": {"0.0": [3, 2, 3], "0.45": [5, 4, 5], "0.9": [3, 2, 3]}},
                "shard_orbit_1": {"position": {"0.0": [-3, 2, 3], "0.45": [-5, 4, 5], "0.9": [-3, 2, 3]}},
                "shard_orbit_2": {"position": {"0.0": [-3, -2, -3], "0.45": [-5, -4, -5], "0.9": [-3, -2, -3]}},
                "shard_orbit_3": {"position": {"0.0": [3, -2, -3], "0.45": [5, -4, -5], "0.9": [3, -2, -3]}},
            },
        },
        "deflect_flash": {
            "loop": False,
            "animation_length": 0.45,
            "bones": {
                "ring_outer": {
                    "scale": {"0.0": [1.0, 1.0, 1.0], "0.12": [1.28, 1.28, 1.28], "0.45": [1.0, 1.0, 1.0]},
                },
                "shield_plate_0": {"scale": {"0.0": [1.0, 1.0, 1.0], "0.12": [1.22, 1.15, 1.22], "0.45": [1.0, 1.0, 1.0]}},
                "shield_plate_1": {"scale": {"0.0": [1.0, 1.0, 1.0], "0.12": [1.22, 1.15, 1.22], "0.45": [1.0, 1.0, 1.0]}},
                "shield_plate_2": {"scale": {"0.0": [1.0, 1.0, 1.0], "0.12": [1.22, 1.15, 1.22], "0.45": [1.0, 1.0, 1.0]}},
                "shield_plate_3": {"scale": {"0.0": [1.0, 1.0, 1.0], "0.12": [1.22, 1.15, 1.22], "0.45": [1.0, 1.0, 1.0]}},
            },
        },
        "shatter_death": {
            "loop": "hold_on_last_frame",
            "animation_length": 0.9,
            "bones": {
                "crystal_body": {
                    "scale": {"0.0": [1.0, 1.0, 1.0], "0.2": [1.25, 1.25, 1.25], "0.9": [0.05, 0.05, 0.05]},
                    "rotation": {"0.0": [0, 0, 0], "0.9": [35, 540, -25]},
                },
                "shield_plate_0": {"position": {"0.0": [0, 0, 0], "0.9": [0, 8, -22]}, "scale": {"0.0": [1, 1, 1], "0.9": [0.1, 0.1, 0.1]}},
                "shield_plate_1": {"position": {"0.0": [0, 0, 0], "0.9": [22, 8, 0]}, "scale": {"0.0": [1, 1, 1], "0.9": [0.1, 0.1, 0.1]}},
                "shield_plate_2": {"position": {"0.0": [0, 0, 0], "0.9": [0, 8, 22]}, "scale": {"0.0": [1, 1, 1], "0.9": [0.1, 0.1, 0.1]}},
                "shield_plate_3": {"position": {"0.0": [0, 0, 0], "0.9": [-22, 8, 0]}, "scale": {"0.0": [1, 1, 1], "0.9": [0.1, 0.1, 0.1]}},
                "ring_outer": {"scale": {"0.0": [1, 1, 1], "0.9": [2.2, 0.05, 2.2]}},
                "ring_inner": {"scale": {"0.0": [1, 1, 1], "0.9": [1.9, 0.05, 1.9]}},
            },
        },
    }


def generate_spiegel_core() -> None:
    cubes = build_spiegel_core_cubes()
    mx, my = _pack_box_uvs(cubes)
    tex, glow = _paint_spiegel_core_textures(cubes)

    bmap: Dict[str, List[Dict[str, Any]]] = {b["name"]: [] for b in CORE_BONES}
    for c in cubes:
        ce: Dict[str, Any] = {"origin": c["origin"], "size": c["size"], "uv": c["uv"]}
        for k in ("rotation", "pivot"):
            if k in c:
                ce[k] = c[k]
        bmap[c["parent"]].append(ce)
    bones_out = []
    for b in CORE_BONES:
        bo = dict(b)
        bo["cubes"] = bmap[b["name"]]
        bones_out.append(bo)

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.spiegel_core",
                    "texture_width": ATLAS_W,
                    "texture_height": ATLAS_H,
                    "visible_bounds_width": 3.0,
                    "visible_bounds_height": 3.5,
                    "visible_bounds_offset": [0, 1.25, 0],
                },
                "bones": bones_out,
            }
        ],
    }

    for p in (SPIEGEL_GEO_PATH, SPIEGEL_ANIM_PATH, SPIEGEL_TEX_PATH, SPIEGEL_GLOW_PATH):
        p.parent.mkdir(parents=True, exist_ok=True)
    SPIEGEL_GEO_PATH.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    SPIEGEL_ANIM_PATH.write_text(
        json.dumps({"format_version": "1.8.0", "animations": build_spiegel_core_animations()}, indent=2) + "\n",
        encoding="utf-8",
    )
    tex.save(SPIEGEL_TEX_PATH)
    glow.save(SPIEGEL_GLOW_PATH)

    # Verify strict glowmask (0,0,0,0) invariant
    gpx = glow.load()
    dirty = sum(1 for y in range(ATLAS_H) for x in range(ATLAS_W) if gpx[x, y][3] == 0 and gpx[x, y][:3] != (0, 0, 0))
    if dirty > 0:
        raise RuntimeError(f"spiegel_core_glowmask.png has {dirty} dirty transparent pixels!")
    print(f"[PASS] GeckoLib spiegel_core: {len(cubes)} cubes, {len(CORE_BONES)} bones, packed {mx}x{my}/{ATLAS_W}x{ATLAS_H}")


# ==============================================================================
# 2. BESPOKE 3D SPIEGEL PEDESTAL (Anime-Faithful Classical Marble + 2px/u UV)
# ==============================================================================

# Exact pixel-to-UV converter for 64x64 atlas (1 px = 0.25 Minecraft UV units).
# Every 3D face maps at proportional 2 px / model-unit (0.5 UV / unit) -> ZERO stretching or mixels!
def _uv_px(x0: int, y0: int, w_px: int, h_px: int) -> List[float]:
    return [round(x0 * 0.25, 4), round(y0 * 0.25, 4), round((x0 + w_px) * 0.25, 4), round((y0 + h_px) * 0.25, 4)]


# Atlas pixel rects (64x64, strict 1px gutters between every island):
# Band 1 (y=0..23): Lit/Active Horizontal Moldings (x=0..27) | Dormant Moldings (x=29..56) | Crystal & Caps (x=58..63)
PX_LIT_CORNICE_SIDE = (0, 0, 28, 3)     # 14.0 x 1.5 u
PX_LIT_DENTIL = (0, 4, 25, 3)           # 12.5 x 1.5 u
PX_LIT_NECK = (0, 8, 23, 2)             # 11.5 x 1.0 u
PX_LIT_PLINTH_FOOT = (0, 11, 28, 4)     # 14.0 x 2.0 u
PX_LIT_PLINTH_STEP = (0, 16, 24, 3)     # 12.0 x 1.5 u (marble + thin champagne-gold fillet)
PX_LIT_CORNICE_TOP = (0, 20, 28, 4)     # 14.0 x 2.0 u (beveled cornice crown rim, inner edge at bottom)

PX_DORM_CORNICE_SIDE = (29, 0, 28, 3)   # 14.0 x 1.5 u
PX_DORM_DENTIL = (29, 4, 25, 3)         # 12.5 x 1.5 u
PX_DORM_NECK = (29, 8, 23, 2)           # 11.5 x 1.0 u
PX_DORM_PLINTH_FOOT = (29, 11, 28, 4)   # 14.0 x 2.0 u
PX_DORM_PLINTH_STEP = (29, 16, 24, 3)   # 12.0 x 1.5 u (weathered ash-marble, zero gold)
PX_DORM_CORNICE_TOP = (29, 20, 28, 4)   # 14.0 x 2.0 u

PX_CRYSTAL_CORE = (58, 0, 6, 6)         # 3.0 x 3.0 u dark obsidian-amethyst Spiegel diamond facet
PX_CRYSTAL_TIP = (58, 7, 4, 4)          # 2.0 x 2.0 u diamond upper/lower spire facet
PX_ACTIVE_SPLINTER = (58, 12, 2, 5)     # 0.8 x 2.4 u floating violet resonance splinter
PX_CORNER_GEM = (61, 12, 2, 5)          # silver-amethyst cornice accent / end-cap
PX_MARBLE_SWATCH = (58, 18, 6, 6)       # clean veined marble cap swatch

# Band 2 (y=25..41): 3 Circular Medallion Side Panels (17x17 = 8.5x8.5 u) + Fluted Corner Pilasters
PX_MEDALLION_SEALED = (0, 25, 17, 17)
PX_MEDALLION_ACTIVE = (18, 25, 17, 17)
PX_MEDALLION_DORMANT = (36, 25, 17, 17)
PX_PILASTER_LIT = (54, 25, 3, 13)       # 1.5 x 6.5 u fluted marble column
PX_PILASTER_DORM = (58, 25, 3, 13)      # 1.5 x 6.5 u cracked ash column
PX_CAP_LIT = (54, 39, 4, 2)             # 2.0 x 1.0 u column capital & base molding
PX_CAP_DORM = (59, 39, 4, 2)            # 2.0 x 1.0 u dormant capital & base molding

# Band 3 (y=43..62): 3 Sunken Water-Mirror Basins (20x20 = 10.0x10.0 u)
PX_BASIN_SEALED = (1, 43, 20, 20)
PX_BASIN_ACTIVE = (22, 43, 20, 20)
PX_BASIN_DORMANT = (43, 43, 20, 20)

# Curated 15-color Solemn Ancient Carved Stone Palette (anime-faithful monochrome temple stone — zero flashy colors!)
PED_STONE = [
    _rgba("#363236"),  # 0: deep carved shadow / crack
    _rgba("#544F54"),  # 1: recessed molding shadow
    _rgba("#767074"),  # 2: weathered stone dark-mid
    _rgba("#999395"),  # 3: aged limestone mid
    _rgba("#B9B3B2"),  # 4: carved limestone body
    _rgba("#D6D1CD"),  # 5: sunlit stone face
    _rgba("#EBE7E2"),  # 6: crisp top cornice bevel
]
PED_MIRROR = [
    _rgba("#484E57"),  # 0: deep still stone-water mirror
    _rgba("#747D8A"),  # 1: calm slate-silver reflection
    _rgba("#A8B1BD"),  # 2: soft pale mirror glint
]
PED_OBSIDIAN = [
    _rgba("#1E1A26"),  # 0: dark obsidian diamond core
    _rgba("#3B334A"),  # 1: deep smoke-amethyst shadow
    _rgba("#635678"),  # 2: muted dusty violet reflection (low saturation)
    _rgba("#9689AD"),  # 3: soft lavender-grey sheen
    _rgba("#D4CDE0"),  # 4: restrained silver-violet highlight
]


def generate_pedestal_atlas() -> None:
    """Paint the 64x64 2px/unit proportional ancient carved stone UV atlas (zero flashy colors)."""
    c = PixelCanvas(64, 64, bg=PED_STONE[1])

    def paint_rect(rect: Tuple[int, int, int, int], fn) -> None:
        x0, y0, w, h = rect
        for ly in range(h):
            for lx in range(w):
                c.px(x0 + lx, y0 + ly, fn(lx, ly, w, h))

    # --- 1. Pure Carved Stone Horizontal Moldings (Weathered Limestone vs Cracked Dormant) ---
    def _cornice_side(x: int, y: int, w: int, h: int, dormant: bool = False):
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            if x in (0, w - 1):
                return s[4 - sh]
            return s[6 - sh] if (x % 7 != 3) else s[5 - sh]
        if y == 1:
            if dormant and x in (6, 7, 19, 20):
                return s[1]
            if x in (0, w - 1):
                return s[3 - sh]
            return s[5 - sh] if ((x * 3 + 1) % 5 != 0) else s[4 - sh]
        # y == 2: crisp carved stone underside shadow lip (zero gold!)
        return s[2 - sh] if (1 <= x <= w - 2 and x % 6 != 0) else s[1 - min(sh, 1)]

    def _dentil_frieze(x: int, y: int, w: int, h: int, dormant: bool = False):
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            return s[1] if not dormant else s[0]
        if y == 1:
            if x == 0 or x == w - 1:
                return s[3 - sh]
            tooth = (x - 1) % 3 != 2
            if dormant and x in (11, 12):
                return s[0]
            if tooth:
                return s[5 - sh] if ((x - 1) % 3 == 0) else s[4 - sh]
            return s[0]
        return s[2 - sh] if (x % 3 != 0) else s[1]

    def _cornice_neck(x: int, y: int, w: int, h: int, dormant: bool = False):
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            return s[2 - sh] if (x % 6 != 2) else s[1]
        return s[4 - sh] if (1 <= x <= w - 2 and not (dormant and x == 14)) else s[2 - sh]

    def _plinth_foot(x: int, y: int, w: int, h: int, dormant: bool = False):
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            return s[5 - sh] if (x not in (0, w - 1)) else s[3 - sh]
        if y == h - 1:
            return s[1] if not dormant else s[0]
        if x in (9, 18) and y >= 1:
            return s[1] if not dormant else s[0]
        if dormant and ((x == 14 and y == 1) or (x == 15 and y == 2)):
            return s[0]
        return s[4 - sh] if ((x + y * 2) % 5 != 0) else s[3 - sh]

    def _plinth_step(x: int, y: int, w: int, h: int, dormant: bool = False):
        # Pure carved stepped stone molding (zero gold bar!)
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            return s[5 - sh] if (1 <= x <= w - 2) else s[3 - sh]
        if y == 1:
            if dormant and x in (9, 10):
                return s[0]
            return s[4 - sh] if (1 <= x <= w - 2 and x % 5 != 2) else s[3 - sh]
        return s[2 - sh] if (1 <= x <= w - 2) else s[1]

    def _cornice_top(x: int, y: int, w: int, h: int, dormant: bool = False):
        """Top face of carved stone cornice lip (28x4): y=0 outer bevel, y=1..2 stone slab, y=3 inner recessed edge."""
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            return s[6 - sh] if (1 <= x <= w - 2 and x % 8 != 4) else s[4 - sh]
        if y == 3:
            # Clean carved recessed stone inner lip framing the basin (zero gold!)
            return s[2 - sh] if (2 <= x <= w - 3) else s[1]
        if x in (0, w - 1):
            return s[4 - sh]
        if x in (3, w - 4):
            return s[3 - sh]
        if dormant and ((x == 11 and y == 1) or (x == 12 and y == 2) or (x == 20 and y == 2)):
            return s[0]
        if (x + y * 3) % 11 == 0:
            return s[4 - sh]
        return s[5 - sh]

    paint_rect(PX_LIT_CORNICE_SIDE, lambda x, y, w, h: _cornice_side(x, y, w, h, False))
    paint_rect(PX_LIT_DENTIL, lambda x, y, w, h: _dentil_frieze(x, y, w, h, False))
    paint_rect(PX_LIT_NECK, lambda x, y, w, h: _cornice_neck(x, y, w, h, False))
    paint_rect(PX_LIT_PLINTH_FOOT, lambda x, y, w, h: _plinth_foot(x, y, w, h, False))
    paint_rect(PX_LIT_PLINTH_STEP, lambda x, y, w, h: _plinth_step(x, y, w, h, False))
    paint_rect(PX_LIT_CORNICE_TOP, lambda x, y, w, h: _cornice_top(x, y, w, h, False))

    paint_rect(PX_DORM_CORNICE_SIDE, lambda x, y, w, h: _cornice_side(x, y, w, h, True))
    paint_rect(PX_DORM_DENTIL, lambda x, y, w, h: _dentil_frieze(x, y, w, h, True))
    paint_rect(PX_DORM_NECK, lambda x, y, w, h: _cornice_neck(x, y, w, h, True))
    paint_rect(PX_DORM_PLINTH_FOOT, lambda x, y, w, h: _plinth_foot(x, y, w, h, True))
    paint_rect(PX_DORM_PLINTH_STEP, lambda x, y, w, h: _plinth_step(x, y, w, h, True))
    paint_rect(PX_DORM_CORNICE_TOP, lambda x, y, w, h: _cornice_top(x, y, w, h, True))

    # --- 2. Restrained Dark Obsidian Diamond Facets (SEALED core) & Marble Ledge Swatch ---
    def _crystal_core(x: int, y: int, w: int, h: int):
        # Dark glassy charcoal-obsidian Spiegel diamond (matches dark core in anime ref — zero neon!)
        if (x == 0 and y == 0) or (x == 1 and y == 1):
            return PED_OBSIDIAN[4]
        if x == 0 or y == 0:
            return PED_OBSIDIAN[3] if (x + y) <= 3 else PED_OBSIDIAN[2]
        if x == w - 1 or y == h - 1:
            return PED_OBSIDIAN[0]
        if x == 2 and y in (1, 2, 3):
            return PED_OBSIDIAN[2] if y == 2 else PED_OBSIDIAN[1]
        if x == 4 and y in (2, 3, 4):
            return PED_OBSIDIAN[0]
        return PED_OBSIDIAN[1]

    def _crystal_tip(x: int, y: int, w: int, h: int):
        if x == 0 and y == 0:
            return PED_OBSIDIAN[4]
        if x == 0 or y == 0:
            return PED_OBSIDIAN[3]
        if x == w - 1 or y == h - 1:
            return PED_OBSIDIAN[0]
        return PED_OBSIDIAN[2] if (x + y) <= 2 else PED_OBSIDIAN[1]

    def _marble_swatch(x: int, y: int, w: int, h: int):
        if x == 0 or y == 0:
            return PED_STONE[5]
        if x == w - 1 or y == h - 1:
            return PED_STONE[3]
        return PED_STONE[4] if ((x * 3 + y * 5) % 4 != 0) else PED_STONE[5]

    paint_rect(PX_CRYSTAL_CORE, _crystal_core)
    paint_rect(PX_CRYSTAL_TIP, _crystal_tip)
    paint_rect(PX_ACTIVE_SPLINTER, lambda x, y, w, h: PED_STONE[2])
    paint_rect(PX_CORNER_GEM, lambda x, y, w, h: PED_STONE[2])
    paint_rect(PX_MARBLE_SWATCH, _marble_swatch)

    # --- 3. Pure Carved Stone Circular Medallion Side Panels (17x17 = 8.5x8.5 u) ---
    def _medallion_panel(x: int, y: int, w: int, h: int, state: str):
        s = PED_STONE
        dorm = (state == "dormant")
        act = (state == "active")
        sh = 1 if dorm else 0

        # Outer shadow frame tucked behind pilasters & cornice
        if x == 0 or x == w - 1 or y == 0 or y == h - 1:
            return s[0]
        if x == 1 or y == 1:
            return s[1]
        if x == w - 2 or y == h - 2:
            return s[4 - sh]
        if x == 2 or y == 2:
            return s[5 - sh]
        if x == w - 3 or y == h - 3:
            return s[3 - sh]

        dx = x - 8.0
        dy = y - 8.0
        r = math.hypot(dx, dy)
        lit_side = (dx + dy) < -1.0
        dark_side = (dx + dy) > 1.5

        if dorm and abs((x - 4) - (y - 3)) == 0 and 4 <= x <= 12:
            return s[0]

        # Outer carved circular shadow groove (r = 4.9 .. 5.85) — pure stone shadow!
        if 4.9 <= r <= 5.85:
            return s[0] if not dark_side else s[1]

        # Raised circular carved stone wheel rim (r = 3.8 .. 4.9) — pure carved stone!
        if 3.8 <= r < 4.9:
            return s[6 - sh] if lit_side else (s[4 - sh] if not dark_side else s[3 - sh])

        # Inner 8-spoke radial stone relief (r = 1.65 .. 3.8)
        if 1.65 <= r < 3.8:
            on_spoke = (abs(dx) <= 0.65) or (abs(dy) <= 0.65) or (abs(abs(dx) - abs(dy)) <= 0.65)
            if on_spoke:
                return s[5 - sh] if lit_side else s[4 - sh]
            # Deeply recessed pockets between stone spokes:
            # SEALED & DORMANT = pure stone shadow; ACTIVE = ultra-subtle dusty-violet ambient bounce from boss above
            if act:
                return PED_OBSIDIAN[2] if r < 2.6 else PED_OBSIDIAN[1]
            return s[1] if not dorm else s[0]

        # Carved Stone Center Boss (r < 1.65)
        if r < 1.65:
            if act:
                return PED_OBSIDIAN[4] if r < 0.9 else PED_OBSIDIAN[3]
            if state == "sealed":
                return s[6] if r < 0.9 else s[4]
            return s[2] if r < 0.9 else s[1]

        # Recessed flat limestone field outside the medallion
        return s[4 - sh] if (x + y) % 5 != 0 else s[3 - sh]

    paint_rect(PX_MEDALLION_SEALED, lambda x, y, w, h: _medallion_panel(x, y, w, h, "sealed"))
    paint_rect(PX_MEDALLION_ACTIVE, lambda x, y, w, h: _medallion_panel(x, y, w, h, "active"))
    paint_rect(PX_MEDALLION_DORMANT, lambda x, y, w, h: _medallion_panel(x, y, w, h, "dormant"))

    # --- 4. Pure Carved Fluted Corner Pilasters (3x13) & Capitals/Bases (4x2) ---
    def _pilaster(x: int, y: int, w: int, h: int, dormant: bool = False):
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            return s[1]
        if y == h - 1:
            return s[3 - sh]
        if dormant and ((y == 5 and x >= 1) or (y == 6 and x <= 1)):
            return s[0]
        if x == 0:
            return s[6 - sh] if (y % 4 != 0) else s[5 - sh]
        if x == 1:
            return s[3 - sh] if (y % 5 != 2) else s[2 - sh]
        return s[4 - sh] if (y % 4 != 3) else s[3 - sh]

    def _pilaster_cap(x: int, y: int, w: int, h: int, dormant: bool = False):
        # Pure carved stone capital & base molding (zero gold!)
        s = PED_STONE
        sh = 1 if dormant else 0
        if y == 0:
            return s[6 - sh] if x in (0, 1) else s[5 - sh]
        return s[3 - sh] if x <= 1 else s[2 - sh]

    paint_rect(PX_PILASTER_LIT, lambda x, y, w, h: _pilaster(x, y, w, h, False))
    paint_rect(PX_PILASTER_DORM, lambda x, y, w, h: _pilaster(x, y, w, h, True))
    paint_rect(PX_CAP_LIT, lambda x, y, w, h: _pilaster_cap(x, y, w, h, False))
    paint_rect(PX_CAP_DORM, lambda x, y, w, h: _pilaster_cap(x, y, w, h, True))

    # --- 5. Recessed Carved Stone Top / Subtle Still Water-Mirror Basin (20x20 = 10x10 u) ---
    def _basin_sealed(x: int, y: int, w: int, h: int):
        # Understated, calm still dark-slate water mirror framed inside carved stone (no bright cyan/purple!)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            return PED_STONE[0]
        if x == 1 or y == 1 or x == w - 2 or y == h - 2:
            return PED_STONE[2] if (x == 1 or y == 1) else PED_STONE[3]
        dx = x - 9.5
        dy = y - 9.5
        r = math.hypot(dx, dy)
        # Subtle concentric stone-mirror ripple ring
        if abs(r - 6.2) < 0.55 or abs(r - 3.3) < 0.5:
            return PED_MIRROR[2] if (dx + dy) < 1.5 else PED_MIRROR[1]
        # Subtle diagonal reflection glint
        if -2.2 < (dx + dy) < -0.8 and r < 7.2:
            return PED_MIRROR[2]
        return PED_MIRROR[1] if ((x + y) % 4 != 0 and r < 7.5) else PED_MIRROR[0]

    def _basin_active(x: int, y: int, w: int, h: int):
        # Solemn still water-mirror reflecting soft muted dusty-lavender glow from Spiegel above (zero neon disco!)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            return PED_STONE[0]
        if x == 1 or y == 1 or x == w - 2 or y == h - 2:
            return PED_STONE[2] if (x == 1 or y == 1) else PED_STONE[3]
        dx = x - 9.5
        dy = y - 9.5
        r = math.hypot(dx, dy)
        if r < 2.1:
            return PED_OBSIDIAN[4]
        if r < 3.6:
            return PED_OBSIDIAN[3] if (dx + dy) < 1.0 else PED_OBSIDIAN[2]
        if abs(r - 5.4) < 0.55:
            return PED_OBSIDIAN[3] if (dx + dy) < 2.0 else PED_MIRROR[2]
        if abs(r - 7.3) < 0.5:
            return PED_OBSIDIAN[2]
        return PED_OBSIDIAN[1] if r < 6.8 else PED_MIRROR[0]

    def _basin_dormant(x: int, y: int, w: int, h: int):
        # Dry weathered cracked stone slab
        s = PED_STONE
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            return s[0]
        dx = x - 9.5
        dy = y - 9.5
        if (abs(dx - dy) < 0.65 and 2 <= x <= 17) or (abs(dx + dy) < 0.65 and 4 <= x <= 15) or (abs(dx) < 0.6 and y >= 9):
            return s[0]
        r = math.hypot(dx, dy)
        if abs(r - 6.2) < 0.55:
            return s[1]
        return s[2] if (x + y) % 3 == 0 else s[3]

    paint_rect(PX_BASIN_SEALED, _basin_sealed)
    paint_rect(PX_BASIN_ACTIVE, _basin_active)
    paint_rect(PX_BASIN_DORMANT, _basin_dormant)

    PEDESTAL_TEX_PATH.parent.mkdir(parents=True, exist_ok=True)
    c.save(PEDESTAL_TEX_PATH)


PEDESTAL_DISPLAY = {
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0.0, 2.0, 0.0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0.0, 2.0, 0.0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0.0, 0.5, 0.0], "scale": [0.40, 0.40, 0.40]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0.0, 0.5, 0.0], "scale": [0.40, 0.40, 0.40]},
    "ground": {"rotation": [0, 0, 0], "translation": [0.0, 3.0, 0.0], "scale": [0.25, 0.25, 0.25]},
    "gui": {"rotation": [28, 45, 0], "translation": [0.0, -0.5, 0.0], "scale": [0.60, 0.60, 0.60]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [0.50, 0.50, 0.50]},
}


def build_pedestal_model(mode: str) -> Dict[str, Any]:
    """Build solemn anime-faithful 3-state classical carved stone pedestal ('sealed', 'active', 'dormant')."""
    b = Model3DBuilder(
        texture_ref="zoltraak_cinematic:block/spiegel_pedestal",
        texture_size=(64, 64),
        gui_light="side",
        ambientocclusion=False,
    ).set_display(PEDESTAL_DISPLAY)

    dorm = (mode == "dormant")

    def sub_uv(rect: Tuple[int, int, int, int], w_px: int, h_px: int, ox: int = 0, oy: int = 0) -> List[float]:
        """Take a proportional sub-rectangle from an atlas island without stretching."""
        rx, ry, rw, rh = rect
        cw = min(rw - ox, max(1, w_px))
        ch = min(rh - oy, max(1, h_px))
        return _uv_px(rx + ox, ry + oy, cw, ch)

    r_cornice_side = PX_DORM_CORNICE_SIDE if dorm else PX_LIT_CORNICE_SIDE
    r_dentil = PX_DORM_DENTIL if dorm else PX_LIT_DENTIL
    r_neck = PX_DORM_NECK if dorm else PX_LIT_NECK
    r_plinth_foot = PX_DORM_PLINTH_FOOT if dorm else PX_LIT_PLINTH_FOOT
    r_plinth_step = PX_DORM_PLINTH_STEP if dorm else PX_LIT_PLINTH_STEP
    r_cornice_top = PX_DORM_CORNICE_TOP if dorm else PX_LIT_CORNICE_TOP
    r_pilaster = PX_PILASTER_DORM if dorm else PX_PILASTER_LIT
    r_cap = PX_CAP_DORM if dorm else PX_CAP_LIT

    r_medallion = (
        PX_MEDALLION_ACTIVE if mode == "active"
        else (PX_MEDALLION_DORMANT if dorm else PX_MEDALLION_SEALED)
    )
    r_basin = (
        PX_BASIN_ACTIVE if mode == "active"
        else (PX_BASIN_DORMANT if dorm else PX_BASIN_SEALED)
    )

    uv_cap_top = _uv_px(*PX_MARBLE_SWATCH)
    uv_dorm_top = sub_uv(PX_DORM_PLINTH_FOOT, 4, 4, 1, 0)
    uv_ledge = uv_dorm_top if dorm else uv_cap_top

    # 1. Tier 1 — Stepped Classical Carved Stone Base Plinth (y=0.0..3.5)
    uv_pf_side = _uv_px(*r_plinth_foot)
    b.add_box("plinth_foot", [1.0, 0.0, 1.0], [15.0, 2.0, 15.0], {
        "north": uv_pf_side, "south": uv_pf_side, "east": uv_pf_side, "west": uv_pf_side,
        "up": uv_ledge, "down": uv_ledge,
    }, cullfaces={"down": "down"})

    uv_ps_side = _uv_px(*r_plinth_step)
    b.add_box("plinth_step", [2.0, 2.0, 2.0], [14.0, 3.5, 14.0], {
        "north": uv_ps_side, "south": uv_ps_side, "east": uv_ps_side, "west": uv_ps_side,
        "up": uv_ledge, "down": uv_ledge,
    }, skip_faces=("down",))

    # 2. Tier 2 — Recessed Classical Medallion Shaft + 4 Fluted Stone Corner Pilasters (y=3.5..12.0)
    uv_med = _uv_px(*r_medallion)
    b.add_box("shaft_medallion", [3.75, 3.5, 3.75], [12.25, 12.0, 12.25], {
        "north": uv_med, "south": uv_med, "east": uv_med, "west": uv_med,
        "up": uv_ledge, "down": uv_ledge,
    }, skip_faces=("up", "down"))

    uv_pil = _uv_px(*r_pilaster)
    uv_pcap = _uv_px(*r_cap)
    for idx, (px, pz) in enumerate([(2.75, 2.75), (11.75, 2.75), (2.75, 11.75), (11.75, 11.75)]):
        b.add_box(f"pilaster_{idx}", [px, 4.5, pz], [px + 1.5, 11.0, pz + 1.5], {
            "north": uv_pil, "south": uv_pil, "east": uv_pil, "west": uv_pil,
            "up": uv_ledge, "down": uv_ledge,
        }, skip_faces=("up", "down"))
        bx, bz = px - 0.25, pz - 0.25
        b.add_box(f"pilaster_base_{idx}", [bx, 3.5, bz], [bx + 2.0, 4.5, bz + 2.0], {
            "north": uv_pcap, "south": uv_pcap, "east": uv_pcap, "west": uv_pcap,
            "up": uv_ledge, "down": uv_ledge,
        }, skip_faces=("down",))
        b.add_box(f"pilaster_cap_{idx}", [bx, 11.0, bz], [bx + 2.0, 12.0, bz + 2.0], {
            "north": uv_pcap, "south": uv_pcap, "east": uv_pcap, "west": uv_pcap,
            "up": uv_ledge, "down": uv_ledge,
        }, skip_faces=("up",))

    # 3. Tier 3 — Stepped Classical Stone Cornice, Carved Dentil Frieze & Shallow Recessed Top (y=12.0..16.0)
    uv_neck = _uv_px(*r_neck)
    b.add_box("cornice_neck", [2.25, 12.0, 2.25], [13.75, 13.0, 13.75], {
        "north": uv_neck, "south": uv_neck, "east": uv_neck, "west": uv_neck,
        "up": uv_ledge, "down": uv_ledge,
    }, skip_faces=("up",))

    uv_dent = _uv_px(*r_dentil)
    b.add_box("cornice_frieze", [1.75, 13.0, 1.75], [14.25, 14.5, 14.25], {
        "north": uv_dent, "south": uv_dent, "east": uv_dent, "west": uv_dent,
        "up": uv_ledge, "down": uv_ledge,
    })

    uv_cs_long = _uv_px(*r_cornice_side)
    uv_cs_mid = sub_uv(r_cornice_side, 20, 3, 4, 0)
    uv_cs_end = sub_uv(r_cornice_side, 4, 3, 0, 0)
    uv_ct_long = _uv_px(*r_cornice_top)
    uv_ct_mid = sub_uv(r_cornice_top, 20, 4, 4, 0)

    b.add_box("cornice_lip_n", [1.0, 14.5, 1.0], [15.0, 16.0, 3.0], {
        "north": uv_cs_long, "south": uv_cs_long, "east": uv_cs_end, "west": uv_cs_end,
        "up": uv_ct_long, "down": uv_ledge,
    })
    b.add_box("cornice_lip_s", [1.0, 14.5, 13.0], [15.0, 16.0, 15.0], {
        "north": uv_cs_long, "south": uv_cs_long, "east": uv_cs_end, "west": uv_cs_end,
        "up": uv_ct_long, "down": uv_ledge,
    }, face_rotations={"up": 180})
    b.add_box("cornice_lip_w", [1.0, 14.5, 3.0], [3.0, 16.0, 13.0], {
        "east": uv_cs_mid, "west": uv_cs_mid,
        "up": uv_ct_mid, "down": uv_ledge,
    }, face_rotations={"up": 270}, skip_faces=("north", "south"))
    b.add_box("cornice_lip_e", [13.0, 14.5, 3.0], [15.0, 16.0, 13.0], {
        "east": uv_cs_mid, "west": uv_cs_mid,
        "up": uv_ct_mid, "down": uv_ledge,
    }, face_rotations={"up": 90}, skip_faces=("north", "south"))

    # Recessed Still Mirror / Carved Stone Top Surface (y=15.1 inside y=16.0 stone crown)
    uv_pool = _uv_px(*r_basin)
    b.add_box("mirror_pool", [3.0, 14.5, 3.0], [13.0, 15.1, 13.0], {
        "up": uv_pool,
    }, skip_faces=("north", "south", "east", "west", "down"))

    # 4. State-Specific Crown Details:
    # - SEALED (state=0): quiet dark-obsidian diamond core hovering cleanly above the solemn stone altar
    # - ACTIVE (state=1): completely clean unadorned stone pedestal (boss & BER aura shine above it!)
    # - DORMANT (state=2): clean weathered stone pedestal
    if mode == "sealed":
        uv_cc = sub_uv(PX_CRYSTAL_CORE, 5, 5, 0, 0)
        uv_ct2 = sub_uv(PX_CRYSTAL_TIP, 3, 3, 0, 0)
        uv_ct1 = sub_uv(PX_CRYSTAL_TIP, 2, 2, 0, 0)
        b.add_box("spiegel_gem_waist", [6.8, 17.6, 6.8], [9.2, 20.2, 9.2], uv_cc,
                  rot_axis="y", rot_angle=45.0, rot_origin=[8.0, 18.9, 8.0])
        b.add_box("spiegel_gem_up1", [7.2, 20.2, 7.2], [8.8, 21.6, 8.8], uv_ct2,
                  rot_axis="y", rot_angle=45.0, rot_origin=[8.0, 20.9, 8.0], skip_faces=("down",))
        b.add_box("spiegel_gem_up2", [7.6, 21.6, 7.6], [8.4, 22.6, 8.4], uv_ct1,
                  rot_axis="y", rot_angle=45.0, rot_origin=[8.0, 22.1, 8.0], skip_faces=("down",))
        b.add_box("spiegel_gem_dn1", [7.2, 16.2, 7.2], [8.8, 17.6, 8.8], uv_ct2,
                  rot_axis="y", rot_angle=45.0, rot_origin=[8.0, 16.9, 8.0], skip_faces=("up",))
        b.add_box("spiegel_gem_dn2", [7.6, 15.3, 7.6], [8.4, 16.2, 8.4], uv_ct1,
                  rot_axis="y", rot_angle=45.0, rot_origin=[8.0, 15.75, 8.0], skip_faces=("up",))

    return b.build_dict()


def generate_spiegel_pedestal() -> None:
    generate_pedestal_atlas()
    targets = [
        ("sealed", PEDESTAL_SEALED_JSON),
        ("active", PEDESTAL_ACTIVE_JSON),
        ("dormant", PEDESTAL_DORMANT_JSON),
    ]
    for mode, out_path in targets:
        data = build_pedestal_model(mode)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
        report = validate_model(out_path)
        if report["errors"]:
            raise RuntimeError(f"Invalid 3D pedestal model {out_path.name}: {report['errors']}")
    print("[PASS] 3-state bespoke 3D spiegel_pedestal models & 64x64 proportional UV atlas validated")


# ==============================================================================
# 3. ANIME-FAITHFUL FRIEREN ECHO 64x64 SLIM SKIN (Alex UV)
# ==============================================================================

def generate_frieren_echo_skin() -> None:
    c = PixelCanvas(64, 64, bg=(0, 0, 0, 0))

    # Clean-room Frieren palette (pale water-mirror silver-white hair, white/gold coat, dark mantle & tights)
    HAIR_SH = _rgba("#A5B0C7")
    HAIR_MD = _rgba("#D3DCEB")
    HAIR_HI = _rgba("#EFF5FF")
    HAIR_SP = _rgba("#FFFFFF")

    SKIN_SH = _rgba("#DEC3BA")
    SKIN_MD = _rgba("#F2DED6")
    SKIN_HI = _rgba("#FAF0EC")

    EYE_OUT = _rgba("#364552")
    EYE_MID = _rgba("#67A89E")   # Frieren serene pale teal-green eyes
    EYE_HI = _rgba("#BCECE0")
    EYE_WHT = _rgba("#F7FCFA")
    EARRING_RED = _rgba("#C9284B")

    COAT_SH = _rgba("#BDC6D9")
    COAT_MD = _rgba("#E4EAF5")
    COAT_HI = _rgba("#F7FAFF")
    GOLD_D = _rgba("#9E681E")
    GOLD_M = _rgba("#E0AE3B")
    GOLD_L = _rgba("#FCE07C")

    SCARF_D = _rgba("#2A2C40")
    SCARF_M = _rgba("#464B66")
    TIGHTS_D = _rgba("#202230")
    TIGHTS_M = _rgba("#31354A")
    BOOT_D = _rgba("#4A2B1D")
    BOOT_M = _rgba("#734530")
    BOOT_L = _rgba("#996245")

    def box(x: int, y: int, w: int, h: int, col) -> None:
        c.fill_rect(x, y, w, h, col)

    # --- HEAD BASE (8x8x8 at 0..32, 0..16) ---
    # Top (8,0,8,8), Bottom (16,0,8,8), Right (0,8,8,8), Front (8,8,8,8), Left (16,8,8,8), Back (24,8,8,8)
    box(8, 0, 8, 8, HAIR_HI)
    for x in range(8, 16):
        c.px(x, 0, HAIR_MD)
        c.px(x, 7, HAIR_MD)
    c.fill_rect(11, 1, 2, 6, HAIR_SP)  # center hair part highlight

    box(16, 0, 8, 8, SKIN_SH)  # chin underside

    # Face front (8..15, 8..15)
    box(8, 8, 8, 8, SKIN_MD)
    box(8, 8, 8, 2, HAIR_HI)  # forehead bangs base
    c.px(8, 10, HAIR_MD); c.px(9, 10, HAIR_HI); c.px(11, 10, HAIR_HI); c.px(12, 10, HAIR_MD); c.px(14, 10, HAIR_HI); c.px(15, 10, HAIR_MD)
    c.px(8, 11, HAIR_SH); c.px(15, 11, HAIR_SH)  # side face-framing hair locks
    # Serene Frieren eyes (y=12..13)
    c.px(9, 12, EYE_OUT); c.px(10, 12, EYE_OUT)
    c.px(13, 12, EYE_OUT); c.px(14, 12, EYE_OUT)
    c.px(9, 13, EYE_WHT); c.px(10, 13, EYE_MID)
    c.px(13, 13, EYE_MID); c.px(14, 13, EYE_WHT)
    c.px(10, 12, EYE_HI); c.px(13, 12, EYE_HI)
    # Subtle cheeks & calm mouth
    c.px(9, 14, SKIN_HI); c.px(14, 14, SKIN_HI)
    c.px(11, 14, SKIN_SH); c.px(12, 14, SKIN_SH)

    # Head Right (0..7, 8..15) & Left (16..23, 8..15) — hair + subtle elf ear & red drop earring!
    for base_x in (0, 16):
        box(base_x, 8, 8, 8, HAIR_MD)
        box(base_x, 8, 8, 3, HAIR_HI)
        # Subtle ear + crimson earring
        ex = base_x + 3 if base_x == 0 else base_x + 4
        c.px(ex, 12, SKIN_MD); c.px(ex, 13, SKIN_SH); c.px(ex, 14, EARRING_RED)
        # Hair shading streaks
        for sy in range(10, 16):
            c.px(base_x + (1 if base_x == 0 else 6), sy, HAIR_SH)

    # Head Back (24..31, 8..15) — parted silver hair & twin-tail ties
    box(24, 8, 8, 8, HAIR_MD)
    box(24, 8, 8, 3, HAIR_HI)
    c.fill_rect(27, 8, 2, 8, HAIR_SH)  # clean center back part
    # Twin-tail ribbons on back corners
    c.px(25, 11, GOLD_M); c.px(30, 11, GOLD_M)

    # --- HEAD HAT OVERLAY (32..64, 0..16) — Sculpted bangs & signature Frieren Twin-Tails! ---
    # Front bangs overlay (40..47, 8..15)
    box(40, 8, 8, 2, HAIR_HI)
    c.px(40, 10, HAIR_MD); c.px(41, 10, HAIR_SP); c.px(43, 10, HAIR_HI); c.px(44, 10, HAIR_SP); c.px(46, 10, HAIR_HI); c.px(47, 10, HAIR_MD)
    c.px(40, 11, HAIR_MD); c.px(47, 11, HAIR_MD)
    c.px(40, 12, HAIR_SH); c.px(47, 12, HAIR_SH)
    # Side twin-tail volume on hat sides (32..39, 8..15 and 48..55, 8..15)
    for ox in (32, 48):
        box(ox + 1, 9, 3, 6, HAIR_HI)
        box(ox + 2, 10, 2, 5, HAIR_MD)
        c.px(ox + 2, 11, GOLD_L)  # gold hair band glint
        c.px(ox + 1, 15, HAIR_SH)
        c.px(ox + 2, 15, HAIR_SH)
    # Top hair sheen (40..47, 0..7)
    box(40, 1, 8, 2, HAIR_SP)
    # Back twin-tails cascading down (56..63, 8..15)
    box(56, 9, 3, 7, HAIR_HI)
    box(61, 9, 3, 7, HAIR_HI)
    box(57, 11, 2, 5, HAIR_MD)
    box(61, 11, 2, 5, HAIR_MD)
    c.px(57, 10, GOLD_M); c.px(62, 10, GOLD_M)

    # --- TORSO (16..40, 16..32) — Striped navy/white under-tunic + White & Gold Mage Coat ---
    # Top (20,16,8,4), Bottom (28,16,8,4), Right (16,20,4,12), Front (20,20,8,12), Left (28,20,4,12), Back (32,20,8,12)
    box(20, 16, 8, 4, COAT_HI)
    box(28, 16, 8, 4, COAT_SH)
    # Front (20..27, 20..31)
    box(20, 20, 8, 12, COAT_MD)
    box(20, 20, 8, 3, SCARF_M)   # iconic cape/scarf collar
    box(21, 20, 6, 1, SCARF_D)
    c.px(23, 22, GOLD_L); c.px(24, 22, GOLD_M)  # gold collar clasp
    # Vertical antique-gold trim stripes down coat front
    for y in range(23, 32):
        c.px(22, y, GOLD_M if y % 2 == 0 else GOLD_L)
        c.px(25, y, GOLD_M if y % 2 == 0 else GOLD_L)
        c.px(23, y, COAT_HI); c.px(24, y, COAT_HI)
    # Gold waist belt & hem border
    box(20, 27, 8, 1, GOLD_D)
    box(21, 27, 6, 1, GOLD_M)
    c.px(23, 27, GOLD_L); c.px(24, 27, GOLD_L)
    box(20, 31, 8, 1, GOLD_M)
    # Sides & Back of coat
    box(16, 20, 4, 12, COAT_SH); box(16, 20, 4, 3, SCARF_D); box(16, 27, 4, 1, GOLD_D); box(16, 31, 4, 1, GOLD_M)
    box(28, 20, 4, 12, COAT_SH); box(28, 20, 4, 3, SCARF_D); box(28, 27, 4, 1, GOLD_D); box(28, 31, 4, 1, GOLD_M)
    box(32, 20, 8, 12, COAT_MD); box(32, 20, 8, 4, SCARF_M); box(32, 24, 8, 1, GOLD_M); box(32, 31, 8, 1, GOLD_M)
    # Torso Overlay (Jacket / Flowing Cape Shoulder Mantle + Back Twin-Tail Tips, y=32..48)
    box(20, 36, 8, 3, COAT_HI); box(20, 39, 8, 1, GOLD_L)
    c.px(23, 38, GOLD_D); c.px(24, 38, GOLD_L)
    box(32, 36, 8, 4, COAT_HI); box(32, 40, 8, 1, GOLD_M)
    # Cascading twin-tail tips over back shoulders
    box(32, 36, 2, 5, HAIR_HI); box(38, 36, 2, 5, HAIR_HI)
    c.px(32, 41, HAIR_MD); c.px(39, 41, HAIR_MD)

    # --- SLIM ARMS (3x12x4 — Right Arm at 40..54, 16..32; Left Arm at 32..46, 48..64) ---
    def paint_slim_arm(ax: int, ay: int, ov_x: int, ov_y: int) -> None:
        # Top (ax+4, ay, 3, 4), Bottom (ax+7, ay, 3, 4)
        box(ax + 4, ay, 3, 4, COAT_HI)
        box(ax + 7, ay, 3, 4, SKIN_MD)
        # Sides + Front + Back (width 4+3+4+3 = 14, height 12 at ay+4)
        box(ax, ay + 4, 14, 9, COAT_MD)
        box(ax, ay + 4, 14, 2, COAT_HI)       # white mantle shoulder
        box(ax, ay + 12, 14, 1, GOLD_M)       # crisp antique-gold cuff
        box(ax, ay + 13, 14, 3, SKIN_MD)      # pale elven hands
        box(ax, ay + 15, 14, 1, SKIN_SH)
        # Overlay cuff trim
        box(ov_x, ov_y + 11, 14, 2, COAT_HI)
        box(ov_x, ov_y + 12, 14, 1, GOLD_L)

    paint_slim_arm(40, 16, 40, 32)
    paint_slim_arm(32, 48, 48, 48)

    # --- LEGS (4x12x4 — Right Leg at 0..16, 16..32; Left Leg at 16..32, 48..64) ---
    def paint_leg(lx: int, ly: int, ov_x: int, ov_y: int) -> None:
        box(lx + 4, ly, 4, 4, COAT_SH)
        box(lx + 8, ly, 4, 4, BOOT_D)
        # Upper skirt hem (y=0..2), dark charcoal tights (y=3..7), brown traveler boots (y=8..11)
        box(lx, ly + 4, 16, 3, COAT_MD)
        box(lx, ly + 6, 16, 1, GOLD_M)
        box(lx, ly + 7, 16, 5, TIGHTS_M)
        for sx in range(lx, lx + 16, 4):
            c.fill_rect(sx, ly + 7, 1, 5, TIGHTS_D)
        box(lx, ly + 12, 16, 4, BOOT_M)
        box(lx, ly + 12, 16, 1, BOOT_L)
        box(lx, ly + 15, 16, 1, BOOT_D)
        # Overlay pleated white-and-gold mage coat skirt flare
        box(ov_x, ov_y + 4, 16, 4, COAT_HI)
        box(ov_x, ov_y + 7, 16, 1, GOLD_L)

    paint_leg(0, 16, 0, 32)
    paint_leg(16, 48, 0, 48)

    c.binarize_alpha(128)
    FRIEREN_ECHO_SKIN_PATH.parent.mkdir(parents=True, exist_ok=True)
    c.save(FRIEREN_ECHO_SKIN_PATH)
    print(f"[PASS] Anime-faithful 64x64 slim frieren_echo.png written")


# ==============================================================================
# 4. STUDIO 32x32 16-BIT ITEM SPRITES (spiegel_shard & first_class_privilege)
# ==============================================================================

def generate_spiegel_shard_sprite() -> None:
    """Studio 32x32 multi-faceted cut amethyst & liquid-silver mirror crystal shard."""
    c = PixelCanvas(32, 32)
    P = {
        "O": _rgba("#190B2E"),  # colored deep violet ink outline
        "A0": _rgba("#3B1868"), # deep amethyst shadow
        "A1": _rgba("#6B2EB2"), # royal amethyst
        "A2": _rgba("#A45EEB"), # bright amethyst
        "A3": _rgba("#DDB8FF"), # pale lavender-crystal highlight
        "S0": _rgba("#465978"), # cool mirror silver shadow
        "S1": _rgba("#86A0C4"), # liquid mirror silver
        "S2": _rgba("#CDE2F5"), # bright mirror sheen
        "W": _rgba("#F5FAFF"),  # diamond specular white
        "C1": _rgba("#4DC5F5"), # arcane water-mirror cyan core
        "C2": _rgba("#A8F0FF"), # cyan glint
        "G1": _rgba("#E5A832"), # delicate antique gold inlay
        "G2": _rgba("#FFF0A0"), # gold spark
    }

    # Sleek tapered hexagonal prism shard angled 40 deg from bottom-left (6,26) to sharp top-right tip (26,5)
    for y in range(3, 29):
        for x in range(3, 29):
            dx = (x - 15.8)
            dy = (y - 16.0)
            u = (dx * 0.72 - dy * 0.69) / 13.8   # +1 = sharp upper-right tip, -1 = tapered lower-left base
            v = (dx * 0.69 + dy * 0.72) / 6.2    # -1 = top-left lit facet, +1 = bottom-right shadow facet

            if u < -0.92 or u > 0.98:
                continue
            # Taper sharply to crystal points at both ends (broader at u=-0.10, razor-tipped at u=+0.98)
            if u >= -0.10:
                half_w = (1.0 - (u + 0.10) / 1.10) * 1.05
            else:
                half_w = (1.0 - (-0.10 - u) / 0.88) * 1.05
            if abs(v) > half_w:
                continue

            # 4 crisp cut-crystal longitudinal bevel planes
            if v < -half_w * 0.42:
                # Top-left liquid-silver lit bevel
                if u > 0.45:
                    col = P["W"] if v < -half_w * 0.62 else P["S2"]
                elif u > -0.25:
                    col = P["S2"] if (u > 0.05) else P["S1"]
                else:
                    col = P["S1"]
            elif v < half_w * 0.08:
                # Central bright prism facet with water-mirror cyan heart
                if abs(u - 0.14) < 0.24 and abs(v + 0.14) < 0.26:
                    col = P["W"] if abs(u - 0.16) < 0.09 else P["C2"]
                elif abs(u - 0.12) < 0.38 and abs(v + 0.12) < 0.36:
                    col = P["C1"]
                elif u > 0.35:
                    col = P["A3"]
                elif u > -0.30:
                    col = P["A2"]
                else:
                    col = P["A1"]
            elif v < half_w * 0.56:
                # Royal amethyst mid-shadow facet
                col = P["A2"] if u > 0.42 else (P["A1"] if u > -0.35 else P["A0"])
            else:
                # Deep lower-right crystalline shadow
                col = P["A0"]

            # Delicate 1px diagonal gold filigree collar clasp near lower-third base (u around -0.40)
            if abs(u + 0.38) < 0.065 and abs(v) < half_w * 0.86:
                col = P["G2"] if v < -0.15 else P["G1"]

            c.px(x, y, col)

    # Secondary smaller twin crystal splinter tucked cleanly against lower-right flank
    for y in range(17, 29):
        for x in range(16, 28):
            dx, dy = x - 21.8, y - 22.8
            u = (dx * 0.48 - dy * 0.88) / 5.8
            v = (dx * 0.88 + dy * 0.48) / 2.6
            if -0.82 <= u <= 0.92 and abs(v) <= (1.0 - abs(u) * 0.88):
                if c.img.getpixel((x, y))[3] == 0:
                    c.px(x, y, P["S2"] if v < -0.12 else (P["A2"] if v < 0.32 else P["A0"]))

    # Crisp 1px colored outline + hand-placed diamond ridge glints
    c.add_outline(P["O"])
    c.px(24, 6, P["W"]); c.px(23, 7, P["W"]); c.px(22, 8, P["S2"])
    c.px(16, 13, P["W"]); c.px(17, 13, P["C2"])
    # Subtle 2x2 diamond mirror spark in upper-left negative space (0 orphans)
    c.px(7, 8, P["S2"]); c.px(8, 8, P["C2"]); c.px(7, 9, P["A3"]); c.px(8, 9, P["W"])

    c.binarize_alpha(128)
    c.clean_orphans()
    SHARD_TEX_PATH.parent.mkdir(parents=True, exist_ok=True)
    c.save(SHARD_TEX_PATH)


def generate_first_class_privilege_sprite() -> None:
    """Studio 32x32 First-Class Mage Privilege golden medallion emblem (CMA badge + amethyst-cyan core)."""
    c = PixelCanvas(32, 32)
    P = {
        "O": _rgba("#3B1B0C"),   # warm dark bronze-ink outline
        "G0": _rgba("#7A3E12"),  # antique gold deep shadow
        "G1": _rgba("#BA741C"),  # antique gold mid
        "G2": _rgba("#EBB838"),  # bright ceremonial gold
        "G3": _rgba("#FFF099"),  # sunlit gold specular
        "G4": _rgba("#FFFBE0"),  # pure gold glint
        "R0": _rgba("#540C24"),  # royal crimson-plum ribbon dark
        "R1": _rgba("#9E1C46"),  # royal crimson-plum mid
        "R2": _rgba("#DE3E6B"),  # lit ribbon highlight
        "V0": _rgba("#211240"),  # deep obsidian-amethyst recess
        "V1": _rgba("#52268E"),  # royal amethyst
        "V2": _rgba("#9652DE"),  # bright amethyst
        "V3": _rgba("#D9B2FF"),  # lavender specular
        "C1": _rgba("#35A8EB"),  # ordinary magic cyan glow
        "C2": _rgba("#9EF0FF"),  # bright cyan core
        "W": _rgba("#F5FFFF"),   # star center white
    }

    # 1. Top Royal Crimson-Plum Ribbon Clasp & Suspension Loop (y=3..9)
    for y in range(3, 8):
        for x in range(13, 19):
            if y == 3 and x in (13, 18):
                continue
            if y in (4, 5) and x in (15, 16):
                continue  # crisp central suspension ring hole
            c.px(x, y, P["G3"] if (x < 16 and y < 6) else P["G1"])
    # Ribbon wings flanking clasp
    for y in range(7, 11):
        span = 5 + (y - 7)
        for x in range(16 - span, 16 + span):
            if abs(x - 15.5) > 2.2:
                col = P["R2"] if (x < 15 and y <= 8) else (P["R1"] if y < 10 else P["R0"])
                c.px(x, y, col)

    # 2. Outer Ornate Golden Medallion Ring & Laurel Crest (centered at 15.5, 18.0, radius 10.6)
    cx, cy = 15.5, 18.0
    for y in range(7, 30):
        for x in range(4, 28):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            # Subtle scalloped 8-point ceremonial laurel outer profile
            scallop = 0.55 * math.cos(ang * 8.0)
            outer_r = 10.2 + scallop
            if r > outer_r:
                continue

            if r >= 7.6:
                # Beveled antique-gold laurel ring (top-left 45-deg light)
                lit = -(dx * 0.707 + dy * 0.707) / max(1.0, r)
                if r >= outer_r - 1.1:
                    col = P["G3"] if lit > 0.25 else (P["G2"] if lit > -0.2 else P["G0"])
                elif r >= 8.5:
                    col = P["G3"] if lit > 0.35 else (P["G2"] if lit > -0.15 else P["G1"])
                else:
                    col = P["G0"] if lit > 0.1 else P["G2"]  # inner bevel shadow
                c.px(x, y, col)
            elif r >= 6.4:
                # Recessed obsidian-amethyst inner ring channel
                c.px(x, y, P["V0"] if (dx + dy) < 0 else P["V1"])
            else:
                # Faceted hexagonal Water-Mirror & Ordinary Magic Star Emblem core
                hex_d = max(abs(dy), abs(dx) * 0.866 + abs(dy) * 0.5)
                star_cross = min(abs(dx), abs(dy))
                star_diag = min(abs(dx - dy), abs(dx + dy)) * 0.707
                if r < 1.65:
                    col = P["W"]
                elif star_cross < 1.05 and r < 5.8:
                    col = P["C2"] if r < 3.6 else P["G3"]
                elif star_diag < 0.95 and r < 4.5:
                    col = P["C1"] if r < 3.0 else P["V3"]
                elif hex_d < 4.8:
                    col = P["V2"] if (dx + dy) < 0 else P["V1"]
                else:
                    col = P["V0"]
                c.px(x, y, col)

    # 3. Bottom Gold Finial Tear-Drop Crest (flush at y=28..29)
    for x in (14, 15, 16, 17):
        c.px(x, 28, P["G2"] if x < 16 else P["G1"])
    c.px(15, 29, P["G3"]); c.px(16, 29, P["G1"])

    # 4. Crisp 1px warm bronze outline + top-left specular gleam
    c.add_outline(P["O"])
    c.px(9, 11, P["G4"]); c.px(10, 10, P["G4"])
    c.px(15, 17, P["W"]); c.px(16, 17, P["C2"])

    c.binarize_alpha(128)
    c.clean_orphans()
    PRIVILEGE_TEX_PATH.parent.mkdir(parents=True, exist_ok=True)
    c.save(PRIVILEGE_TEX_PATH)


def main() -> int:
    pedestal_only = "--pedestal-only" in sys.argv
    if pedestal_only:
        generate_spiegel_pedestal()
        rep = inspect_texture(PEDESTAL_TEX_PATH, category="uv_atlas")
        print(f"[QA] spiegel_pedestal.png: status={rep.get('status')} size={rep.get('width')}x{rep.get('height')} colors={rep.get('colors')} semi_alpha={rep.get('semi_transparent_pixels')} errors={rep.get('errors')}")
        return 1 if rep.get("errors") else 0

    if "--regen-legacy-core" in sys.argv:
        generate_spiegel_core()
    else:
        print("[SKIP] Skipping legacy GeckoLib spiegel_core (replaced by spiegel_core_sdf; pass --regen-legacy-core to emit)")
    generate_spiegel_pedestal()
    if "--regen-frieren-skin" in sys.argv or not FRIEREN_ECHO_SKIN_PATH.is_file():
        generate_frieren_echo_skin()
    else:
        print(f"[SKIP] Preserving custom {FRIEREN_ECHO_SKIN_PATH.name} (pass --regen-frieren-skin to overwrite)")
    generate_spiegel_shard_sprite()
    generate_first_class_privilege_sprite()

    # Run automated pixel_art_kit QA on every generated texture
    for label, path, cat in [
        ("spiegel_shard.png", SHARD_TEX_PATH, "item"),
        ("first_class_privilege.png", PRIVILEGE_TEX_PATH, "item"),
        ("spiegel_pedestal.png", PEDESTAL_TEX_PATH, "uv_atlas"),
    ]:
        rep = inspect_texture(path, category=cat)
        print(f"[QA] {label}: status={rep.get('status')} size={rep.get('width')}x{rep.get('height')} colors={rep.get('colors')} semi_alpha={rep.get('semi_transparent_pixels')} orphans={rep.get('orphan_pixels')} errors={rep.get('errors')}")
        if rep.get("errors"):
            return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Clean-Room Anime-Faithful GeckoLib 4 Asset Generator for Qual, Elder Sage of Corruption
(Zoltraak: Cinematic Edition — NeoForge 1.21.1 & Forge 1.20.1).

Generates:
  1. src/main/resources/assets/zoltraak_cinematic/geo/entity/qual_boss.geo.json
     - 94 strict integer-UV sculpted cubes across 27 articulated bones (preserving "head"
       for QualBossModel.java dynamic pitch/yaw tracking).
  2. src/main/resources/assets/zoltraak_cinematic/animations/entity/qual_boss.animation.json
     - 6 fluid multi-keyframe GeckoLib 4 clips (idle, fly, cast_beam, cast_barrage,
       cast_charge, death) matching QualBossEntity.java 1:1.
  3. src/main/resources/assets/zoltraak_cinematic/textures/entity/qual_boss.png (256x256 RGBA)
     - 16-bit cel-shaded anime palette: warm ash-taupe skin, cloud-white shaggy fur mantle
       & cuffs, pale straw-cream hair flares/back mane & giant cascading beard, short banded
       khaki-brown outward horns, bone-patterned demon visage & wide shark grin, asymmetric
       right stitched scars / left black tribal stripes & gold-ochre bands, crimson claws,
       drilled bone-fang garland, dark iron hip/thigh chains, and matte charcoal bell robe.
  4. src/main/resources/assets/zoltraak_cinematic/textures/entity/qual_boss_glowmask.png (256x256)
     - Restrained emissive mask (eyes + casting palm specks only, strictly (0,0,0,0) outside).
  5. qual_boss.bbmodel (Blockbench Bedrock 4.10 source file at repository root).

Usage:
  python tools/generate_qual_assets.py
"""

from __future__ import annotations

import base64
import io
import json
import math
import uuid
from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence, Tuple

from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
GEO_PATH = REPO_ROOT / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "geo" / "entity" / "qual_boss.geo.json"
ANIM_PATH = REPO_ROOT / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "animations" / "entity" / "qual_boss.animation.json"
TEX_PATH = REPO_ROOT / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "textures" / "entity" / "qual_boss.png"
GLOW_PATH = REPO_ROOT / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "textures" / "entity" / "qual_boss_glowmask.png"
BBMODEL_PATH = REPO_ROOT / "qual_boss.bbmodel"

ATLAS_W = 256
ATLAS_H = 256


# ==============================================================================
# 1. ANIME-ACCURATE PALETTES (Smooth Low-Noise 16-Bit Cel Ramps)
# ==============================================================================

def _rgba(hex_str: str, a: int = 255) -> Tuple[int, int, int, int]:
    h = hex_str.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


SKIN_R = [_rgba("#332C2A"), _rgba("#4A413D"), _rgba("#635752"), _rgba("#756862"), _rgba("#887A73")]
FUR_R = [_rgba("#9E998B"), _rgba("#BFBAAB"), _rgba("#DBD7C6"), _rgba("#EDE9D9"), _rgba("#F7F4E9")]
HAIR_R = [_rgba("#7D7556"), _rgba("#A69C75"), _rgba("#C9BF96"), _rgba("#E0D7AE"), _rgba("#F2EBC9")]
ROBE_R = [_rgba("#18181D"), _rgba("#25252B"), _rgba("#33333A"), _rgba("#404048"), _rgba("#4D4D56")]
HORN_R = [_rgba("#332C24"), _rgba("#594F41"), _rgba("#827560"), _rgba("#A69880"), _rgba("#C0B39A")]

INK_BLACK = _rgba("#1C1716")
SCAR_THREAD = _rgba("#181312")
SCAR_FLESH = _rgba("#4A3D39")
OCHRE = (_rgba("#73521A"), _rgba("#AC7E2D"), _rgba("#D4A64A"))
CRIMSON_CLAW = (_rgba("#52131C"), _rgba("#8A2433"), _rgba("#C23A4D"))
FANG_BONE = (_rgba("#ADA48E"), _rgba("#D4CCB7"), _rgba("#F0E9D6"))
IRON_DARK = (_rgba("#1F2026"), _rgba("#3D404A"), _rgba("#656A78"), _rgba("#9197A8"))
MASK_PALE = _rgba("#DDD5C3")
MASK_DARK = _rgba("#382F2D")
MASK_MOUTH = _rgba("#181212")


# ==============================================================================
# 2. BONE HIERARCHY (27 Bones — Preserves "head" for QualBossModel.java)
# ==============================================================================

BONES: List[Dict[str, Any]] = [
    {"name": "root", "pivot": [0, 0, 0]},
    {"name": "body", "parent": "root", "pivot": [0, 20, 0]},
    {"name": "torso", "parent": "body", "pivot": [0, 20, 0]},
    {"name": "fur_mantle", "parent": "torso", "pivot": [0, 34, 0]},
    {"name": "head", "parent": "torso", "pivot": [0, 38, -1]},
    {"name": "beard_upper", "parent": "head", "pivot": [0, 37, -4]},
    {"name": "beard_mid", "parent": "beard_upper", "pivot": [0, 29, -5]},
    {"name": "beard_lower", "parent": "beard_mid", "pivot": [0, 22, -5]},
    {"name": "horn_left", "parent": "head", "pivot": [4, 44, -1]},
    {"name": "horn_right", "parent": "head", "pivot": [-4, 44, -1]},
    {"name": "mane_upper", "parent": "head", "pivot": [0, 43, 2]},
    {"name": "mane_mid", "parent": "mane_upper", "pivot": [0, 33, 4]},
    {"name": "mane_lower", "parent": "mane_mid", "pivot": [0, 22, 5]},
    {"name": "left_arm", "parent": "torso", "pivot": [10, 33, 0]},
    {"name": "left_forearm", "parent": "left_arm", "pivot": [12, 24, 0]},
    {"name": "left_hand", "parent": "left_forearm", "pivot": [13, 17, 0]},
    {"name": "right_arm", "parent": "torso", "pivot": [-10, 33, 0]},
    {"name": "right_forearm", "parent": "right_arm", "pivot": [-12, 24, 0]},
    {"name": "right_hand", "parent": "right_forearm", "pivot": [-13, 17, 0]},
    {"name": "waist_sash", "parent": "torso", "pivot": [0, 20, 0]},
    {"name": "hip_chain", "parent": "waist_sash", "pivot": [5, 18, -6]},
    {"name": "robe_front", "parent": "body", "pivot": [0, 20, -4]},
    {"name": "robe_back", "parent": "body", "pivot": [0, 20, 4]},
    {"name": "robe_left", "parent": "body", "pivot": [6, 20, 0]},
    {"name": "robe_right", "parent": "body", "pivot": [-6, 20, 0]},
    {"name": "left_leg", "parent": "body", "pivot": [3, 18, 0]},
    {"name": "right_leg", "parent": "body", "pivot": [-3, 18, 0]},
]


def _make_cube(
    name: str,
    parent: str,
    mat: str,
    origin: Sequence[float],
    size: Sequence[int],
    rotation: Optional[Sequence[float]] = None,
    pivot: Optional[Sequence[float]] = None,
    inflate: float = 0.0,
) -> Dict[str, Any]:
    sx, sy, sz = int(size[0]), int(size[1]), int(size[2])
    if sx < 1 or sy < 1 or sz < 1:
        raise ValueError(f"Cube {name} must have integer dimensions >= 1")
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
    if abs(inflate) > 1e-4:
        c["inflate"] = round(float(inflate), 3)
    return c


def _mirror_cube(c: Dict[str, Any], old_tok: str, new_tok: str, new_parent: str) -> Dict[str, Any]:
    ox, oy, oz = c["origin"]
    sx, sy, sz = c["size"]
    mc: Dict[str, Any] = {
        "name": c["name"].replace(old_tok, new_tok, 1),
        "parent": new_parent,
        "mat": c["mat"],
        "origin": [round(-(ox + sx), 3), oy, oz],
        "size": [sx, sy, sz],
    }
    if "rotation" in c:
        rx, ry, rz = c["rotation"]
        mc["rotation"] = [rx, round(-ry, 2), round(-rz, 2)]
    if "pivot" in c:
        px, py, pz = c["pivot"]
        mc["pivot"] = [round(-px, 3), py, pz]
    if "inflate" in c:
        mc["inflate"] = c["inflate"]
    return mc


def _build_short_anime_horn(side: str) -> List[Dict[str, Any]]:
    """Short banded khaki-brown ram horns curving outward & slightly downward above the hair flares."""
    s = 1.0 if side == "left" else -1.0
    parent = f"horn_{side}"
    segs = [
        ((3, 3, 3), (s * 4.0, 44.0, -0.8), (-6, 0, s * 56)),
        ((2, 3, 2), (s * 6.0, 45.2, -0.4), (-10, 0, s * 84)),
        ((2, 3, 2), (s * 8.1, 45.3, 0.1), (-12, 0, s * 108)),
        ((1, 3, 1), (s * 10.0, 44.4, 0.5), (-8, 0, s * 130)),
    ]
    cubes: List[Dict[str, Any]] = []
    for idx, ((w, h, d), (cx, cy, cz), (rx, ry, rz)) in enumerate(segs):
        cubes.append(
            _make_cube(
                f"horn_{side}_{idx}",
                parent,
                f"horn_{idx}",
                [cx - w * 0.5, cy - 0.5, cz - d * 0.5],
                [w, h, d],
                rotation=[rx, ry, rz],
                pivot=[cx, cy, cz],
            )
        )
    return cubes


def build_cubes() -> List[Dict[str, Any]]:
    cubes: List[Dict[str, Any]] = []

    # A. Tall, lean, muscular V-taper torso (asymmetric right scars / left chest tattoos)
    cubes.append(_make_cube("torso_chest", "torso", "skin_chest_asym", [-7, 27, -3], [14, 9, 7]))
    cubes.append(_make_cube("torso_abdomen", "torso", "skin_abs_asym", [-5, 20, -3], [10, 8, 6]))
    cubes.append(_make_cube("torso_lat_l", "torso", "skin_lat_l", [4, 23, -3], [3, 6, 6], rotation=[0, 0, -14], pivot=[6, 28, 0]))
    cubes.append(_make_cube("torso_lat_r", "torso", "skin_lat_r", [-7, 23, -3], [3, 6, 6], rotation=[0, 0, 14], pivot=[-6, 28, 0]))
    cubes.append(_make_cube("torso_neck", "torso", "skin_plain", [-3, 35, -2], [6, 4, 5]))
    cubes.append(_make_cube("torso_trap_l", "torso", "skin_plain", [3, 34, -2], [5, 3, 5], rotation=[0, 0, 16], pivot=[5, 35, 0]))
    cubes.append(_make_cube("torso_trap_r", "torso", "skin_plain", [-8, 34, -2], [5, 3, 5], rotation=[0, 0, -16], pivot=[-5, 35, 0]))

    # B. Wide, rounded shaggy cloud-white fur mantle (leaves open V-front for scars/tattoos/beard)
    cubes.append(_make_cube("fur_back_collar", "fur_mantle", "fur_hi", [-8, 34, 1], [16, 4, 4], rotation=[10, 0, 0], pivot=[0, 36, 3]))
    fur_l_main = _make_cube("fur_shldr_main_l", "fur_mantle", "fur_main", [5, 33, -4], [8, 4, 8], rotation=[2, 0, 12], pivot=[8, 36, 0])
    fur_l_outer = _make_cube("fur_shldr_out_l", "fur_mantle", "fur_tuft", [9.0, 30.5, -3.5], [5, 4, 7], rotation=[2, -4, 12], pivot=[10.0, 34.0, 0.0])
    fur_l_tip = _make_cube("fur_shldr_tip_l", "fur_mantle", "fur_tuft", [11.0, 29.0, -3.0], [3, 4, 5], rotation=[4, -4, 4], pivot=[12.0, 32.5, 0.0])
    fur_l_front = _make_cube("fur_front_l", "fur_mantle", "fur_tuft", [5, 31, -4], [6, 4, 3], rotation=[0, -6, 16], pivot=[8, 35, -3])
    fur_l_back = _make_cube("fur_back_l", "fur_mantle", "fur_main", [3, 29, 2], [9, 6, 3], rotation=[8, 0, -10], pivot=[7, 34, 4])
    for fc in (fur_l_main, fur_l_outer, fur_l_tip, fur_l_front, fur_l_back):
        cubes.append(fc)
        cubes.append(_mirror_cube(fc, "_l", "_r", "fur_mantle"))
    cubes.append(_make_cube("fur_back_center", "fur_mantle", "fur_main", [-6, 29, 2], [12, 6, 3], rotation=[8, 0, 0], pivot=[0, 35, 4]))

    # C. Gaunt demon head (y=38..47) with bone-flame visage, wide shark grin, short horns & hair flares
    cubes.append(_make_cube("head_main", "head", "head_qual_face", [-4, 38, -4], [8, 9, 7]))
    cubes.append(_make_cube("hair_crown", "head", "hair_top", [-4, 46, -3], [8, 2, 7], rotation=[-4, 0, 0], pivot=[0, 46, 0]))
    cubes.append(_make_cube("hair_tuft_c", "head", "hair_lock", [-2, 45, -4], [4, 2, 2], rotation=[-12, 0, 6], pivot=[0, 46, -3]))
    cubes.append(_make_cube("hair_tuft_top", "head", "hair_lock", [-2, 47, -2], [4, 2, 4], rotation=[-14, 0, -6], pivot=[0, 47, 0]))

    hair_flare_l1 = _make_cube("hair_flare1_l", "head", "hair_lock", [4, 41, -1], [6, 3, 3], rotation=[-6, -8, -22], pivot=[4, 43, 0])
    hair_flare_l2 = _make_cube("hair_flare2_l", "head", "hair_lock", [8, 40, -1], [5, 2, 3], rotation=[-4, -10, -14], pivot=[9, 42, 0])
    hair_temple_l = _make_cube("hair_temple_l", "head", "hair_lock", [4, 38, -3], [2, 5, 4], rotation=[4, -6, -12], pivot=[4, 42, -1])
    for hc in (hair_flare_l1, hair_flare_l2, hair_temple_l):
        cubes.append(hc)
        cubes.append(_mirror_cube(hc, "_l", "_r", "head"))

    cubes.extend(_build_short_anime_horn("left"))
    cubes.extend(_build_short_anime_horn("right"))

    # D. Giant tapered straw-cream beard starting cleanly below the shark grin (y=38 -> y=15)
    beard_side_l = _make_cube("beard_side_l", "beard_upper", "hair_lock", [3, 30, -4], [2, 8, 2], rotation=[-2, -6, -10], pivot=[4, 38, -4])
    cubes.append(beard_side_l)
    cubes.append(_mirror_cube(beard_side_l, "_l", "_r", "beard_upper"))
    cubes.append(_make_cube("beard_u_core", "beard_upper", "hair_beard", [-3, 30, -5], [6, 8, 2], rotation=[0, 0, 0], pivot=[0, 38, -4]))
    cubes.append(_make_cube("beard_m_core", "beard_mid", "hair_beard", [-2, 23, -5], [4, 8, 2], rotation=[2, 0, 0], pivot=[0, 30, -5]))
    beard_m_l = _make_cube("beard_m_l", "beard_mid", "hair_lock", [2, 25, -5], [2, 6, 2], rotation=[2, -4, -10], pivot=[3, 30, -5])
    cubes.append(beard_m_l)
    cubes.append(_mirror_cube(beard_m_l, "_l", "_r", "beard_mid"))
    cubes.append(_make_cube("beard_l_core", "beard_lower", "hair_beard_tip", [-2, 19, -5], [4, 5, 2], rotation=[4, 0, 0], pivot=[0, 23, -5]))
    cubes.append(_make_cube("beard_l_tip", "beard_lower", "hair_beard_tip", [-1, 15, -5], [2, 5, 1], rotation=[4, 0, 0], pivot=[0, 19, -5]))

    # E. Wide flowing straw-cream back hair mane (peeking visibly behind waist & inner arms)
    cubes.append(_make_cube("mane_u_core", "mane_upper", "hair_mane", [-7, 32, 3], [14, 12, 3], rotation=[6, 0, 0], pivot=[0, 43, 3]))
    mane_ul = _make_cube("mane_u_l", "mane_upper", "hair_lock", [6, 30, 2], [4, 13, 2], rotation=[4, 0, -14], pivot=[7, 42, 3])
    cubes.append(mane_ul)
    cubes.append(_mirror_cube(mane_ul, "_l", "_r", "mane_upper"))

    cubes.append(_make_cube("mane_m_core", "mane_mid", "hair_mane", [-8, 22, 4], [16, 11, 2], rotation=[4, 0, 0], pivot=[0, 33, 4]))
    mane_ml = _make_cube("mane_m_l", "mane_mid", "hair_lock", [7, 21, 3], [4, 11, 2], rotation=[4, 0, -10], pivot=[8, 32, 4])
    cubes.append(mane_ml)
    cubes.append(_mirror_cube(mane_ml, "_l", "_r", "mane_mid"))

    cubes.append(_make_cube("mane_l_core", "mane_lower", "hair_mane_tip", [-6, 15, 5], [12, 8, 2], rotation=[3, 0, 0], pivot=[0, 22, 5]))
    mane_ll = _make_cube("mane_l_l", "mane_lower", "hair_lock", [5, 17, 4], [3, 7, 2], rotation=[4, 0, -8], pivot=[6, 22, 5])
    cubes.append(mane_ll)
    cubes.append(_mirror_cube(mane_ll, "_l", "_r", "mane_lower"))

    # F. Wide asymmetric bare arms, white fur wrist cuffs & crimson clawed hands
    cubes.append(_make_cube("arm_deltoid_l", "left_arm", "skin_arm_l_tat", [7, 28, -3], [5, 6, 6], rotation=[0, 0, -14], pivot=[10, 33, 0]))
    cubes.append(_make_cube("arm_bicep_l", "left_arm", "skin_bicep_l_tat", [9, 23, -2], [4, 6, 5], rotation=[0, 0, -12], pivot=[11, 29, 0]))
    cubes.append(_make_cube("arm_forearm_l", "left_forearm", "skin_forearm_l_tat", [10, 18, -2], [4, 7, 4], rotation=[-6, 0, -8], pivot=[12, 24, 0]))
    cubes.append(_make_cube("arm_cuff_l", "left_forearm", "fur_cuff", [10, 17, -3], [5, 3, 6], rotation=[-6, 0, -8], pivot=[12, 19, 0]))
    cubes.append(_make_cube("hand_palm_l", "left_hand", "hand_palm", [11, 13, -2], [3, 4, 4]))
    cubes.append(_make_cube("hand_thumb_l", "left_hand", "claw_crimson", [10, 12, -3], [1, 3, 2], rotation=[-26, 0, 20], pivot=[11, 15, -2]))
    cubes.append(_make_cube("hand_claw1_l", "left_hand", "claw_crimson", [12, 9, -2], [1, 4, 1], rotation=[-12, 0, 14], pivot=[12, 13, -2]))
    cubes.append(_make_cube("hand_claw2_l", "left_hand", "claw_crimson", [12, 8, 0], [1, 5, 1], rotation=[0, 0, 14], pivot=[12, 13, 0]))
    cubes.append(_make_cube("hand_claw3_l", "left_hand", "claw_crimson", [12, 9, 1], [1, 4, 1], rotation=[12, 0, 16], pivot=[12, 13, 1]))

    cubes.append(_make_cube("arm_deltoid_r", "right_arm", "skin_plain", [-12, 28, -3], [5, 6, 6], rotation=[0, 0, 14], pivot=[-10, 33, 0]))
    cubes.append(_make_cube("arm_bicep_r", "right_arm", "skin_bicep_r_band", [-13, 23, -2], [4, 6, 5], rotation=[0, 0, 12], pivot=[-11, 29, 0]))
    cubes.append(_make_cube("arm_forearm_r", "right_forearm", "skin_forearm_r_scar", [-14, 18, -2], [4, 7, 4], rotation=[-6, 0, 8], pivot=[-12, 24, 0]))
    cubes.append(_make_cube("arm_cuff_r", "right_forearm", "fur_cuff", [-15, 17, -3], [5, 3, 6], rotation=[-6, 0, 8], pivot=[-12, 19, 0]))
    cubes.append(_make_cube("hand_palm_r", "right_hand", "hand_palm", [-14, 13, -2], [3, 4, 4]))
    cubes.append(_make_cube("hand_thumb_r", "right_hand", "claw_crimson", [-11, 12, -3], [1, 3, 2], rotation=[-26, 0, -20], pivot=[-11, 15, -2]))
    cubes.append(_make_cube("hand_claw1_r", "right_hand", "claw_crimson", [-13, 9, -2], [1, 4, 1], rotation=[-12, 0, -14], pivot=[-12, 13, -2]))
    cubes.append(_make_cube("hand_claw2_r", "right_hand", "claw_crimson", [-13, 8, 0], [1, 5, 1], rotation=[0, 0, -14], pivot=[-12, 13, 0]))
    cubes.append(_make_cube("hand_claw3_r", "right_hand", "claw_crimson", [-13, 9, 1], [1, 4, 1], rotation=[12, 0, -16], pivot=[-12, 13, 1]))

    # G. Bunched matte charcoal waist sash + snug bone-fang garland & hanging left-thigh iron chain
    cubes.append(_make_cube("sash_base", "waist_sash", "robe_matte", [-6, 18, -4], [12, 4, 8]))
    cubes.append(_make_cube("sash_fold_l", "waist_sash", "robe_matte", [-1, 18, -5], [8, 4, 3], rotation=[-6, -6, 10], pivot=[3, 20, -4]))
    cubes.append(_make_cube("sash_fold_r", "waist_sash", "robe_matte", [-7, 19, -5], [8, 4, 3], rotation=[-4, 6, -12], pivot=[-3, 21, -4]))
    cubes.append(_make_cube("sash_back_fold", "waist_sash", "robe_matte", [-7, 18, 2], [14, 5, 3], rotation=[8, 0, 0], pivot=[0, 21, 3]))

    cubes.append(_make_cube("fang_garland_f", "waist_sash", "fang_garland", [-6.0, 15.5, -5.2], [13, 3, 1], rotation=[-10, 0, 7], pivot=[0.0, 18.0, -5.2]))
    cubes.append(_make_cube("fang_garland_r", "waist_sash", "fang_garland", [-7, 17, -5], [1, 3, 9], rotation=[0, 0, 10], pivot=[-6, 18, 0]))
    cubes.append(_make_cube("fang_garland_l", "waist_sash", "fang_garland", [6, 15, -5], [1, 3, 9], rotation=[0, 0, -10], pivot=[6, 17, 0]))
    cubes.append(_make_cube("fang_garland_b", "waist_sash", "fang_garland", [-6, 16, 4], [12, 3, 1], rotation=[8, 0, 0], pivot=[0, 18, 4]))

    cubes.append(_make_cube("hip_chain_diag", "hip_chain", "iron_chain", [-4.0, 17.0, -5.3], [10, 2, 1], rotation=[-10, -4, 13], pivot=[1.0, 18.0, -5.3], inflate=0.15))
    cubes.append(_make_cube("hip_chain_drop", "hip_chain", "iron_chain_v", [4.0, 6.0, -5.3], [2, 12, 1], rotation=[-12, 0, -5], pivot=[5.0, 18.0, -5.3], inflate=0.15))

    # H. Wide, floor-length matte charcoal bell robe + shadowed inner legs
    cubes.append(_make_cube("robe_f_center", "robe_front", "robe_drape", [-5, 0, -4], [10, 19, 2], rotation=[-12, 0, 0], pivot=[0, 19, -4]))
    cubes.append(_make_cube("robe_f_l", "robe_front", "robe_drape", [2, 0, -4], [6, 19, 2], rotation=[-10, -8, -14], pivot=[4, 19, -4]))
    cubes.append(_make_cube("robe_f_r", "robe_front", "robe_drape", [-8, 0, -4], [6, 19, 2], rotation=[-10, 8, 14], pivot=[-4, 19, -4]))

    cubes.append(_make_cube("robe_b_center", "robe_back", "robe_drape", [-7, 0, 3], [14, 19, 2], rotation=[14, 0, 0], pivot=[0, 19, 4]))
    cubes.append(_make_cube("robe_b_l", "robe_back", "robe_drape", [4, 0, 3], [5, 19, 2], rotation=[12, 8, -16], pivot=[6, 19, 4]))
    cubes.append(_make_cube("robe_b_r", "robe_back", "robe_drape", [-9, 0, 3], [5, 19, 2], rotation=[12, -8, 16], pivot=[-6, 19, 4]))

    robe_sl = _make_cube("robe_side_l", "robe_left", "robe_drape", [5, 0, -4], [2, 19, 9], rotation=[2, 0, -18], pivot=[6, 19, 0])
    cubes.append(robe_sl)
    cubes.append(_mirror_cube(robe_sl, "_l", "_r", "robe_right"))
    robe_sl_back = _make_cube("robe_side_b_l", "robe_left", "robe_drape", [5, 0, 1], [2, 18, 5], rotation=[10, 6, -22], pivot=[6, 19, 2])
    cubes.append(robe_sl_back)
    cubes.append(_mirror_cube(robe_sl_back, "_l", "_r", "robe_right"))

    leg_l = _make_cube("leg_l", "left_leg", "robe_matte", [1, 1, -3], [5, 17, 6], rotation=[4, 0, -3], pivot=[3, 18, 0])
    cubes.append(leg_l)
    cubes.append(_mirror_cube(leg_l, "_l", "_r", "right_leg"))

    return cubes


# ==============================================================================
# 3. INTEGER UV PACKER (1px Gutter -> Zero Mipmap Bleed)
# ==============================================================================

def pack_uvs(cubes: List[Dict[str, Any]]) -> Tuple[int, int]:
    rects = []
    for c in cubes:
        sx, sy, sz = c["size"]
        uw = 2 * (sz + sx)
        uh = sz + sy
        rects.append({"uw": uw, "uh": uh, "pw": uw + 1, "ph": uh + 1, "cube": c})

    rects.sort(key=lambda r: (r["ph"], r["pw"]), reverse=True)
    free = [{"x": 0, "y": 0, "w": ATLAS_W, "h": ATLAS_H}]
    max_x, max_y = 0, 0
    for r in rects:
        best_i = -1
        best_key = (10**9, 10**9)
        for i, fr in enumerate(free):
            if fr["w"] >= r["pw"] and fr["h"] >= r["ph"]:
                waste = (fr["w"] * fr["h"]) - (r["pw"] * r["ph"])
                key = (fr["y"], waste)
                if key < best_key:
                    best_key = key
                    best_i = i
        if best_i == -1:
            raise RuntimeError(f"Atlas overflow packing {r['cube']['name']} into {ATLAS_W}x{ATLAS_H}")
        fr = free.pop(best_i)
        ux, uy = fr["x"], fr["y"]
        r["cube"]["uv"] = [ux, uy]
        max_x = max(max_x, ux + r["uw"])
        max_y = max(max_y, uy + r["uh"])

        rem_w = fr["w"] - r["pw"]
        rem_h = fr["h"] - r["ph"]
        if rem_w > 0:
            free.append({"x": ux + r["pw"], "y": uy, "w": rem_w, "h": r["ph"]})
        if rem_h > 0:
            free.append({"x": ux, "y": uy + r["ph"], "w": fr["w"], "h": rem_h})

    return max_x, max_y


# ==============================================================================
# 4. 16-BIT ANIME-FAITHFUL TEXTURE & RESTRAINED GLOWMASK PAINTER
# ==============================================================================

def _box_face_rects(u: int, v: int, w: int, h: int, d: int) -> Dict[str, Tuple[int, int, int, int]]:
    return {
        "top":    (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right":  (u, v + d, d, h),
        "front":  (u + d, v + d, w, h),
        "left":   (u + d + w, v + d, d, h),
        "back":   (u + 2 * d + w, v + d, w, h),
    }


def _paint_rect(img: Image.Image, x0: int, y0: int, w: int, h: int, color: Tuple[int, int, int, int]) -> None:
    if w <= 0 or h <= 0:
        return
    px = img.load()
    for y in range(max(0, y0), min(ATLAS_H, y0 + h)):
        for x in range(max(0, x0), min(ATLAS_W, x0 + w)):
            px[x, y] = color


def _paint_skin(img: Image.Image, x0: int, y0: int, w: int, h: int, lit: int = 2) -> None:
    px = img.load()
    for ry in range(h):
        for rx in range(w):
            s = lit
            if ry == 0 and h >= 3:
                s += 1
            elif ry == h - 1 and h >= 3:
                s -= 1
            if w >= 4 and (rx == 0 or rx == w - 1):
                s -= 1
            px[x0 + rx, y0 + ry] = SKIN_R[max(0, min(4, s))]


def _paint_fur(img: Image.Image, x0: int, y0: int, w: int, h: int, bias: int = 0, seed: int = 0) -> None:
    px = img.load()
    for ry in range(h):
        for rx in range(w):
            tuft = (rx + seed) // 3
            loc = (rx + seed) % 3
            s = 3 + bias
            if ry == 0:
                s += 1
            elif ry == h - 1:
                s -= 2 if (loc == 0) else 1
            if loc == 0 and ry >= max(1, h - 2):
                s -= 1
            elif loc == 2 and ry == 1 and (tuft % 2 == 0):
                s += 1
            px[x0 + rx, y0 + ry] = FUR_R[max(0, min(4, s))]


def _paint_hair(img: Image.Image, x0: int, y0: int, w: int, h: int, bias: int = 0, seed: int = 0) -> None:
    px = img.load()
    for ry in range(h):
        for rx in range(w):
            sway = int(round(0.45 * math.sin((ry + seed) * 0.40)))
            pos = (rx + sway + seed) % 4
            s = 3 + bias
            if pos == 0:
                s -= 1
            elif pos == 2 and ry <= 2:
                s += 1
            if h >= 6 and ry >= h - 2:
                s -= 1
            if ry == 0:
                s += 1
            px[x0 + rx, y0 + ry] = HAIR_R[max(0, min(4, s))]


def _paint_charcoal_robe(img: Image.Image, x0: int, y0: int, w: int, h: int, seed: int = 0, is_drape: bool = True) -> None:
    px = img.load()
    for ry in range(h):
        for rx in range(w):
            if is_drape:
                phase = (rx + seed) % 8
                if phase == 0:
                    s = 1
                elif phase in (1, 7):
                    s = 2
                elif phase in (2, 3, 6):
                    s = 3
                else:
                    s = 4 if ry >= h - 6 else 3
                if h >= 10 and ry < 2:
                    s = max(0, s - 1)
            else:
                s = 3 if ry == 0 else (1 if ry == h - 1 else 2)
            px[x0 + rx, y0 + ry] = ROBE_R[max(0, min(4, s))]


def _draw_qual_face(tex: Image.Image, glow: Image.Image, fx: int, fy: int) -> None:
    """Crisp 8x9 bone-patterned demon visage & wide shark-toothed grin."""
    px = tex.load()
    gpx = glow.load()
    cmap = {
        "H": HAIR_R[4],
        "h": HAIR_R[3],
        "P": MASK_PALE,
        "p": _rgba("#C7BFA9"),
        "D": MASK_DARK,
        "d": _rgba("#2A2220"),
        "E": _rgba("#1E0C24"),
        "M": MASK_MOUTH,
        "W": FANG_BONE[2],
        "w": FANG_BONE[1],
        "S": SKIN_R[1],
    }
    rows = [
        "hhPDDPhh",
        "PPdDDdPP",
        "DPPDdPPD",
        "dPEddEPd",
        "dPPDDPPd",
        "dWWWWWWd",
        "dMWMMWMd",
        "dSMwwMSd",
        "dSSDDSSd",
    ]
    for ry, row in enumerate(rows):
        for rx, ch in enumerate(row):
            px[fx + rx, fy + ry] = cmap[ch]
            if ch == "E":
                gpx[fx + rx, fy + ry] = (242, 68, 255, 240)
            else:
                gpx[fx + rx, fy + ry] = (0, 0, 0, 0)


def paint_textures(cubes: List[Dict[str, Any]]) -> Tuple[Image.Image, Image.Image]:
    tex = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    px = tex.load()
    gpx = glow.load()

    for idx, c in enumerate(cubes):
        mat = c["mat"]
        u, v = c["uv"]
        w, h, d = c["size"]
        faces = _box_face_rects(u, v, w, h, d)

        if mat.startswith("horn_"):
            seg_i = int(mat.split("_")[1])
            for fn, (x0, y0, fw, fh) in faces.items():
                for ry in range(fh):
                    ring = (ry + seg_i) % 2
                    for rx in range(fw):
                        base = 3 if seg_i <= 1 else (2 if seg_i == 2 else 1)
                        s = max(0, base - 1) if (ring == 0 and fh >= 2) else min(4, base + (1 if rx == 0 else 0))
                        if fn == "top":
                            s = min(4, base + 1)
                        elif fn == "bottom":
                            s = max(0, base - 1)
                        px[x0 + rx, y0 + ry] = HORN_R[s]

        elif mat in ("fur_hi", "fur_main", "fur_tuft", "fur_cuff"):
            bias = 1 if mat == "fur_hi" else (-1 if mat == "fur_tuft" else 0)
            for fn, (fx, fy, fw, fh) in faces.items():
                fb = bias + (1 if fn == "top" else (-1 if fn == "bottom" else 0))
                _paint_fur(tex, fx, fy, fw, fh, bias=fb, seed=idx * 3)

        elif mat in ("hair_top", "hair_lock", "hair_beard", "hair_beard_tip", "hair_mane", "hair_mane_tip"):
            for fn, (fx, fy, fw, fh) in faces.items():
                hb = 1 if fn == "top" else (-1 if fn in ("bottom", "back") else 0)
                _paint_hair(tex, fx, fy, fw, fh, bias=hb, seed=idx * 5)

        elif mat == "head_qual_face":
            for fn, (fx, fy, fw, fh) in faces.items():
                if fn == "front" and fw == 8 and fh == 9:
                    _draw_qual_face(tex, glow, fx, fy)
                elif fn in ("top", "back"):
                    _paint_hair(tex, fx, fy, fw, fh, bias=1 if fn == "top" else 0, seed=7)
                else:
                    _paint_skin(tex, fx, fy, fw, fh, lit=2)
                    if fh >= 6:
                        _paint_rect(tex, fx, fy + 1, fw, 1, MASK_DARK)
                        _paint_rect(tex, fx, fy + 3, fw, 1, MASK_PALE)

        elif mat == "skin_chest_asym":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=3 if fn == "top" else 2)
                if fn == "front" and fw >= 14 and fh >= 9:
                    _paint_rect(tex, fx + 1, fy + 5, 5, 1, SKIN_R[1])
                    _paint_rect(tex, fx + 8, fy + 5, 5, 1, SKIN_R[1])
                    # Right side (viewer's left): stitched surgical scar
                    for t_i in range(5):
                        px[fx + 2 + (t_i // 2), fy + 2 + t_i] = SCAR_FLESH
                        if t_i in (1, 3):
                            px[fx + 1 + (t_i // 2), fy + 2 + t_i] = SCAR_THREAD
                            px[fx + 3 + (t_i // 2), fy + 2 + t_i] = SCAR_THREAD
                    # Left side (viewer's right): bold curved black chest stripes
                    for rx_s, ry_s in (
                        (9, 2), (10, 2), (11, 2), (12, 1), (13, 1),
                        (9, 4), (10, 4), (11, 4), (12, 3), (13, 3),
                        (10, 6), (11, 6), (12, 6), (13, 5),
                    ):
                        if rx_s < fw and ry_s < fh:
                            px[fx + rx_s, fy + ry_s] = INK_BLACK

        elif mat == "skin_abs_asym":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)
                if fn == "front" and fw >= 10 and fh >= 7:
                    for ry in range(1, fh - 1):
                        px[fx + 2, fy + ry] = SCAR_FLESH
                        if ry % 2 == 1:
                            px[fx + 1, fy + ry] = SCAR_THREAD
                            px[fx + 3, fy + ry] = SCAR_THREAD
                    for ry in range(1, fh - 1):
                        px[fx + fw // 2, fy + ry] = SKIN_R[1]

        elif mat == "skin_lat_l":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)
                if fn in ("front", "left") and fh >= 5:
                    for ry in (1, 3):
                        _paint_rect(tex, fx, fy + ry, fw, 1, INK_BLACK)

        elif mat == "skin_lat_r":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)

        elif mat == "skin_arm_l_tat":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=3 if fn == "top" else 2)
                if fn not in ("top", "bottom") and fh >= 5:
                    _paint_rect(tex, fx, fy + 2, fw, 1, INK_BLACK)
                    _paint_rect(tex, fx, fy + 4, fw, 1, INK_BLACK)

        elif mat == "skin_bicep_l_tat":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)
                if fn not in ("top", "bottom") and fh >= 6:
                    for ry in (1, 3, 5):
                        _paint_rect(tex, fx, fy + ry, fw, 1, INK_BLACK)

        elif mat == "skin_forearm_l_tat":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)
                if fn not in ("top", "bottom") and fh >= 6:
                    _paint_rect(tex, fx, fy + 1, fw, 1, INK_BLACK)
                    _paint_rect(tex, fx, fy + 2, fw, 1, OCHRE[1])
                    for rx in range(0, fw, 2):
                        px[fx + rx, fy + 2] = OCHRE[2]
                    _paint_rect(tex, fx, fy + 3, fw, 1, INK_BLACK)
                    _paint_rect(tex, fx, fy + 5, fw, 1, INK_BLACK)

        elif mat == "skin_bicep_r_band":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)
                if fn not in ("top", "bottom") and fh >= 5:
                    _paint_rect(tex, fx, fy + 1, fw, 1, INK_BLACK)
                    for rx in range(fw):
                        px[fx + rx, fy + 2] = OCHRE[2] if (rx % 2 == 0) else OCHRE[0]
                    _paint_rect(tex, fx, fy + 3, fw, 1, INK_BLACK)

        elif mat == "skin_forearm_r_scar":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)
                if fn in ("front", "right", "back") and fh >= 5:
                    _paint_rect(tex, fx, fy + 2, fw, 1, SCAR_FLESH)
                    for rx in range(0, fw, 2):
                        px[fx + rx, fy + 1] = SCAR_THREAD
                        px[fx + rx, fy + 3] = SCAR_THREAD

        elif mat == "skin_plain":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=3 if fn == "top" else 2)

        elif mat == "hand_palm":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_skin(tex, fx, fy, fw, fh, lit=2)
                if fn == "bottom" and fw >= 2 and fh >= 2:
                    px[fx + fw // 2, fy + fh // 2] = _rgba("#D946EF")
                    gpx[fx + fw // 2, fy + fh // 2] = (230, 80, 255, 190)

        elif mat == "claw_crimson":
            for fn, (fx, fy, fw, fh) in faces.items():
                for ry in range(fh):
                    col = SKIN_R[2] if ry < fh - 2 else (CRIMSON_CLAW[1] if ry == fh - 2 else CRIMSON_CLAW[2])
                    _paint_rect(tex, fx, fy + ry, fw, 1, col)

        elif mat == "robe_matte":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_charcoal_robe(tex, fx, fy, fw, fh, seed=idx, is_drape=False)

        elif mat == "robe_drape":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_charcoal_robe(tex, fx, fy, fw, fh, seed=idx * 3, is_drape=(fn not in ("top", "bottom")))

        elif mat == "fang_garland":
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_rect(tex, fx, fy, fw, fh, (0, 0, 0, 0) if fn == "front" else ROBE_R[1])
                if fn == "front":
                    for rx in range(fw):
                        px[fx + rx, fy] = INK_BLACK
                        if rx % 2 == 0:
                            if fh >= 2:
                                px[fx + rx, fy + 1] = FANG_BONE[1]
                            if fh >= 3:
                                px[fx + rx, fy + 2] = FANG_BONE[2]
                        else:
                            if fh >= 2:
                                px[fx + rx, fy + 1] = ROBE_R[1]
                            if fh >= 3:
                                px[fx + rx, fy + 2] = ROBE_R[0]
                elif fn != "top" and fn != "bottom":
                    for rx in range(fw):
                        px[fx + rx, fy] = INK_BLACK
                        if rx % 2 == 0 and fh >= 2:
                            px[fx + rx, fy + 1] = FANG_BONE[1]

        elif mat in ("iron_chain", "iron_chain_v"):
            for fn, (fx, fy, fw, fh) in faces.items():
                _paint_rect(tex, fx, fy, fw, fh, IRON_DARK[0])
                if mat == "iron_chain_v":
                    for ry in range(fh):
                        if ry % 2 == 0:
                            for rx in range(fw):
                                px[fx + rx, fy + ry] = IRON_DARK[3] if rx == 0 else IRON_DARK[2]
                        elif fw >= 2:
                            px[fx + (ry // 2) % 2, fy + ry] = IRON_DARK[1]
                else:
                    for rx in range(fw):
                        col = IRON_DARK[3] if (rx % 2 == 0) else IRON_DARK[1]
                        for ry in range(fh):
                            px[fx + rx, fy + ry] = col if ((rx + ry) % 2 == 0) else IRON_DARK[0]

    return tex, glow


# ==============================================================================
# 5. FLUID 6-CLIP GECKOLIB 4 ANIMATIONS (Matches QualBossEntity.java 1:1)
# ==============================================================================

def build_animations() -> Dict[str, Any]:
    return {
        "idle": {
            "loop": True,
            "animation_length": 2.8,
            "bones": {
                "body": {
                    "position": {"0.0": [0, 0.0, 0], "0.7": [0, 0.8, 0], "1.4": [0, 1.4, 0], "2.1": [0, 0.6, 0], "2.8": [0, 0.0, 0]},
                    "rotation": {"0.0": [1, 0, 0], "1.4": [-2, 0, 0], "2.8": [1, 0, 0]},
                },
                "head": {"rotation": {"0.0": [-1, 0, 0], "1.4": [2, 0, 0], "2.8": [-1, 0, 0]}},
                "beard_upper": {"rotation": {"0.0": [1, 0, 0], "1.4": [3, 0, 0], "2.8": [1, 0, 0]}},
                "beard_mid": {"rotation": {"0.0": [1, 0, 0], "0.7": [3, 0, 2], "1.4": [4, 0, 0], "2.1": [3, 0, -2], "2.8": [1, 0, 0]}},
                "beard_lower": {"rotation": {"0.0": [2, 0, 0], "0.9": [5, 0, 3], "1.8": [3, 0, -3], "2.8": [2, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [2, 0, -4], "1.4": [-2, 0, -9], "2.8": [2, 0, -4]}},
                "left_forearm": {"rotation": {"0.0": [-16, 0, 0], "1.4": [-22, 0, 0], "2.8": [-16, 0, 0]}},
                "left_hand": {"rotation": {"0.0": [8, 0, 0], "1.4": [14, 0, -4], "2.8": [8, 0, 0]}},
                "right_arm": {"rotation": {"0.0": [2, 0, 4], "1.4": [-2, 0, 9], "2.8": [2, 0, 4]}},
                "right_forearm": {"rotation": {"0.0": [-16, 0, 0], "1.4": [-22, 0, 0], "2.8": [-16, 0, 0]}},
                "right_hand": {"rotation": {"0.0": [8, 0, 0], "1.4": [14, 0, 4], "2.8": [8, 0, 0]}},
                "mane_upper": {"rotation": {"0.0": [2, 0, 0], "1.4": [6, 0, 0], "2.8": [2, 0, 0]}},
                "mane_mid": {"rotation": {"0.0": [3, 0, 0], "0.7": [6, 0, 2], "1.4": [8, 0, 0], "2.1": [5, 0, -2], "2.8": [3, 0, 0]}},
                "mane_lower": {"rotation": {"0.0": [4, 0, 0], "0.9": [9, 0, 3], "1.8": [6, 0, -3], "2.8": [4, 0, 0]}},
                "hip_chain": {"rotation": {"0.0": [0, 0, -2], "1.4": [3, 0, -6], "2.8": [0, 0, -2]}},
                "robe_front": {"rotation": {"0.0": [-2, 0, 0], "1.4": [-6, 0, 0], "2.8": [-2, 0, 0]}},
                "robe_back": {"rotation": {"0.0": [4, 0, 0], "1.4": [10, 0, 0], "2.8": [4, 0, 0]}},
                "robe_left": {"rotation": {"0.0": [2, 0, -4], "1.4": [4, 0, -8], "2.8": [2, 0, -4]}},
                "robe_right": {"rotation": {"0.0": [2, 0, 4], "1.4": [4, 0, 8], "2.8": [2, 0, 4]}},
            },
        },
        "fly": {
            "loop": True,
            "animation_length": 1.6,
            "bones": {
                "body": {
                    "position": {"0.0": [0, 1.5, 0], "0.8": [0, 3.0, 0], "1.6": [0, 1.5, 0]},
                    "rotation": {"0.0": [14, 0, 0], "0.8": [18, 0, 0], "1.6": [14, 0, 0]},
                },
                "head": {"rotation": {"0.0": [-14, 0, 0], "0.8": [-17, 0, 0], "1.6": [-14, 0, 0]}},
                "beard_upper": {"rotation": {"0.0": [6, 0, 0], "0.8": [10, 0, 0], "1.6": [6, 0, 0]}},
                "beard_mid": {"rotation": {"0.0": [6, 0, 0], "0.8": [10, 0, 0], "1.6": [6, 0, 0]}},
                "beard_lower": {"rotation": {"0.0": [8, 0, 0], "0.8": [14, 0, 0], "1.6": [8, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [20, 0, -10], "0.8": [26, 0, -16], "1.6": [20, 0, -10]}},
                "left_forearm": {"rotation": {"0.0": [-22, 0, 0], "0.8": [-28, 0, 0], "1.6": [-22, 0, 0]}},
                "right_arm": {"rotation": {"0.0": [20, 0, 10], "0.8": [26, 0, 16], "1.6": [20, 0, 10]}},
                "right_forearm": {"rotation": {"0.0": [-22, 0, 0], "0.8": [-28, 0, 0], "1.6": [-22, 0, 0]}},
                "mane_upper": {"rotation": {"0.0": [8, 0, 0], "0.8": [12, 0, 0], "1.6": [8, 0, 0]}},
                "mane_mid": {"rotation": {"0.0": [6, 0, 0], "0.4": [10, 0, 3], "0.8": [8, 0, 0], "1.2": [10, 0, -3], "1.6": [6, 0, 0]}},
                "mane_lower": {"rotation": {"0.0": [6, 0, 0], "0.6": [12, 0, -4], "1.2": [4, 0, 4], "1.6": [6, 0, 0]}},
                "hip_chain": {"rotation": {"0.0": [10, 0, -6], "0.8": [16, 0, -10], "1.6": [10, 0, -6]}},
                "robe_front": {"rotation": {"0.0": [10, 0, 0], "0.8": [16, 0, 0], "1.6": [10, 0, 0]}},
                "robe_back": {"rotation": {"0.0": [16, 0, 0], "0.8": [24, 0, 0], "1.6": [16, 0, 0]}},
                "robe_left": {"rotation": {"0.0": [10, 0, -10], "0.8": [16, 0, -16], "1.6": [10, 0, -10]}},
                "robe_right": {"rotation": {"0.0": [10, 0, 10], "0.8": [16, 0, 16], "1.6": [10, 0, 10]}},
            },
        },
        "cast_beam": {
            "loop": True,
            "animation_length": 1.2,
            "bones": {
                "body": {
                    "position": {"0.0": [0, 1.4, 0], "0.6": [0, 2.0, 0], "1.2": [0, 1.4, 0]},
                    "rotation": {"0.0": [6, 0, 0], "0.6": [8, 0, 0], "1.2": [6, 0, 0]},
                },
                "torso": {"rotation": {"0.0": [0, -16, 0], "0.6": [0, -19, 0], "1.2": [0, -16, 0]}},
                "head": {"rotation": {"0.0": [-6, 16, 0], "0.6": [-8, 19, 0], "1.2": [-6, 16, 0]}},
                "right_arm": {"rotation": {"0.0": [-86, 12, 6], "0.6": [-90, 14, 8], "1.2": [-86, 12, 6]}},
                "right_forearm": {"rotation": {"0.0": [-6, 0, 0], "0.6": [-4, 0, 0], "1.2": [-6, 0, 0]}},
                "right_hand": {"rotation": {"0.0": [18, 0, 0], "0.6": [22, 0, 0], "1.2": [18, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [18, 0, -16], "0.6": [24, 0, -22], "1.2": [18, 0, -16]}},
                "left_forearm": {"rotation": {"0.0": [-32, 0, 0], "0.6": [-38, 0, 0], "1.2": [-32, 0, 0]}},
                "mane_upper": {"rotation": {"0.0": [10, 0, 0], "0.6": [16, 0, 0], "1.2": [10, 0, 0]}},
                "mane_mid": {"rotation": {"0.0": [8, 0, 0], "0.6": [12, 0, 0], "1.2": [8, 0, 0]}},
                "mane_lower": {"rotation": {"0.0": [8, 0, 0], "0.6": [12, 0, 0], "1.2": [8, 0, 0]}},
                "beard_mid": {"rotation": {"0.0": [6, 0, 0], "0.6": [10, 0, 0], "1.2": [6, 0, 0]}},
                "robe_front": {"rotation": {"0.0": [6, 0, 0], "0.6": [10, 0, 0], "1.2": [6, 0, 0]}},
                "robe_back": {"rotation": {"0.0": [14, 0, 0], "0.6": [20, 0, 0], "1.2": [14, 0, 0]}},
                "robe_left": {"rotation": {"0.0": [8, 0, -10], "0.6": [12, 0, -14], "1.2": [8, 0, -10]}},
                "robe_right": {"rotation": {"0.0": [8, 0, 10], "0.6": [12, 0, 14], "1.2": [8, 0, 10]}},
            },
        },
        "cast_barrage": {
            "loop": True,
            "animation_length": 0.8,
            "bones": {
                "body": {
                    "position": {"0.0": [0, 1.5, 0], "0.4": [0, 2.3, 0], "0.8": [0, 1.5, 0]},
                    "rotation": {"0.0": [8, 0, 0], "0.4": [10, 0, 0], "0.8": [8, 0, 0]},
                },
                "torso": {"rotation": {"0.0": [0, -6, 0], "0.4": [0, 6, 0], "0.8": [0, -6, 0]}},
                "right_arm": {"rotation": {"0.0": [-82, 16, 14], "0.4": [-70, 20, 18], "0.8": [-82, 16, 14]}},
                "right_forearm": {"rotation": {"0.0": [-24, 0, 0], "0.4": [-10, 0, 0], "0.8": [-24, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [-70, -20, -18], "0.4": [-82, -16, -14], "0.8": [-70, -20, -18]}},
                "left_forearm": {"rotation": {"0.0": [-10, 0, 0], "0.4": [-24, 0, 0], "0.8": [-10, 0, 0]}},
                "mane_upper": {"rotation": {"0.0": [10, 0, 0], "0.4": [15, 0, 0], "0.8": [10, 0, 0]}},
                "robe_back": {"rotation": {"0.0": [12, 0, 0], "0.4": [18, 0, 0], "0.8": [12, 0, 0]}},
            },
        },
        "cast_charge": {
            "loop": True,
            "animation_length": 1.6,
            "bones": {
                "body": {
                    "position": {"0.0": [0, 2.5, 0], "0.8": [0, 4.5, 0], "1.6": [0, 2.5, 0]},
                    "rotation": {"0.0": [-10, 0, 0], "0.8": [-15, 0, 0], "1.6": [-10, 0, 0]},
                },
                "head": {"rotation": {"0.0": [-16, 0, 0], "0.8": [-22, 0, 0], "1.6": [-16, 0, 0]}},
                "beard_upper": {"rotation": {"0.0": [-4, 0, 0], "0.8": [-10, 0, 0], "1.6": [-4, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [-124, -18, 32], "0.8": [-136, -22, 42], "1.6": [-124, -18, 32]}},
                "left_forearm": {"rotation": {"0.0": [-16, 0, 0], "0.8": [-10, 0, 0], "1.6": [-16, 0, 0]}},
                "right_arm": {"rotation": {"0.0": [-124, 18, -32], "0.8": [-136, 22, -42], "1.6": [-124, 18, -32]}},
                "right_forearm": {"rotation": {"0.0": [-16, 0, 0], "0.8": [-10, 0, 0], "1.6": [-16, 0, 0]}},
                "mane_upper": {"rotation": {"0.0": [12, 0, 0], "0.8": [18, 0, 0], "1.6": [12, 0, 0]}},
                "mane_mid": {"rotation": {"0.0": [10, 0, 0], "0.8": [16, 0, 0], "1.6": [10, 0, 0]}},
                "robe_front": {"rotation": {"0.0": [-14, 0, 0], "0.8": [-22, 0, 0], "1.6": [-14, 0, 0]}},
                "robe_back": {"rotation": {"0.0": [18, 0, 0], "0.8": [26, 0, 0], "1.6": [18, 0, 0]}},
                "robe_left": {"rotation": {"0.0": [10, 0, -16], "0.8": [14, 0, -24], "1.6": [10, 0, -16]}},
                "robe_right": {"rotation": {"0.0": [10, 0, 16], "0.8": [14, 0, 24], "1.6": [10, 0, 16]}},
            },
        },
        "death": {
            "loop": "hold_on_last_frame",
            "animation_length": 1.4,
            "bones": {
                "body": {
                    "position": {"0.0": [0, 1.0, 0], "0.5": [0, -5.0, 1.5], "1.4": [0, -14.0, 3.0]},
                    "rotation": {"0.0": [0, 0, 0], "0.4": [-18, 0, 4], "1.4": [82, 0, 8]},
                },
                "head": {"rotation": {"0.0": [0, 0, 0], "0.5": [-24, 10, 0], "1.4": [-30, 16, 0]}},
                "left_arm": {"rotation": {"0.0": [0, 0, -10], "0.6": [-50, 0, -45], "1.4": [-22, 0, -68]}},
                "right_arm": {"rotation": {"0.0": [0, 0, 10], "0.6": [-50, 0, 45], "1.4": [-22, 0, 68]}},
            },
        },
    }


def build_geo_json(cubes: List[Dict[str, Any]]) -> Dict[str, Any]:
    bmap: Dict[str, List[Dict[str, Any]]] = {b["name"]: [] for b in BONES}
    for c in cubes:
        ce: Dict[str, Any] = {"origin": c["origin"], "size": c["size"], "uv": c["uv"]}
        for k in ("rotation", "pivot", "inflate"):
            if k in c:
                ce[k] = c[k]
        bmap[c["parent"]].append(ce)
    bones_out = []
    for b in BONES:
        bo = dict(b)
        bo["cubes"] = bmap[b["name"]]
        bones_out.append(bo)
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.qual_boss",
                    "texture_width": ATLAS_W,
                    "texture_height": ATLAS_H,
                    "visible_bounds_width": 4.0,
                    "visible_bounds_height": 5.0,
                    "visible_bounds_offset": [0, 2.0, 0],
                },
                "bones": bones_out,
            }
        ],
    }


def build_bbmodel(cubes: List[Dict[str, Any]], tex_png_bytes: Optional[bytes] = None) -> Dict[str, Any]:
    bone_map = {b["name"]: b for b in BONES}
    bone_children: Dict[str, List[Any]] = {b["name"]: [] for b in BONES}
    bb_elements: List[Dict[str, Any]] = []

    for c in cubes:
        uid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"zoltraak_cinematic.qual_boss.v3c.{c['name']}"))
        ox, oy, oz = c["origin"]
        sx, sy, sz = c["size"]
        el: Dict[str, Any] = {
            "name": c["name"],
            "box_uv": True,
            "from": [ox, oy, oz],
            "to": [ox + sx, oy + sy, oz + sz],
            "uv_offset": c["uv"],
            "type": "cube",
            "uuid": uid,
        }
        if "pivot" in c:
            el["origin"] = c["pivot"]
        if "rotation" in c:
            el["rotation"] = c["rotation"]
        if "inflate" in c:
            el["inflate"] = c["inflate"]
        bb_elements.append(el)
        bone_children[c["parent"]].append(uid)

    def build_group(name: str) -> Dict[str, Any]:
        b = bone_map[name]
        children: List[Any] = list(bone_children[name])
        for sub in BONES:
            if sub.get("parent") == name:
                children.append(build_group(sub["name"]))
        return {
            "name": name,
            "origin": b["pivot"],
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_DNS, f"zoltraak_cinematic.qual_boss.v3c.bone.{name}")),
            "children": children,
        }

    texture_entry: Dict[str, Any] = {
        "name": "qual_boss.png",
        "id": "0",
        "width": ATLAS_W,
        "height": ATLAS_H,
        "uv_width": ATLAS_W,
        "uv_height": ATLAS_H,
        "path": "src/main/resources/assets/zoltraak_cinematic/textures/entity/qual_boss.png",
    }
    if tex_png_bytes is not None:
        texture_entry["source"] = "data:image/png;base64," + base64.b64encode(tex_png_bytes).decode("ascii")

    return {
        "meta": {"format_version": "4.10", "model_format": "bedrock", "box_uv": True},
        "name": "qual_boss",
        "model_identifier": "qual_boss",
        "resolution": {"width": ATLAS_W, "height": ATLAS_H},
        "elements": bb_elements,
        "outliner": [build_group("root")],
        "textures": [texture_entry],
    }


def main() -> int:
    cubes = build_cubes()
    mx, my = pack_uvs(cubes)
    tex, glow = paint_textures(cubes)
    geo = build_geo_json(cubes)
    anims = build_animations()
    tex_buf = io.BytesIO()
    tex.save(tex_buf, format="PNG")
    bbmodel = build_bbmodel(cubes, tex_buf.getvalue())

    for p in (GEO_PATH, ANIM_PATH, TEX_PATH, GLOW_PATH):
        p.parent.mkdir(parents=True, exist_ok=True)

    GEO_PATH.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    ANIM_PATH.write_text(json.dumps({"format_version": "1.8.0", "animations": anims}, indent=2), encoding="utf-8")
    tex.save(TEX_PATH)
    glow.save(GLOW_PATH)
    BBMODEL_PATH.write_text(json.dumps(bbmodel, indent=2), encoding="utf-8")

    # Verify glowmask invariant: strictly (0,0,0,0) outside emissive pixels
    gpx = glow.load()
    emissive = 0
    dirty = 0
    for y in range(ATLAS_H):
        for x in range(ATLAS_W):
            r, g, b, a = gpx[x, y]
            if a == 0:
                if (r, g, b) != (0, 0, 0):
                    dirty += 1
            else:
                emissive += 1

    print(f"[PASS] Qual Boss V3c generated: {len(cubes)} integer-UV cubes, {len(BONES)} bones")
    print(f"[PASS] Atlas packed: {mx}x{my} / {ATLAS_W}x{ATLAS_H} -> {TEX_PATH.relative_to(REPO_ROOT)}")
    print(f"[PASS] Glowmask: {emissive} emissive px, {dirty} dirty alpha=0 px -> {GLOW_PATH.relative_to(REPO_ROOT)}")
    print(f"[PASS] Geo/Anim/BBModel written: {GEO_PATH.relative_to(REPO_ROOT)}, {ANIM_PATH.relative_to(REPO_ROOT)}, {BBMODEL_PATH.name}")
    return 0 if dirty == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())

# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Zoltraak: Cinematic Edition — Minecraft Java 3D Model (`java_block`) Builder, Validator & Software Renderer.

Zero-numpy Python 3 + Pillow toolkit for authoring studio-grade Minecraft 3D item/block JSON models,
validating Vanilla java_block engine invariants, and rendering textured multi-angle 3D turntables
(Front, 3/4 Hero, Side, Back, plus Minecraft GUI display angle) for visual QA before in-game testing.

CLI usage:
  python tools/model3d_kit.py validate <model.json>
  python tools/model3d_kit.py render <model.json> <output.png> [--size 224]
  python tools/model3d_kit.py compare <old_model.json> <new_model.json> <output.png>
"""

from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple, Union

from PIL import Image, ImageDraw

VALID_ANGLES = (-45.0, -22.5, 0.0, 22.5, 45.0)
VALID_AXES = ("x", "y", "z")
FACES = ("north", "south", "east", "west", "up", "down")

Vec3 = Tuple[float, float, float]


# ==============================================================================
# 1. Model3DBuilder — Clean Procedural Authoring of Valid `java_block` JSON
# ==============================================================================


class Model3DBuilder:
    """Fluent builder for Vanilla-compliant Minecraft Java 3D item/block JSON models."""

    def __init__(
        self,
        texture_ref: str,
        texture_size: Tuple[int, int] = (64, 64),
        credit: str = "Made by Aling7788565 for Zoltraak: Cinematic Edition",
        gui_light: Optional[str] = "front",
        ambientocclusion: Optional[bool] = None,
    ) -> None:
        self.credit = credit
        self.texture_size = [int(texture_size[0]), int(texture_size[1])]
        self.textures: Dict[str, str] = {"0": texture_ref, "particle": texture_ref}
        self.gui_light = gui_light
        self.ambientocclusion = ambientocclusion
        self.display: Dict[str, Dict[str, List[float]]] = {}
        self.elements: List[Dict[str, object]] = []

    def set_display(self, display_map: Dict[str, Dict[str, List[float]]]) -> "Model3DBuilder":
        self.display = display_map
        return self

    def add_box(
        self,
        name: str,
        frm: Sequence[float],
        to: Sequence[float],
        uv: Union[Sequence[float], Dict[str, Sequence[float]]],
        rot_axis: Optional[str] = None,
        rot_angle: float = 0.0,
        rot_origin: Optional[Sequence[float]] = None,
        rescale: bool = False,
        face_rotations: Optional[Dict[str, int]] = None,
        cullfaces: Optional[Dict[str, str]] = None,
        skip_faces: Optional[Sequence[str]] = None,
        shade: Optional[bool] = None,
        texture_key: str = "#0",
    ) -> "Model3DBuilder":
        """Append a single Minecraft cube element with automatic bounds & rotation validation."""
        f = [round(float(v), 4) for v in frm]
        t = [round(float(v), 4) for v in to]
        for i in range(3):
            if f[i] > t[i]:
                f[i], t[i] = t[i], f[i]
            if f[i] < -16.0 or t[i] > 32.0:
                raise ValueError(f"Cube '{name}' axis {i} out of [-16, 32]: {f[i]}..{t[i]}")

        skip = set(skip_faces or ())
        frots = face_rotations or {}
        culls = cullfaces or {}

        faces_dict: Dict[str, Dict[str, object]] = {}
        for face in FACES:
            if face in skip:
                continue
            if isinstance(uv, dict):
                if face not in uv:
                    continue
                fuv = [round(float(v), 4) for v in uv[face]]
            else:
                fuv = [round(float(v), 4) for v in uv]
            entry: Dict[str, object] = {"uv": fuv, "texture": texture_key}
            if face in frots and frots[face] in (90, 180, 270):
                entry["rotation"] = int(frots[face])
            if face in culls:
                entry["cullface"] = culls[face]
            faces_dict[face] = entry

        elem: Dict[str, object] = {"name": name, "from": f, "to": t, "faces": faces_dict}
        if rot_axis is not None and abs(rot_angle) > 1e-6:
            if rot_axis not in VALID_AXES:
                raise ValueError(f"Invalid rotation axis '{rot_axis}' on cube '{name}'")
            if float(rot_angle) not in VALID_ANGLES:
                raise ValueError(f"Invalid rotation angle {rot_angle} on cube '{name}' (must be in {VALID_ANGLES})")
            orig = [round(float(v), 4) for v in (rot_origin if rot_origin is not None else [(f[i] + t[i]) * 0.5 for i in range(3)])]
            rot_obj: Dict[str, object] = {"angle": float(rot_angle), "axis": rot_axis, "origin": orig}
            if rescale:
                rot_obj["rescale"] = True
            elem["rotation"] = rot_obj
        if shade is not None:
            elem["shade"] = bool(shade)

        self.elements.append(elem)
        return self

    def add_octagonal_prism(
        self,
        prefix: str,
        cx: float,
        y0: float,
        y1: float,
        cz: float,
        radius: float,
        uv_side: Sequence[float],
        uv_cap: Optional[Sequence[float]] = None,
        uv_mode: str = "shared",
    ) -> "Model3DBuilder":
        """Build a sleek 8-sided vertical cylinder using 4 intersecting cubes (2 at 0 deg & 2 at 45 deg around Y).

        Note: ``uv_mode`` is retained for API compatibility and currently unused.
        """
        # For a regular octagon of circumradius R, flat-to-flat width = 2*R*cos(22.5 deg), face width = 2*R*tan(22.5 deg)
        # Intersecting two orthogonal boxes at 0 deg and 45 deg produces a crisp true octagon with zero Z-fighting.
        half_w = radius * 0.9239
        half_t = radius * 0.3827
        cap = uv_cap if uv_cap is not None else uv_side
        uv_map_a = {"north": uv_side, "south": uv_side, "east": uv_side, "west": uv_side, "up": cap, "down": cap}
        # Stepped 0.006 vertical epsilon prevents coplanar cap Z-fighting across the 4 overlapping boxes.
        self.add_box(f"{prefix}_a", [cx - half_w, y0, cz - half_t], [cx + half_w, y1, cz + half_t], uv_map_a)
        self.add_box(f"{prefix}_b", [cx - half_t, y0 + 0.006, cz - half_w], [cx + half_t, y1 - 0.006, cz + half_w], uv_map_a)
        self.add_box(
            f"{prefix}_c",
            [cx - half_w, y0 + 0.012, cz - half_t],
            [cx + half_w, y1 - 0.012, cz + half_t],
            uv_map_a,
            rot_axis="y",
            rot_angle=45.0,
            rot_origin=[cx, (y0 + y1) * 0.5, cz],
        )
        self.add_box(
            f"{prefix}_d",
            [cx - half_t, y0 + 0.018, cz - half_w],
            [cx + half_t, y1 - 0.018, cz + half_w],
            uv_map_a,
            rot_axis="y",
            rot_angle=45.0,
            rot_origin=[cx, (y0 + y1) * 0.5, cz],
        )
        return self

    def build_dict(self) -> Dict[str, object]:
        out: Dict[str, object] = {
            "credit": self.credit,
            "texture_size": self.texture_size,
            "textures": self.textures,
        }
        if self.ambientocclusion is not None:
            out["ambientocclusion"] = self.ambientocclusion
        if self.gui_light is not None:
            out["gui_light"] = self.gui_light
        if self.display:
            out["display"] = self.display
        out["elements"] = self.elements
        return out

    def save(self, path: Union[str, Path]) -> Path:
        p = Path(path)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(self.build_dict(), indent=2) + "\n", encoding="utf-8")
        return p


# ==============================================================================
# 2. Strict Vanilla `java_block` Model Validator
# ==============================================================================


def validate_model(model_path: Path) -> Dict[str, object]:
    data = json.loads(model_path.read_text(encoding="utf-8"))
    errors: List[str] = []
    warnings: List[str] = []
    info: List[str] = []
    elements = data.get("elements", [])
    parent = data.get("parent")
    display = data.get("display", {})
    if not elements:
        if isinstance(parent, str) and parent.strip():
            info.append(f"Parent-only model inheriting from '{parent}'")
            return {
                "model": str(model_path),
                "status": "PASS",
                "elements": 0,
                "bounds_min": None,
                "bounds_max": None,
                "display_slots": list(display.keys()),
                "errors": errors,
                "warnings": warnings,
                "info": info,
            }
        errors.append("Model contains zero elements")

    mn = [999.0, 999.0, 999.0]
    mx = [-999.0, -999.0, -999.0]
    for idx, elem in enumerate(elements):
        name = elem.get("name", f"elem_{idx}")
        f = elem.get("from", [0, 0, 0])
        t = elem.get("to", [0, 0, 0])
        for i in range(3):
            mn[i] = min(mn[i], f[i], t[i])
            mx[i] = max(mx[i], f[i], t[i])
            if f[i] > t[i]:
                warnings.append(f"Element '{name}' axis {i} inverted (from > to): {f[i]} > {t[i]}")
            if min(f[i], t[i]) < -16.0 or max(f[i], t[i]) > 32.0:
                errors.append(f"Element '{name}' axis {i} out of [-16, 32]: {f[i]}..{t[i]}")
        rot = elem.get("rotation")
        if rot:
            ax = rot.get("axis")
            ang = float(rot.get("angle", 0.0))
            if ax not in VALID_AXES:
                errors.append(f"Element '{name}' invalid rotation axis: {ax}")
            if ang not in VALID_ANGLES:
                errors.append(f"Element '{name}' invalid rotation angle: {ang} (allowed: {VALID_ANGLES})")
            orig = rot.get("origin")
            if not isinstance(orig, list) or len(orig) != 3 or not all(isinstance(v, (int, float)) for v in orig):
                errors.append(f"Element '{name}' invalid rotation origin: {orig}")
            if "rescale" in rot and not isinstance(rot["rescale"], bool):
                errors.append(f"Element '{name}' rotation rescale must be a boolean: {rot['rescale']}")
        for face_name, face in elem.get("faces", {}).items():
            uv = face.get("uv")
            if uv is not None:
                if not isinstance(uv, list) or len(uv) != 4:
                    errors.append(f"Element '{name}' face '{face_name}' invalid UV array: {uv}")
                elif min(uv) < 0.0 or max(uv) > 16.0:
                    errors.append(f"Element '{name}' face '{face_name}' UV out of [0, 16]: {uv}")
            if "rotation" in face and face["rotation"] not in (0, 90, 180, 270):
                errors.append(f"Element '{name}' face '{face_name}' invalid face rotation: {face['rotation']}")
            if "cullface" in face and face["cullface"] not in FACES:
                errors.append(f"Element '{name}' face '{face_name}' invalid cullface: {face['cullface']}")

    for slot, tr in display.items():
        if not isinstance(tr, dict):
            errors.append(f"Display slot '{slot}' must be an object")
            continue
        trn = tr.get("translation", [0.0, 0.0, 0.0])
        if len(trn) == 3 and any(abs(float(v)) > 80.0 for v in trn):
            warnings.append(f"Display slot '{slot}' translation exceeds vanilla clamp [-80, 80]: {trn}")
        scl = tr.get("scale", [1.0, 1.0, 1.0])
        if len(scl) == 3 and any(abs(float(v)) > 4.0 for v in scl):
            warnings.append(f"Display slot '{slot}' scale exceeds vanilla clamp [-4, 4]: {scl}")

    parts = list(model_path.parts)
    assets_root = Path(*parts[: parts.index("assets") + 1]) if "assets" in parts else None
    tex_decl = data.get("textures", {})
    if assets_root is not None and isinstance(tex_decl, dict):
        for tkey, tval in tex_decl.items():
            if not isinstance(tval, str) or tval.startswith("#") or ":" not in tval:
                continue
            ns, sub = tval.split(":", 1)
            if ns == "minecraft":
                continue
            tex_file = assets_root / ns / "textures" / f"{sub}.png"
            if not tex_file.is_file():
                warnings.append(f"Texture '#{tkey}' not found on disk: {tex_file}")

    is_item = "models/item/" in model_path.as_posix().lower() or "\\models\\item\\" in str(model_path).lower()
    if is_item:
        required_slots = ["thirdperson_righthand", "firstperson_righthand", "gui", "ground", "fixed"]
        missing = [s for s in required_slots if s not in display]
        if missing:
            warnings.append(f"Item model missing recommended display slots: {missing}")

    return {
        "model": str(model_path),
        "status": "FAIL" if errors else ("WARN" if warnings else "PASS"),
        "elements": len(elements),
        "bounds_min": [round(v, 2) for v in mn] if elements else None,
        "bounds_max": [round(v, 2) for v in mx] if elements else None,
        "display_slots": list(display.keys()),
        "errors": errors,
        "warnings": warnings,
        "info": info,
    }


# ==============================================================================
# 3. Pure-Python Z-Buffered Textured 3D Software Renderer (Orthographic Turntable)
# ==============================================================================


def _resolve_texture_map(model_path: Path, data: Dict[str, object], override_dir: Optional[Path] = None) -> Dict[str, Image.Image]:
    tex_decl: Dict[str, str] = data.get("textures", {})  # type: ignore[assignment]
    # Find assets/ root
    parts = list(model_path.parts)
    assets_root = Path(*parts[: parts.index("assets") + 1]) if "assets" in parts else None

    cache: Dict[str, Image.Image] = {}
    for key, val in tex_decl.items():
        cur = val
        seen = set()
        while isinstance(cur, str) and cur.startswith("#") and cur not in seen:
            seen.add(cur)
            cur = tex_decl.get(cur[1:], "")
        if not isinstance(cur, str) or ":" not in cur:
            continue
        ns, sub = cur.split(":", 1)
        cand_paths = []
        if override_dir is not None:
            cand_paths.append(override_dir / f"{Path(sub).name}.png")
        if assets_root is not None:
            cand_paths.append(assets_root / ns / "textures" / f"{sub}.png")
        for cp in cand_paths:
            if cp.is_file():
                cache[f"#{key}"] = Image.open(cp).convert("RGBA")
                break
    return cache


def _rot_point_axis(p: Vec3, origin: Vec3, axis: str, angle_deg: float, rescale: bool = False) -> Vec3:
    x, y, z = p[0] - origin[0], p[1] - origin[1], p[2] - origin[2]
    rad = math.radians(angle_deg)
    c, s = math.cos(rad), math.sin(rad)
    if rescale and abs(angle_deg) in (22.5, 45.0):
        sc = 1.0 / math.cos(abs(rad))
        if axis == "x":
            y *= sc
            z *= sc
        elif axis == "y":
            x *= sc
            z *= sc
        elif axis == "z":
            x *= sc
            y *= sc
    if axis == "x":
        ny, nz = y * c - z * s, y * s + z * c
        return (x + origin[0], ny + origin[1], nz + origin[2])
    if axis == "y":
        nx, nz = x * c + z * s, -x * s + z * c
        return (nx + origin[0], y + origin[1], nz + origin[2])
    if axis == "z":
        nx, ny = x * c - y * s, x * s + y * c
        return (nx + origin[0], ny + origin[1], z + origin[2])
    return p


def _rot_xyz(p: Vec3, rx_deg: float, ry_deg: float, rz_deg: float) -> Vec3:
    """Apply camera/view Euler rotation (Y then X then Z around origin)."""
    x, y, z = p
    if abs(ry_deg) > 1e-6:
        r = math.radians(ry_deg)
        c, s = math.cos(r), math.sin(r)
        x, z = x * c + z * s, -x * s + z * c
    if abs(rx_deg) > 1e-6:
        r = math.radians(rx_deg)
        c, s = math.cos(r), math.sin(r)
        y, z = y * c - z * s, y * s + z * c
    if abs(rz_deg) > 1e-6:
        r = math.radians(rz_deg)
        c, s = math.cos(r), math.sin(r)
        x, y = x * c - y * s, x * s + y * c
    return (x, y, z)


def _rot_mc_display(p: Vec3, rot: Sequence[float]) -> Vec3:
    """Apply Minecraft ItemTransform rotation around [8, 8, 8] matching Quaternionf().rotationXYZ(rx, ry, rz) (Rx * Ry * Rz)."""
    x, y, z = p[0] - 8.0, p[1] - 8.0, p[2] - 8.0
    # Vanilla ItemTransform#apply uses Quaternionf().rotationXYZ(rx, ry, rz) = Rx * Ry * Rz,
    # so a vertex is rotated around Z first, then Y, then X.
    rx, ry, rz = rot[0], rot[1], rot[2]
    if abs(rz) > 1e-6:
        r = math.radians(rz)
        c, s = math.cos(r), math.sin(r)
        x, y = x * c - y * s, x * s + y * c
    if abs(ry) > 1e-6:
        r = math.radians(ry)
        c, s = math.cos(r), math.sin(r)
        x, z = x * c + z * s, -x * s + z * c
    if abs(rx) > 1e-6:
        r = math.radians(rx)
        c, s = math.cos(r), math.sin(r)
        y, z = y * c - z * s, y * s + z * c
    return (x, y, z)


def _extract_quads(model_path: Path, texture_override: Optional[Path] = None):
    data = json.loads(model_path.read_text(encoding="utf-8"))
    if texture_override is not None:
        ov_im = Image.open(texture_override).convert("RGBA")
        tex_map = {f"#{k}": ov_im for k in data.get("textures", {}).keys()}
        tex_map["#0"] = ov_im
        tex_map["#texture"] = ov_im
    else:
        tex_map = _resolve_texture_map(model_path, data)

    fallback_im = next(iter(tex_map.values()), Image.new("RGBA", (16, 16), (255, 0, 255, 255)))
    quads = []

    for elem in data.get("elements", []):
        x0, y0, z0 = [float(v) for v in elem["from"]]
        x1, y1, z1 = [float(v) for v in elem["to"]]
        rot = elem.get("rotation")
        shade_enabled = elem.get("shade", True)

        # 8 corners of the box
        # Face vertex order (CCW when viewed from outside) + standard Minecraft UV mapping [(u0,v0), (u1,v0), (u1,v1), (u0,v1)]
        face_defs = {
            "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],  # -Z
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],  # +Z
            "west":  [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],  # -X
            "east":  [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],  # +X
            "up":    [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],  # +Y
            "down":  [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],  # -Y
        }

        for fname, fobj in elem.get("faces", {}).items():
            if fname not in face_defs:
                continue
            verts = list(face_defs[fname])
            if rot:
                orig = tuple(float(v) for v in rot["origin"])
                ax = rot["axis"]
                ang = float(rot["angle"])
                resc = bool(rot.get("rescale", False))
                verts = [_rot_point_axis(v, orig, ax, ang, resc) for v in verts]

            uv = fobj.get("uv")
            if not uv:
                # Default Minecraft auto-UV projection
                if fname in ("north", "south"):
                    uv = [x0, 16 - y1, x1, 16 - y0]
                elif fname in ("east", "west"):
                    uv = [z0, 16 - y1, z1, 16 - y0]
                else:
                    uv = [x0, z0, x1, z1]
            u0, v0, u1, v1 = [float(v) / 16.0 for v in uv]
            uv_pts = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            frot = int(fobj.get("rotation", 0)) // 90
            if frot:
                frot %= 4
                uv_pts = uv_pts[-frot:] + uv_pts[:-frot]

            tex_im = tex_map.get(fobj.get("texture", "#0"), fallback_im)
            quads.append((verts, uv_pts, tex_im, shade_enabled))

    return data, quads


def _rasterize_view(
    quads,
    size: int,
    bg_rgba: Tuple[int, int, int, int],
    transform_fn,
    auto_fit: bool = True,
    manual_scale: Optional[float] = None,
) -> Image.Image:
    """Orthographic Z-buffered software rasterizer with Nearest-Neighbor UV sampling & crisp Minecraft lighting."""
    transformed = []
    min_x = min_y = 1e9
    max_x = max_y = -1e9

    light_dir = (0.38, 0.78, 0.49)  # Classic bright top-front-right studio key light
    llen = math.hypot(*light_dir)
    lx, ly, lz = light_dir[0] / llen, light_dir[1] / llen, light_dir[2] / llen

    for verts, uv_pts, tex_im, shade_enabled in quads:
        tv = [transform_fn(v) for v in verts]
        # Compute normal in view space (screen +X right, +Y up, +Z toward viewer)
        ax, ay, az = tv[1][0] - tv[0][0], tv[1][1] - tv[0][1], tv[1][2] - tv[0][2]
        bx, by, bz = tv[2][0] - tv[0][0], tv[2][1] - tv[0][1], tv[2][2] - tv[0][2]
        # Note: screen Y flips downward, and face_defs are CCW in right-handed (+X right, +Y up, +Z out)
        # Wait: (v1-v0) x (v2-v0) for south face: v0=(0,1,1),v1=(1,1,1),v2=(1,0,1) -> a=(1,0,0), b=(1,-1,0) -> a x b = (0,0,-1)!
        # So outward normal = -(a x b) = (b x a)!
        nx = by * az - bz * ay
        ny = bz * ax - bx * az
        nz = bx * ay - by * ax
        nlen = math.hypot(nx, ny, nz)
        if nlen < 1e-7:
            continue
        nx, ny, nz = nx / nlen, ny / nlen, nz / nlen
        if nz <= 0.0:
            continue  # Backface cull

        if shade_enabled:
            ndotl = max(0.0, nx * lx + ny * ly + nz * lz)
            shade = 0.56 + 0.46 * ndotl
        else:
            shade = 1.05

        for vx, vy, _ in tv:
            if vx < min_x:
                min_x = vx
            if vx > max_x:
                max_x = vx
            if vy < min_y:
                min_y = vy
            if vy > max_y:
                max_y = vy
        transformed.append((tv, uv_pts, tex_im, shade))

    img = Image.new("RGBA", (size, size), bg_rgba)
    if not transformed:
        return img

    if auto_fit:
        cx = (min_x + max_x) * 0.5
        cy = (min_y + max_y) * 0.5
        span = max(max_x - min_x, max_y - min_y, 1.0)
        scale = (size * 0.82) / span
    else:
        cx, cy = 0.0, 0.0
        scale = manual_scale if manual_scale is not None else (size / 18.0)

    half = size * 0.5
    zbuf = [-1e9] * (size * size)
    px_out = img.load()
    tex_px_cache: Dict[int, object] = {}

    def draw_tri(p0, p1, p2, uv0, uv1, uv2, tex_im: Image.Image, shade: float) -> None:
        x0, y0, z0 = p0
        x1, y1, z1 = p1
        x2, y2, z2 = p2
        area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
        if abs(area) < 1e-5:
            return
        inv_area = 1.0 / area
        ix0 = max(0, int(math.floor(min(x0, x1, x2))))
        ix1 = min(size - 1, int(math.ceil(max(x0, x1, x2))))
        iy0 = max(0, int(math.floor(min(y0, y1, y2))))
        iy1 = min(size - 1, int(math.ceil(max(y0, y1, y2))))
        if ix0 > ix1 or iy0 > iy1:
            return

        tid = id(tex_im)
        tpx = tex_px_cache.get(tid)
        if tpx is None:
            tpx = tex_im.load()
            tex_px_cache[tid] = tpx
        tw, th = tex_im.size
        u0, v0 = uv0
        u1, v1 = uv1
        u2, v2 = uv2

        for py in range(iy0, iy1 + 1):
            sy = py + 0.5
            row_off = py * size
            for px in range(ix0, ix1 + 1):
                sx = px + 0.5
                w0 = ((x1 - sx) * (y2 - sy) - (y1 - sy) * (x2 - sx)) * inv_area
                w1 = ((x2 - sx) * (y0 - sy) - (y2 - sy) * (x0 - sx)) * inv_area
                w2 = 1.0 - w0 - w1
                if w0 < -1e-4 or w1 < -1e-4 or w2 < -1e-4:
                    continue
                z = w0 * z0 + w1 * z1 + w2 * z2
                idx = row_off + px
                if z <= zbuf[idx]:
                    continue
                u = w0 * u0 + w1 * u1 + w2 * u2
                v = w0 * v0 + w1 * v1 + w2 * v2
                tx = max(0, min(tw - 1, int(math.floor(u * tw))))
                ty = max(0, min(th - 1, int(math.floor(v * th))))
                r, g, b, a = tpx[tx, ty]
                if a < 128:
                    continue
                zbuf[idx] = z
                px_out[px, py] = (
                    min(255, int(r * shade)),
                    min(255, int(g * shade)),
                    min(255, int(b * shade)),
                    255,
                )

    for tv, uv_pts, tex_im, shade in transformed:
        sp = [
            (half + (vx - cx) * scale, half - (vy - cy) * scale, vz)
            for (vx, vy, vz) in tv
        ]
        draw_tri(sp[0], sp[1], sp[2], uv_pts[0], uv_pts[1], uv_pts[2], tex_im, shade)
        draw_tri(sp[0], sp[2], sp[3], uv_pts[0], uv_pts[2], uv_pts[3], tex_im, shade)

    return img


def render_turntable(
    model_path: Path,
    output_path: Path,
    panel_size: int = 200,
    texture_override: Optional[Path] = None,
) -> Path:
    """Render a 4-view 3D studio turntable: GUI Slot | 3/4 Hero | Front | Side."""
    data, quads = _extract_quads(model_path, texture_override=texture_override)
    val = validate_model(model_path)

    gui_disp = data.get("display", {}).get("gui", {})
    gui_rot = gui_disp.get("rotation", [30.0, 225.0, 0.0])

    # Center model around its bbox center for clean turntable rotation
    mn = val["bounds_min"]
    mx = val["bounds_max"]
    mcx = (mn[0] + mx[0]) * 0.5
    mcy = (mn[1] + mx[1]) * 0.5
    mcz = (mn[2] + mx[2]) * 0.5

    views = [
        ("1. GUI Angle (MC Slot)", (139, 139, 139, 255), lambda v: _rot_mc_display(v, gui_rot)),
        ("2. 3/4 Hero Turntable", (26, 30, 48, 255), lambda v: _rot_xyz((v[0] - mcx, v[1] - mcy, v[2] - mcz), 22.0, -38.0, 0.0)),
        ("3. Front Ortho", (26, 30, 48, 255), lambda v: _rot_xyz((v[0] - mcx, v[1] - mcy, v[2] - mcz), 8.0, 0.0, 0.0)),
        ("4. Side / Back-3/4", (26, 30, 48, 255), lambda v: _rot_xyz((v[0] - mcx, v[1] - mcy, v[2] - mcz), 20.0, 128.0, 0.0)),
    ]

    pad = 14
    header_h = 46
    label_h = 18
    total_w = pad + len(views) * (panel_size + pad)
    total_h = header_h + label_h + panel_size + pad
    sheet = Image.new("RGBA", (total_w, total_h), (18, 20, 30, 255))
    draw = ImageDraw.Draw(sheet)

    draw.rectangle([0, 0, total_w, header_h - 2], fill=(28, 32, 48, 255))
    draw.text(
        (pad, 7),
        f"3D JAVA_BLOCK TURNTABLE | {model_path.name} ({val['elements']} cubes) | status={val['status']}",
        fill=(242, 248, 255, 255),
    )
    draw.text(
        (pad, 25),
        f"Bounds: {val['bounds_min']} .. {val['bounds_max']} | Display slots: {len(val['display_slots'])}",
        fill=(154, 174, 206, 255),
    )

    y_pan = header_h + label_h
    for i, (lbl, bg, fn) in enumerate(views):
        x_pan = pad + i * (panel_size + pad)
        draw.text((x_pan, header_h + 1), lbl, fill=(176, 218, 250, 255))
        draw.rectangle([x_pan - 1, y_pan - 1, x_pan + panel_size, y_pan + panel_size], outline=(76, 86, 114, 255))
        rendered = _rasterize_view(quads, panel_size, bg, fn, auto_fit=True)
        sheet.alpha_composite(rendered, (x_pan, y_pan))

    output_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(output_path, format="PNG")
    return output_path


def render_comparison_board(
    pairs: Sequence[Tuple[Path, Path, Optional[Path], Optional[Path]]],
    output_path: Path,
    panel_size: int = 192,
) -> Path:
    """Render Before-vs-After 3D turntable comparison (Old GUI + Old 3/4 vs New GUI + New 3/4 + New Back)."""
    pad = 14
    top_h = 44
    row_hdr = 42
    lbl_h = 18
    gap = 14
    cols = 4  # OLD GUI | OLD 3/4 | NEW GUI | NEW 3/4
    total_w = pad + cols * (panel_size + pad)
    row_h = row_hdr + lbl_h + panel_size
    total_h = top_h + len(pairs) * (row_h + gap) + pad

    board = Image.new("RGBA", (total_w, total_h), (18, 20, 30, 255))
    draw = ImageDraw.Draw(board)
    draw.rectangle([0, 0, total_w, top_h - 2], fill=(28, 32, 48, 255))
    draw.text((pad, 8), "ZOLTRAAK 3D MODEL REMODEL SHOWCASE - BEFORE vs AFTER TURNTABLE", fill=(242, 248, 255, 255))
    draw.text((pad, 25), "Textured Z-buffered Minecraft java_block software render (Nearest-Neighbor pixel art UVs)", fill=(154, 174, 206, 255))

    y = top_h + 6
    for old_m, new_m, old_t, new_t in pairs:
        od, oq = _extract_quads(old_m, texture_override=old_t)
        nd, nq = _extract_quads(new_m, texture_override=new_t)
        ov = validate_model(old_m)
        nv = validate_model(new_m)

        draw.rectangle([pad - 4, y, total_w - pad + 4, y + row_hdr - 4], fill=(30, 34, 52, 255))
        draw.text((pad + 4, y + 4), new_m.stem.upper(), fill=(255, 232, 138, 255))
        draw.text(
            (pad + 4, y + 20),
            f"OLD: {ov['elements']} cubes [{ov['status']}]   --->   NEW: {nv['elements']} cubes [{nv['status']}]",
            fill=(195, 218, 242, 255),
        )

        omc = [(ov["bounds_min"][i] + ov["bounds_max"][i]) * 0.5 for i in range(3)]
        nmc = [(nv["bounds_min"][i] + nv["bounds_max"][i]) * 0.5 for i in range(3)]
        og_rot = od.get("display", {}).get("gui", {}).get("rotation", [30.0, 225.0, 0.0])
        ng_rot = nd.get("display", {}).get("gui", {}).get("rotation", [30.0, 225.0, 0.0])

        panels = [
            ("OLD: MC GUI View", (139, 139, 139, 255), oq, lambda v, r=og_rot: _rot_mc_display(v, r), (228, 162, 162, 255)),
            ("OLD: 3/4 Hero View", (26, 30, 48, 255), oq, lambda v, c=omc: _rot_xyz((v[0] - c[0], v[1] - c[1], v[2] - c[2]), 22.0, -38.0, 0.0), (228, 162, 162, 255)),
            ("NEW: MC GUI View", (139, 139, 139, 255), nq, lambda v, r=ng_rot: _rot_mc_display(v, r), (140, 240, 198, 255)),
            ("NEW: 3/4 Hero View", (26, 30, 48, 255), nq, lambda v, c=nmc: _rot_xyz((v[0] - c[0], v[1] - c[1], v[2] - c[2]), 22.0, -38.0, 0.0), (140, 240, 198, 255)),
        ]
        yp = y + row_hdr + lbl_h
        for i, (lbl, bg, q, fn, lcol) in enumerate(panels):
            xp = pad + i * (panel_size + pad)
            draw.text((xp, y + row_hdr + 1), lbl, fill=lcol)
            draw.rectangle([xp - 1, yp - 1, xp + panel_size, yp + panel_size], outline=(76, 86, 114, 255))
            board.alpha_composite(_rasterize_view(q, panel_size, bg, fn, auto_fit=True), (xp, yp))

        y += row_h + gap

    output_path.parent.mkdir(parents=True, exist_ok=True)
    board.save(output_path, format="PNG")
    return output_path


# ==============================================================================
# 4. CLI Entry Point
# ==============================================================================


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Zoltraak 3D java_block model validator & textured turntable renderer")
    sub = parser.add_subparsers(dest="cmd", required=True)

    pv = sub.add_parser("validate", help="Validate Vanilla java_block constraints")
    pv.add_argument("models", nargs="+")

    pr = sub.add_parser("render", help="Render a 4-view textured 3D turntable")
    pr.add_argument("model")
    pr.add_argument("output")
    pr.add_argument("--size", type=int, default=200)
    pr.add_argument("--texture", default=None)

    pc = sub.add_parser("compare", help="Render Before-vs-After 3D turntable board")
    pc.add_argument("old_model")
    pc.add_argument("new_model")
    pc.add_argument("output")
    pc.add_argument("--old-tex", default=None)
    pc.add_argument("--new-tex", default=None)
    pc.add_argument("--size", type=int, default=192)

    args = parser.parse_args(argv)
    if args.cmd == "validate":
        fail = 0
        for m in args.models:
            rep = validate_model(Path(m))
            if rep["status"] == "FAIL":
                fail += 1
            print(f"[{rep['status']:4s}] {m}: {rep['elements']} cubes bounds={rep['bounds_min']}..{rep['bounds_max']}")
            for e in rep["errors"]:
                print("       ERROR:", e)
            for w in rep["warnings"]:
                print("       WARN :", w)
            for msg in rep.get("info", []):
                print("       INFO :", msg)
        return 1 if fail else 0
    if args.cmd == "render":
        out = render_turntable(Path(args.model), Path(args.output), panel_size=args.size, texture_override=Path(args.texture) if args.texture else None)
        print(f"[OK] Rendered 3D turntable: {out}")
        return 0
    if args.cmd == "compare":
        out = render_comparison_board(
            [(Path(args.old_model), Path(args.new_model), Path(args.old_tex) if args.old_tex else None, Path(args.new_tex) if args.new_tex else None)],
            Path(args.output),
            panel_size=args.size,
        )
        print(f"[OK] Rendered 3D Before/After board: {out}")
        return 0
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

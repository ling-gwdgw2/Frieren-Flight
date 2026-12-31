#!/usr/bin/env python3
# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Clean-room pixel-art generator for Ruins of the King's Tomb assets:
  - textures/block/tomb_warded_stone.png (32x32 seamless indigo-gold runic masonry)
  - textures/block/kings_vault_door.png (64x64 square olive-bronze astrolabe icon/particle)
  - textures/entity/kings_vault_door_gate.png (112x144 7:9 anime Sunburst Astrolabe Vault Gate)
  - textures/item/kings_tomb_locator.png (32x32 16-bit RPG Divining Mirror sprite)
  - blockstates & models JSON for tomb_warded_stone, kings_vault_door, kings_vault_door_part, kings_tomb_locator
"""

import json
import math
import os
import sys

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TOOLS_DIR = os.path.join(REPO_ROOT, "tools")
if TOOLS_DIR not in sys.path:
    sys.path.insert(0, TOOLS_DIR)

from pixel_art_kit import PixelCanvas  # noqa: E402

ASSETS = os.path.join(REPO_ROOT, "src", "main", "resources", "assets", "zoltraak_cinematic")
TEX_BLOCK = os.path.join(ASSETS, "textures", "block")
TEX_ENTITY = os.path.join(ASSETS, "textures", "entity")
TEX_ITEM = os.path.join(ASSETS, "textures", "item")
MOD_BLOCK = os.path.join(ASSETS, "models", "block")
MOD_ITEM = os.path.join(ASSETS, "models", "item")
BS_DIR = os.path.join(ASSETS, "blockstates")


def make_tomb_warded_stone():
    """32x32 seamless indigo-and-gold runic warded masonry."""
    c = PixelCanvas(32, 32)
    base = (42, 38, 82, 255)
    dark = (28, 24, 58, 255)
    mid = (56, 50, 108, 255)
    hi = (78, 70, 146, 255)
    rim = (102, 92, 182, 255)
    gold_d = (146, 112, 42, 255)
    gold_m = (204, 168, 66, 255)
    gold_h = (242, 214, 112, 255)

    for y in range(32):
        for x in range(32):
            c.px(x, y, base)

    # Outer mortar seam + beveled inner slab frame (seamless tileable)
    for i in range(32):
        c.px(i, 0, dark); c.px(i, 31, dark)
        c.px(0, i, dark); c.px(31, i, dark)
    for i in range(1, 31):
        c.px(i, 1, hi); c.px(1, i, hi)
        c.px(i, 30, dark); c.px(30, i, dark)
    for i in range(3, 29):
        c.px(i, 3, mid); c.px(3, i, mid)
        c.px(i, 28, dark); c.px(28, i, dark)

    # Recessed geometric runic diamond border
    for i in range(6, 26):
        c.px(i, 6, rim); c.px(i, 25, rim)
        c.px(6, i, rim); c.px(25, i, rim)
    for d in range(0, 7):
        for sx, sy in ((15 - d, 9 + d), (16 + d, 9 + d), (15 - d, 22 - d), (16 + d, 22 - d)):
            c.px(sx, sy, gold_d if d > 3 else gold_m)

    # Glowing central arcane star-diamond seal (even symmetry around 15.5)
    for dy in range(-3, 4):
        for dx in range(-3, 4):
            ad = abs(dx) + abs(dy)
            if ad <= 3:
                col = gold_h if ad <= 1 else (gold_m if ad == 2 else gold_d)
                sx_l = 15 - abs(dx)
                sx_r = 16 + abs(dx)
                sy_t = 15 - abs(dy)
                sy_b = 16 + abs(dy)
                c.px(sx_l, sy_t, col)
                c.px(sx_r, sy_t, col)
                c.px(sx_l, sy_b, col)
                c.px(sx_r, sy_b, col)
    c.px(15, 15, (236, 248, 255, 255))
    c.px(16, 15, (214, 236, 255, 255))
    c.px(15, 16, (214, 236, 255, 255))
    c.px(16, 16, (148, 194, 248, 255))

    # Subtle weathered corner rivets
    for rx, ry in ((4, 4), (27, 4), (4, 27), (27, 27)):
        c.px(rx, ry, gold_m)
    out = os.path.join(TEX_BLOCK, "tomb_warded_stone.png")
    c.save(out)
    print(f"[GEN] {out}")


def _draw_bevel_rect(c, x0, y0, x1, y1, lit, mid, shd, fill_col=None, groove=None):
    """Draw a recessed or raised stone-bronze beveled rectangle."""
    if fill_col is not None:
        for y in range(y0 + 1, y1):
            for x in range(x0 + 1, x1):
                c.px(x, y, fill_col)
    for x in range(x0, x1 + 1):
        c.px(x, y0, lit)
        c.px(x, y1, shd)
    for y in range(y0, y1 + 1):
        c.px(x0, y, lit)
        c.px(x1, y, shd)
    c.px(x0, y0, lit)
    c.px(x1, y1, shd)
    c.px(x1, y0, mid)
    c.px(x0, y1, mid)
    if groove is not None:
        for x in range(x0 + 1, x1):
            c.px(x, y0 + 1, groove)
            c.px(x, y1 - 1, groove)
        for y in range(y0 + 1, y1):
            c.px(x0 + 1, y, groove)
            c.px(x1 - 1, y, groove)


def make_kings_vault_door_gate():
    """112x144 (exact 16 px/block for 7W x 9H) anime-faithful antiqued olive-bronze
    Sunburst Astrolabe Vault Gate (matching Sousou no Frieren King's Tomb inner gate).
    """
    W, H = 112, 144
    c = PixelCanvas(W, H)

    # Weathered olive-taupe antiqued stone-bronze palette (10 colors, zero neon cyan)
    ink = (30, 27, 23, 255)      # Deep carved groove / shadow crease
    shd = (44, 40, 34, 255)      # Recessed shadow panel
    drk = (58, 53, 45, 255)      # Dark bronze patina
    bas = (74, 68, 58, 255)      # Base weathered bronze
    mid = (94, 87, 74, 255)      # Mid raised bronze stile/rail
    lit = (118, 109, 92, 255)    # Lit molding bevel
    trm = (142, 132, 111, 255)   # Embossed astrolabe ring / spoke face
    hi  = (170, 159, 134, 255)   # Top-left catch-light on carved bronze
    pt1 = (66, 61, 52, 255)      # Subtle vertical bronze grain A
    pt2 = (50, 46, 39, 255)      # Subtle vertical bronze grain B

    # 1. Base brushed weathered olive-bronze fill with subtle vertical stone-bronze grain
    for y in range(H):
        for x in range(W):
            h = ((x * 37 + y * 13 + (x // 3) * 19) ^ (y // 7)) & 7
            if h == 0:
                c.px(x, y, pt2)
            elif h in (1, 2):
                c.px(x, y, drk)
            elif h == 7:
                c.px(x, y, pt1)
            else:
                c.px(x, y, bas)

    # 2. Heavy stepped outer architectural frame (8px perimeter rails & stiles)
    for y in range(H):
        for x in range(W):
            if x <= 1 or x >= W - 2 or y <= 1 or y >= H - 2:
                c.px(x, y, ink)
            elif x <= 5 or x >= W - 6 or y <= 5 or y >= H - 6:
                c.px(x, y, mid if (x + y) % 5 != 0 else bas)
            elif x <= 7 or x >= W - 8 or y <= 7 or y >= H - 8:
                c.px(x, y, shd)
    # Crisp outer frame bevel lines
    for x in range(2, W - 2):
        c.px(x, 2, lit); c.px(x, 5, shd)
        c.px(x, H - 6, lit); c.px(x, H - 3, drk)
    for y in range(2, H - 2):
        c.px(2, y, lit); c.px(5, y, shd)
        c.px(W - 6, y, lit); c.px(W - 3, y, drk)
    # Side-stile decorative bronze rivets (symmetric left & right)
    for ry in (4, 24, 50, 74, 98, 123, 139):
        for rx in (3, W - 5):
            c.px(rx, ry, hi); c.px(rx + 1, ry, trm)
            c.px(rx, ry + 1, mid); c.px(rx + 1, ry + 1, shd)

    # 3. Three-tier panel hierarchy: Top Header (y=8..23), Main Astrolabe (y=28..121), Bottom Plinth (y=126..135)
    # Raised horizontal transom bars
    for y0 in (24, 122):
        for x in range(6, W - 6):
            c.px(x, y0, lit)
            c.px(x, y0 + 1, mid)
            c.px(x, y0 + 2, bas)
            c.px(x, y0 + 3, ink)

    # Top header recessed coffers (left & right leaves) with clean architectural relief
    for lx0, lx1 in ((9, 52), (59, 102)):
        _draw_bevel_rect(c, lx0, 9, lx1, 22, shd, drk, lit, fill_col=shd)
        _draw_bevel_rect(c, lx0 + 2, 11, lx1 - 2, 20, trm, mid, drk, fill_col=drk)
        # Clean twin recessed inner molding frame + central diamond boss (exact mirror symmetry)
        _draw_bevel_rect(c, lx0 + 5, 13, lx1 - 5, 18, shd, drk, lit, fill_col=shd)
        mid_x = (lx0 + lx1) / 2.0
        for dy in (-2, -1, 0, 1, 2):
            for dx in range(-4, 5):
                ad = abs(dx) + abs(dy) * 2
                px = int(round(mid_x + dx))
                py = 15 + (1 if dy > 0 else 0) + dy // 2
                if lx0 + 6 <= px <= lx1 - 6 and 14 <= py <= 17:
                    if ad <= 2:
                        c.px(px, py, hi if dy <= 0 else trm)
                    elif ad <= 4:
                        c.px(px, py, mid if dy <= 0 else bas)

    # Bottom plinth recessed coffers (left & right leaves)
    for lx0, lx1 in ((9, 52), (59, 102)):
        _draw_bevel_rect(c, lx0, 127, lx1, 134, shd, drk, lit, fill_col=shd)
        _draw_bevel_rect(c, lx0 + 2, 129, lx1 - 2, 132, lit, mid, drk, fill_col=drk)

    # 4. Main Central Astrolabe Sun-Wheel Panel (x=9..102, y=28..121 -> exact 94x94 square!)
    _draw_bevel_rect(c, 8, 28, W - 9, 121, ink, drk, lit, fill_col=shd)
    _draw_bevel_rect(c, 10, 30, W - 11, 119, lit, mid, drk, fill_col=shd)
    # Recessed inner field subtle textured stone-bronze background
    for y in range(31, 119):
        for x in range(11, W - 11):
            grain = ((x * 29 + y * 11) ^ (x // 4)) & 7
            c.px(x, y, ink if grain == 0 else (pt2 if grain <= 2 else shd))

    # Central vertical meeting stiles spanning top-to-bottom (drawn before wheel so wheel embosses over them)
    for y in range(6, H - 6):
        c.px(53, y, lit); c.px(54, y, mid); c.px(55, y, ink)
        c.px(56, y, drk); c.px(57, y, lit); c.px(58, y, shd)

    # 5. Four Corner Spandrel Ornaments (embossed corner rings + quarter-scroll brackets)
    cx, cy = 55.5, 74.5
    corners = ((20.5, 39.5), (90.5, 39.5), (20.5, 109.5), (90.5, 109.5))
    for ccx, ccy in corners:
        for y in range(31, 119):
            for x in range(11, W - 11):
                r = math.hypot(x - ccx, y - ccy)
                if 5.2 <= r <= 7.8:
                    dx, dy = x - ccx, y - ccy
                    c.px(x, y, hi if (dx + dy) < -2.5 else (trm if (dx + dy) < 3.0 else bas))
                elif 4.1 <= r < 5.2 or 7.8 < r <= 8.8:
                    c.px(x, y, ink)
                elif r <= 2.3:
                    c.px(x, y, hi if (x - ccx + y - ccy) < 0 else mid)
    # Sweeping outer spandrel frame arcs hugging the Astrolabe circle (r=44.5..46.8 inside panel)
    for y in range(31, 119):
        for x in range(11, W - 11):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            if 44.8 <= r <= 47.0 and abs(dx) >= 14.0 and abs(dy) >= 14.0:
                c.px(x, y, lit if (dx + dy) < 0 else bas)

    # 6. Monumental Double-Ringed Astrolabe Sun-Wheel (center 55.5, 74.5, exact 1:1 circle!)
    for y in range(30, 120):
        for x in range(10, W - 10):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            # Clear carved drop-shadow halo immediately outside outer wheel ring
            if 42.6 < r <= 44.0:
                c.px(x, y, ink)
            # Outer embossed wheel rim (r = 39.8..42.6)
            elif 39.8 <= r <= 42.6:
                c.px(x, y, hi if (dx + dy) < -10.0 else (trm if (dx + dy) < 18.0 else bas))
            # Recessed bead channel (r = 33.4..39.8)
            elif 33.4 <= r < 39.8:
                c.px(x, y, ink if (r > 39.0 or r < 34.2) else pt2)
            # Inner embossed wheel rim (r = 30.8..33.4)
            elif 30.8 <= r < 33.4:
                c.px(x, y, hi if (dx + dy) < -8.0 else (trm if (dx + dy) < 15.0 else bas))
            # Deeply recessed wheel interior with 12 crisp radiating slender sunburst spokes
            elif 11.4 <= r < 30.8:
                ang = math.atan2(dy, dx)
                # 12 spokes every 30 deg (vertical seam + horizontal + 2 per quadrant, matching anime!)
                sector = ((ang + math.pi) % (math.pi / 6.0)) - (math.pi / 12.0)
                perp_dist = abs(r * math.sin(sector))
                # Subtle ornamental mid-arc ring linking spokes at r=21.5
                on_mid_ring = (20.8 <= r <= 22.2)
                # Tapered slender spoke width (1.35px near hub -> 0.95px near outer rim)
                spoke_half = 1.35 - 0.35 * ((r - 11.4) / 19.4)
                if perp_dist <= spoke_half:
                    # Directional bevel across spoke
                    c.px(x, y, hi if (sector < 0.0 and dy <= 10.0) else (trm if perp_dist <= spoke_half * 0.65 else mid))
                elif perp_dist <= spoke_half + 1.0:
                    c.px(x, y, ink)
                elif on_mid_ring:
                    c.px(x, y, mid if (dx + dy) < 6.0 else drk)
                else:
                    # Deep negative space between spokes for unmistakable silhouette from across Rotunda
                    c.px(x, y, ink if r > 29.6 else (pt2 if ((x + y) & 3) == 0 else shd))
            # Central double-ringed hub (r = 7.8..11.4)
            elif 7.8 <= r < 11.4:
                if r >= 10.6 or r <= 8.5:
                    c.px(x, y, ink)
                else:
                    c.px(x, y, hi if (dx + dy) < -2.0 else (trm if (dx + dy) < 4.0 else bas))
            # Inner central rosette core (r < 7.8)
            elif r < 7.8:
                if 3.2 <= r <= 4.8:
                    c.px(x, y, trm if (dx + dy) < 0 else bas)
                elif r < 2.2:
                    c.px(x, y, hi if dy <= 0 else mid)
                else:
                    c.px(x, y, drk if r < 6.6 else shd)

    # 7. 16 Embossed Circular Bead Medallions inside the Outer Ring Channel (offset 11.25 deg so
    #    8 intact beads sit cleanly on each leaf and none get sliced in half along the center seam!)
    for i in range(16):
        ang = math.radians(i * 22.5 + 11.25)
        bx = cx + math.cos(ang) * 36.6
        by = cy + math.sin(ang) * 36.6
        for dy in range(-3, 4):
            for dx in range(-3, 4):
                px = int(round(bx)) + dx
                py = int(round(by)) + dy
                if 0 <= px < W and 0 <= py < H:
                    rd = math.hypot(px - bx, py - by)
                    if rd <= 1.25:
                        c.px(px, py, shd)
                    elif rd <= 2.45:
                        c.px(px, py, hi if (px - bx + py - by) < -0.5 else trm)
                    elif rd <= 3.1:
                        c.px(px, py, ink)

    # 8. Crisp center split seam line (x=55 dark groove, x=56 subtle catch-light)
    #    plus symmetrically paired vertical pull-handle bars at waist height (51..53 & 58..60)
    for y in range(6, H - 6):
        c.px(55, y, ink)
        if y < 32 or y > 117:
            c.px(56, y, mid)
    for hx in (51, 58):
        for y in range(81, 97):
            c.px(hx, y, ink)
            c.px(hx + 1, y, hi if y < 89 else trm)
            c.px(hx + 2, y, shd)
        for cap_y in (80, 97):
            for dx in range(3):
                c.px(hx + dx, cap_y, lit if cap_y == 80 else ink)

    out = os.path.join(TEX_ENTITY, "kings_vault_door_gate.png")
    c.save(out)
    print(f"[GEN] {out}")


def make_kings_vault_door():
    """64x64 square antiqued olive-bronze Astrolabe icon & particle texture (block-atlas safe)."""
    W, H = 64, 64
    c = PixelCanvas(W, H)
    ink = (30, 27, 23, 255)
    shd = (44, 40, 34, 255)
    drk = (58, 53, 45, 255)
    bas = (74, 68, 58, 255)
    mid = (94, 87, 74, 255)
    lit = (118, 109, 92, 255)
    trm = (142, 132, 111, 255)
    hi  = (170, 159, 134, 255)

    for y in range(H):
        for x in range(W):
            c.px(x, y, bas if ((x * 17 + y * 9) & 3) != 0 else drk)

    # Outer stepped concentric frame (exact mirror symmetry around 31.5)
    for t, tl_col, br_col in (
        (0, ink, ink),
        (1, lit, drk),
        (2, mid, mid),
        (3, shd, shd),
        (4, drk, drk),
    ):
        for i in range(t, 64 - t):
            c.px(i, t, tl_col)
            c.px(t, i, tl_col)
            c.px(i, 63 - t, br_col)
            c.px(63 - t, i, br_col)

    _draw_bevel_rect(c, 5, 5, 58, 58, ink, drk, lit, fill_col=shd)
    _draw_bevel_rect(c, 7, 7, 56, 56, lit, mid, drk, fill_col=shd)

    # 4 corner spandrel rings
    cx, cy = 31.5, 31.5
    for ccx, ccy in ((13.5, 13.5), (49.5, 13.5), (13.5, 49.5), (49.5, 49.5)):
        for y in range(8, 56):
            for x in range(8, 56):
                r = math.hypot(x - ccx, y - ccy)
                if 2.6 <= r <= 4.1:
                    c.px(x, y, trm if (x - ccx + y - ccy) < 0 else bas)
                elif r <= 1.2:
                    c.px(x, y, hi)

    # Double-ringed 12-spoke Astrolabe Sun-Wheel
    for y in range(8, 56):
        for x in range(8, 56):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            if 22.8 < r <= 24.0:
                c.px(x, y, ink)
            elif 20.6 <= r <= 22.8:
                c.px(x, y, hi if (dx + dy) < -6 else (trm if (dx + dy) < 10 else bas))
            elif 17.2 <= r < 20.6:
                c.px(x, y, ink if (r > 20.0 or r < 17.8) else drk)
            elif 15.2 <= r < 17.2:
                c.px(x, y, hi if (dx + dy) < -5 else (trm if (dx + dy) < 9 else bas))
            elif 6.2 <= r < 15.2:
                ang = math.atan2(dy, dx)
                sector = ((ang + math.pi) % (math.pi / 6.0)) - (math.pi / 12.0)
                perp = abs(r * math.sin(sector))
                if perp <= 0.95:
                    c.px(x, y, hi if sector < 0 else trm)
                elif perp <= 1.65:
                    c.px(x, y, ink)
                else:
                    c.px(x, y, shd)
            elif 4.2 <= r < 6.2:
                c.px(x, y, hi if (dx + dy) < 0 else trm)
            elif r < 4.2:
                c.px(x, y, drk if r >= 1.6 else trm)

    # 12 ring beads (offset 15 deg so none touch center seam)
    for i in range(12):
        ang = math.radians(i * 30.0 + 15.0)
        bx = cx + math.cos(ang) * 18.9
        by = cy + math.sin(ang) * 18.9
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                px, py = int(round(bx)) + dx, int(round(by)) + dy
                if abs(dx) + abs(dy) <= 1:
                    c.px(px, py, hi if dx + dy <= 0 else trm)

    # Vertical center seam
    for y in range(4, 60):
        c.px(31, y, ink)

    out = os.path.join(TEX_BLOCK, "kings_vault_door.png")
    c.save(out)
    print(f"[GEN] {out}")


def make_kings_tomb_locator():
    """32x32 16-bit RPG King's Tomb Divining Mirror sprite (binary alpha, <= 20 colors)."""
    c = PixelCanvas(32, 32)
    ink = (22, 16, 36, 255)
    gd_d = (128, 92, 36, 255)
    gd_m = (196, 152, 58, 255)
    gd_h = (242, 212, 118, 255)
    sv_d = (92, 108, 146, 255)
    sv_m = (156, 180, 218, 255)
    sv_h = (224, 240, 255, 255)
    gl_d = (38, 42, 88, 255)
    gl_m = (72, 112, 198, 255)
    gl_c = (118, 224, 252, 255)
    am_m = (176, 98, 236, 255)
    am_h = (232, 182, 255, 255)

    # Ornate round hand-mirror frame (center 16, 12, radius 9)
    for y in range(2, 22):
        for x in range(6, 26):
            dx, dy = x - 15.5, y - 11.5
            r = math.hypot(dx, dy)
            if 7.2 <= r <= 9.2:
                col = gd_h if (dx + dy) < -2.0 else (gd_m if (dx + dy) < 4.5 else gd_d)
                c.px(x, y, col)
            elif 6.0 <= r < 7.2:
                c.px(x, y, sv_h if dy < 0 else sv_d)
            elif r < 6.0:
                if r <= 1.8:
                    c.px(x, y, am_h if dy < 0 else am_m)
                elif (abs(dx) < 1.1 and r <= 5.2) or (abs(dy) < 1.1 and r <= 5.2):
                    c.px(x, y, gl_c if dy < 1 else sv_m)
                elif dx + dy < -2.5:
                    c.px(x, y, sv_h if r < 4.2 else gl_c)
                else:
                    c.px(x, y, gl_m if r < 4.4 else gl_d)

    # Pointed compass needle glint pointing NE toward the Tomb
    for t in range(1, 5):
        c.px(15 + t, 11 - t, (255, 252, 224, 255) if t <= 2 else gd_h)

    # Crown crescent crest atop mirror (even symmetry around 15.5)
    for dx in range(0, 4):
        y_c = 2 + (1 if dx >= 2 else 0)
        col = gd_h if dx <= 1 else gd_m
        c.px(15 - dx, y_c, col)
        c.px(16 + dx, y_c, col)
    c.px(15, 1, am_h); c.px(16, 1, am_h)

    # Sculpted slender gold handle descending to y=29 (even symmetry around 15.5)
    for y in range(21, 29):
        hw = 1 if y < 26 else 2
        for dx in range(0, hw):
            c.px(15 - dx, y, gd_h if dx == hw - 1 else gd_m)
            c.px(16 + dx, y, gd_d if dx == hw - 1 else gd_m)
    c.px(15, 29, am_m); c.px(16, 29, am_m)

    c.add_outline(ink)
    c.binarize_alpha(128)
    c.clean_orphans()
    out = os.path.join(TEX_ITEM, "kings_tomb_locator.png")
    c.save(out)
    print(f"[GEN] {out}")


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def main():
    for d in (TEX_BLOCK, TEX_ENTITY, TEX_ITEM, MOD_BLOCK, MOD_ITEM, BS_DIR):
        os.makedirs(d, exist_ok=True)
    make_tomb_warded_stone()
    make_kings_vault_door_gate()
    make_kings_vault_door()
    make_kings_tomb_locator()

    # Blockstates (open=false also uses particle-only kings_vault_door_part; BER draws the 7W x 9H gate)
    write_json(os.path.join(BS_DIR, "tomb_warded_stone.json"), {
        "variants": {"": {"model": "zoltraak_cinematic:block/tomb_warded_stone"}}
    })
    write_json(os.path.join(BS_DIR, "kings_vault_door.json"), {
        "variants": {
            "facing=north,open=false": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
            "facing=south,open=false": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
            "facing=west,open=false": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
            "facing=east,open=false": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
            "facing=north,open=true": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
            "facing=south,open=true": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
            "facing=west,open=true": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
            "facing=east,open=true": {"model": "zoltraak_cinematic:block/kings_vault_door_part"},
        }
    })
    write_json(os.path.join(BS_DIR, "kings_vault_door_part.json"), {
        "variants": {
            "": {"model": "zoltraak_cinematic:block/kings_vault_door_part"}
        }
    })

    # Block models
    write_json(os.path.join(MOD_BLOCK, "tomb_warded_stone.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "zoltraak_cinematic:block/tomb_warded_stone"}
    })
    write_json(os.path.join(MOD_BLOCK, "kings_vault_door.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "zoltraak_cinematic:block/kings_vault_door"}
    })
    write_json(os.path.join(MOD_BLOCK, "kings_vault_door_part.json"), {
        "textures": {"particle": "zoltraak_cinematic:block/kings_vault_door"}
    })

    # Item models
    write_json(os.path.join(MOD_ITEM, "tomb_warded_stone.json"), {
        "parent": "zoltraak_cinematic:block/tomb_warded_stone"
    })
    write_json(os.path.join(MOD_ITEM, "kings_vault_door.json"), {
        "parent": "zoltraak_cinematic:block/kings_vault_door"
    })
    write_json(os.path.join(MOD_ITEM, "kings_tomb_locator.json"), {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "zoltraak_cinematic:item/kings_tomb_locator"}
    })
    print("[OK] Generated all Ruins of the King's Tomb textures, models & blockstates.")


if __name__ == "__main__":
    main()

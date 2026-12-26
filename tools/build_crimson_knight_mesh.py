#!/usr/bin/env python3
"""Rebuild Dragonfall's Crimson Knight mesh from its checked-in base mesh.

The binary format is intentionally kept in sync with KnightRenderer.Body:
27 big-endian floats for nine bone pivots, a big-endian triangle count, then
three vertices per triangle (8 big-endian floats, one bone byte, one glow byte).
Only the Python standard library is required.
"""
from __future__ import annotations

import math
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = Path(__file__).with_name("crimson_knight_base.bin")
OUTPUT = ROOT / "src/main/resources/assets/dragonfall/mesh/crimson_knight.bin"

# Bone order is part of KnightRenderer.Body.PARENT.
ROOT_BONE, LEG_R, LEG_L, TORSO, HEAD, ARM_R, ARM_L, WEAPON, MANE = range(9)

# U coordinates sample the existing 128x16 material strip: charcoal, steel,
# oxblood and emissive crimson. V stays central to avoid edge filtering.
DARK = 0.12
ARMOR = 0.22
STEEL = 0.39
STEEL_HI = 0.46
RED_DARK = 0.68
RED = 0.75
RED_HI = 0.94
V = 0.50

vertices: list[tuple[tuple[float, ...], int, bool]] = []


def vec_sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def normal(a, b, c):
    ab, ac = vec_sub(b, a), vec_sub(c, a)
    n = (ab[1] * ac[2] - ab[2] * ac[1],
         ab[2] * ac[0] - ab[0] * ac[2],
         ab[0] * ac[1] - ab[1] * ac[0])
    length = math.sqrt(sum(x * x for x in n))
    if length < 1.0e-8:
        return (0.0, 0.0, 1.0)
    return tuple(x / length for x in n)


def tri(a, b, c, bone, u=DARK, glow=False, uv=None):
    n = normal(a, b, c)
    coords = uv or ((u, V), (u, V), (u, V))
    for point, tex in zip((a, b, c), coords):
        vertices.append(((point[0], point[1], point[2], tex[0], tex[1], *n), bone, glow))


def quad(a, b, c, d, bone, u=DARK, glow=False):
    tri(a, b, c, bone, u, glow)
    tri(a, c, d, bone, u, glow)


def box(x0, y0, z0, x1, y1, z1, bone, u=DARK, glow=False, edge=None):
    """Six-sided cuboid; edge can give the bevel/side faces a second material."""
    a = (x0, y0, z0); b = (x1, y0, z0); c = (x1, y1, z0); d = (x0, y1, z0)
    e = (x0, y0, z1); f = (x1, y0, z1); g = (x1, y1, z1); h = (x0, y1, z1)
    side = u if edge is None else edge
    quad(a, b, c, d, bone, u, glow)
    quad(f, e, h, g, bone, side, glow)
    quad(e, a, d, h, bone, side, glow)
    quad(b, f, g, c, bone, side, glow)
    quad(d, c, g, h, bone, side, glow)
    quad(e, f, b, a, bone, side, glow)


def plate(points, z_front, z_back, bone, face=ARMOR, edge=STEEL):
    """Extruded polygon in the XY plane, with readable bevel/edge shading."""
    center = (sum(p[0] for p in points) / len(points),
              sum(p[1] for p in points) / len(points))
    front = [(x, y, z_front) for x, y in points]
    back = [(x, y, z_back) for x, y in points]
    fc = (center[0], center[1], z_front)
    bc = (center[0], center[1], z_back)
    for i in range(len(points)):
        j = (i + 1) % len(points)
        tri(fc, front[i], front[j], bone, face)
        tri(bc, back[j], back[i], bone, face)
        quad(front[i], back[i], back[j], front[j], bone, edge)


def pyramid(base, tip, bone, u=ARMOR, edge=STEEL):
    """Four-sided faceted spike with a rectangular base."""
    for i in range(4):
        tri(base[i], base[(i + 1) % 4], tip, bone, u if i % 2 == 0 else edge)
    quad(base[0], base[3], base[2], base[1], bone, edge)


def chain_link(cx, cy, z, bone=ROOT_BONE, scale=1.0, u=STEEL):
    """Small square-link outline in the XY plane, built from four metal bars."""
    w, h, t = 0.34 * scale, 0.58 * scale, 0.12 * scale
    d = 0.18 * scale
    box(cx - w, cy - h, z, cx + w, cy - h + t, z + d, bone, u)
    box(cx - w, cy + h - t, z, cx + w, cy + h, z + d, bone, u)
    box(cx - w, cy - h + t, z, cx - w + t, cy + h - t, z + d, bone, u)
    box(cx + w - t, cy - h + t, z, cx + w, cy + h - t, z + d, bone, u)


def rounded_staff(cx, cy, z0, z1, radius, bone, u, sides=8):
    rings = []
    for z in (z0, z1):
        rings.append([(cx + math.cos(i * math.tau / sides) * radius,
                       cy + math.sin(i * math.tau / sides) * radius, z)
                      for i in range(sides)])
    for i in range(sides):
        j = (i + 1) % sides
        quad(rings[0][i], rings[1][i], rings[1][j], rings[0][j], bone,
             u if i % 2 else min(0.98, u + 0.04))
    # End caps
    c0, c1 = (cx, cy, z0), (cx, cy, z1)
    for i in range(sides):
        j = (i + 1) % sides
        tri(c0, rings[0][j], rings[0][i], bone, u)
        tri(c1, rings[1][i], rings[1][j], bone, u)



def rounded_staff_x(x0, x1, cy, cz, radius, bone, u, sides=8):
    rings = []
    for x in (x0, x1):
        rings.append([(x, cy + math.cos(i * math.tau / sides) * radius,
                       cz + math.sin(i * math.tau / sides) * radius)
                      for i in range(sides)])
    for i in range(sides):
        j = (i + 1) % sides
        quad(rings[0][i], rings[0][j], rings[1][j], rings[1][i], bone,
             u if i % 2 else min(0.98, u + 0.04))
    c0, c1 = (x0, cy, cz), (x1, cy, cz)
    for i in range(sides):
        j = (i + 1) % sides
        tri(c0, rings[0][i], rings[0][j], bone, u)
        tri(c1, rings[1][j], rings[1][i], bone, u)


def build_details():
    # ------------------------------------------------------------------
    # Helm: a sharp visor, cheek plates, crown ridges and swept-back horns.
    # ------------------------------------------------------------------
    for side in (-1, 1):
        # Swept horns rise from the helmet and curve outward/back.
        base = [
            (side * 2.1, -29.1, -1.4),
            (side * 3.3, -29.1, -1.0),
            (side * 3.3, -27.5, 1.0),
            (side * 2.1, -27.5, 1.0),
        ]
        pyramid(base, (side * 5.5, -41.0, 3.8), HEAD, DARK, STEEL)
        # A smaller secondary tine gives the crown a broken, thorned outline.
        base2 = [
            (side * 2.5, -29.0, -2.4),
            (side * 3.5, -29.0, -2.0),
            (side * 3.5, -28.0, -0.6),
            (side * 2.5, -28.0, -0.8),
        ]
        pyramid(base2, (side * 4.1, -35.0, -4.8), HEAD, ARMOR, STEEL)

        # Angular cheek guards on both sides of the helmet.
        cheek = [(side * 2.4, -25.0), (side * 4.2, -23.3),
                 (side * 3.4, -19.4), (side * 1.8, -21.1)]
        plate(cheek, -5.6, -4.5, HEAD, ARMOR, STEEL)
        plate(cheek, 5.5, 4.4, HEAD, ARMOR, STEEL)

    # Crown plate and brow ridge.
    plate([(-3.0, -30.4), (-1.8, -33.0), (1.8, -33.0), (3.0, -30.4),
           (1.7, -28.9), (-1.7, -28.9)], -5.4, -4.5, HEAD, DARK, STEEL)
    for z0, z1 in ((-6.0, -5.3), (5.3, 6.0)):
        box(-3.15, -27.3, z0, 3.15, -26.55, z1, HEAD, DARK, edge=STEEL)
        # Narrow red slit is deliberately emissive, not a large glowing eye block.
        box(-2.7, -26.85, z0 - 0.05, 2.7, -26.52, z1 + 0.05, HEAD, RED_HI, True)
    # Beaked face plate and several small teeth under the visor.
    plate([(-2.4, -24.7), (2.4, -24.7), (1.25, -21.0), (0.0, -19.8),
           (-1.25, -21.0)], -5.8, -4.2, HEAD, DARK, STEEL)
    for x in (-1.55, -0.55, 0.55, 1.55):
        pyramid([(x - 0.22, -22.5, -5.5), (x + 0.22, -22.5, -5.5),
                 (x + 0.16, -21.7, -5.3), (x - 0.16, -21.7, -5.3)],
                (x, -20.7, -5.25), HEAD, STEEL_HI, DARK)

    # ------------------------------------------------------------------
    # Cuirass: layered pauldrons, ribbed chest, abdominal plates and belt.
    # ------------------------------------------------------------------
    for side in (-1, 1):
        shoulder = [(side * 5.8, -18.9), (side * 8.1, -22.2),
                    (side * 13.8, -20.4), (side * 12.3, -16.2),
                    (side * 9.3, -13.9), (side * 6.7, -15.2)]
        plate(shoulder, -5.2, -3.7, TORSO, ARMOR, STEEL_HI)
        plate(shoulder, 5.1, 3.6, TORSO, ARMOR, STEEL)
        # Raised pauldron ridge and outward thorn.
        box(side * 8.4 - 0.65, -20.1, -5.55, side * 8.4 + 0.65, -16.2, -5.1,
            TORSO, STEEL, edge=DARK)
        pyramid([(side * 10.7, -18.6, -4.9), (side * 12.4, -18.2, -4.9),
                 (side * 12.0, -16.7, -3.5), (side * 10.4, -17.0, -3.5)],
                (side * 17.2, -24.2, -0.4), TORSO, ARMOR, STEEL_HI)
        # Rear spikes reinforce the silhouette from side/rear camera angles.
        pyramid([(side * 10.3, -18.7, 3.2), (side * 12.0, -18.4, 3.2),
                 (side * 12.0, -16.8, 4.8), (side * 10.2, -17.0, 4.8)],
                (side * 16.0, -23.0, 6.0), TORSO, DARK, STEEL)

    chest = [(-5.2, -17.7), (-3.3, -19.4), (3.3, -19.4), (5.2, -17.7),
             (4.5, -9.2), (2.5, -7.4), (-2.5, -7.4), (-4.5, -9.2)]
    plate(chest, -5.35, -4.35, TORSO, ARMOR, STEEL_HI)
    plate(chest, 5.25, 4.25, TORSO, ARMOR, STEEL)
    # Central crimson seam and a small angular breast sigil.
    box(-0.42, -17.1, -5.72, 0.42, -8.4, -5.55, TORSO, RED_DARK)
    plate([(-1.0, -15.5), (0.0, -17.2), (1.0, -15.5),
           (0.0, -13.5)], -5.78, -5.55, TORSO, RED, RED_HI)
    plate([(-1.0, -15.5), (0.0, -17.2), (1.0, -15.5),
           (0.0, -13.5)], 5.7, 5.48, TORSO, RED_DARK, RED)

    # Three raised rib plates on either side; mirrored on the back.
    for side in (-1, 1):
        for row, y in enumerate((-10.0, -12.8, -15.5)):
            x0, x1 = (side * 1.6, side * 4.6) if side > 0 else (side * 4.6, side * 1.6)
            zfront = -5.65 + row * 0.08
            box(x0, y, zfront, x1, y + 0.75, zfront + 0.32, TORSO,
                STEEL_HI if row == 0 else STEEL, edge=ARMOR)
            box(x0, y, 5.35, x1, y + 0.75, 5.68, TORSO,
                STEEL if row == 0 else ARMOR, edge=DARK)
        # Side rib plates and rivets.
        for y in (-9.4, -12.2, -15.0):
            box(side * 4.5 - 0.35, y, -4.9, side * 4.5 + 0.35, y + 1.25, -4.45,
                TORSO, DARK, edge=STEEL)
    # Segmented abdomen and heavy belt.
    for y, width in ((-6.4, 4.0), (-3.9, 4.6), (-1.6, 4.1)):
        box(-width, y, -4.8, width, y + 1.3, -4.25, TORSO, ARMOR, edge=STEEL)
    box(-6.2, -2.0, -5.25, 6.2, -0.4, -4.55, ROOT_BONE, DARK, edge=STEEL)
    plate([(-1.7, -2.5), (0.0, -3.2), (1.7, -2.5), (1.3, -0.5),
           (-1.3, -0.5)], -5.8, -5.1, ROOT_BONE, RED_DARK, STEEL)

    # ------------------------------------------------------------------
    # Arms: layered gauntlets, claw fingers and wrist armor.
    # ------------------------------------------------------------------
    for side, bone in ((-1, ARM_R), (1, ARM_L)):
        # Forearm plate, visible on both sides.
        arm_plate = [(side * 8.6, -4.4), (side * 10.2, -9.0),
                     (side * 12.7, -6.6), (side * 13.1, 1.2),
                     (side * 11.2, 5.8), (side * 9.3, 2.2)]
        plate(arm_plate, -4.1, -3.0, bone, ARMOR, STEEL_HI)
        plate(arm_plate, 4.0, 2.9, bone, DARK, STEEL)
        # Knuckle ridge and two angular vambrace fins.
        box(side * 10.0 - 0.55, -1.9, -4.45, side * 10.0 + 0.55, 2.5, -4.0,
            bone, STEEL, edge=DARK)
        pyramid([(side * 11.0, -5.6, -3.3), (side * 12.1, -5.0, -3.3),
                 (side * 12.2, -3.4, -2.5), (side * 10.8, -3.8, -2.5)],
                (side * 14.5, -9.5, -1.3), bone, ARMOR, STEEL)
        # Finger/claw segments at the open left hand and the gripping right hand.
        if side < 0:
            for i, dx in enumerate((-1.0, 0.0, 1.0)):
                x = side * 11.0 + dx
                box(x - 0.32, 4.0, -3.0, x + 0.32, 7.1, -2.35, bone, DARK, edge=STEEL)
                pyramid([(x - 0.28, 6.6, -2.8), (x + 0.28, 6.6, -2.8),
                         (x + 0.25, 7.1, -2.4), (x - 0.25, 7.1, -2.4)],
                        (x + dx * 0.22, 9.0, -2.1), bone, STEEL, DARK)
        else:
            box(9.5, 1.5, -4.7, 12.6, 4.2, -3.9, bone, STEEL, edge=DARK)

    # ------------------------------------------------------------------
    # Waist chains, layered tassets, ragged cloak and greaves.
    # ------------------------------------------------------------------
    for side in (-1, 1):
        for index, y in enumerate((1.2, 3.2, 5.2, 7.2, 9.2)):
            chain_link(side * (5.2 + (index % 2) * 0.28), y, -5.8, ROOT_BONE,
                       0.72, STEEL_HI if index % 2 == 0 else STEEL)
        # Outer tassets with torn, pointed hems.
        points = [(side * 3.0, 0.4), (side * 7.0, 1.2),
                  (side * 9.2, 9.2), (side * 7.1, 17.0),
                  (side * 5.3, 13.0), (side * 4.2, 21.5),
                  (side * 2.3, 16.0)]
        plate(points, -5.05, -4.35, ROOT_BONE, DARK, ARMOR)
        plate(points, 5.0, 4.3, ROOT_BONE, DARK, STEEL)
        # Inset blade-shaped trim on each tasset.
        plate([(side * 4.7, 3.0), (side * 6.3, 4.0),
               (side * 6.5, 13.5), (side * 5.6, 18.0),
               (side * 4.9, 12.0)], -5.35, -5.08, ROOT_BONE, ARMOR, STEEL)
        # Long torn side-cloak points, following the hips rather than the weapon.
        pyramid([(side * 7.0, 5.0, 5.0), (side * 10.0, 5.5, 5.0),
                 (side * 10.5, 13.0, 5.0), (side * 7.5, 12.0, 5.0)],
                (side * 13.2, 27.5, 8.0), ROOT_BONE, DARK, ARMOR)

    # Rear cloak panel with a torn hem and layered folds.
    plate([(-6.0, -1.0), (-8.0, 5.0), (-7.5, 14.0), (-10.0, 23.5),
           (-5.0, 20.0), (-2.0, 27.0), (1.0, 22.0), (5.0, 27.5),
           (7.0, 19.0), (10.0, 24.0), (8.0, 10.0), (6.0, -1.0)],
          6.4, 7.2, ROOT_BONE, DARK, ARMOR)
    plate([(-5.1, 1.5), (-4.0, 9.0), (-5.6, 17.0), (-2.2, 22.0),
           (0.0, 18.0), (2.4, 23.0), (4.8, 15.0), (3.0, 7.0),
           (4.0, 1.5)], 7.35, 7.8, ROOT_BONE, DARK, STEEL)

    # Greaves/boot plates, animated with their respective leg bones.
    for side, bone in ((-1, LEG_R), (1, LEG_L)):
        greave = [(side * 1.2, 9.0), (side * 4.6, 9.0),
                  (side * 4.8, 19.0), (side * 3.9, 23.0),
                  (side * 2.2, 22.0), (side * 1.4, 17.0)]
        plate(greave, -4.7, -3.8, bone, ARMOR, STEEL)
        plate(greave, 4.5, 3.7, bone, DARK, STEEL)
        box(side * 2.8 - 0.55, 20.0, -5.05, side * 2.8 + 0.55, 22.8, -4.55,
            bone, STEEL_HI, edge=DARK)
        pyramid([(side * 1.6, 22.0, -3.8), (side * 4.0, 22.0, -3.8),
                 (side * 4.0, 23.5, -2.5), (side * 1.6, 23.5, -2.5)],
                (side * 2.8, 26.0, -2.0), bone, DARK, STEEL)

    # ------------------------------------------------------------------
    # One continuous, slim crimson double-pointed blade.
    # Both ends taper to needle-sharp points, as in the concept art. There
    # are NO separate spearheads, broad leaf-shaped heads, or crossguards.
    # The grip is wrapped directly around the continuous central blade.
    # ------------------------------------------------------------------
    cy, cz = -1.0, -6.0

    # Each station is (x, half-width, half-thickness). The profile stays
    # narrow along its full length and smoothly narrows to a sharp point at
    # each end instead of flaring into a spearhead.
    stations = (
        (-42.0, 0.10, 0.035),
        (-39.0, 0.28, 0.12),
        (-34.0, 0.58, 0.24),
        (-27.0, 0.88, 0.35),
        (-19.0, 1.10, 0.43),
        (-10.0, 1.22, 0.48),
        (  0.0, 1.28, 0.50),
        ( 10.0, 1.28, 0.50),
        ( 19.0, 1.10, 0.43),
        ( 27.0, 0.88, 0.35),
        ( 34.0, 0.58, 0.24),
        ( 40.0, 0.22, 0.095),
        ( 43.5, 0.055, 0.02),
    )
    rings = []
    for x, width, thick in stations:
        rings.append(((x, cy - width, cz), (x, cy, cz + thick),
                      (x, cy + width, cz), (x, cy, cz - thick)))

    # The four long bevels form a single closed, diamond-section blade.
    for station_index in range(len(rings) - 1):
        a, b = rings[station_index], rings[station_index + 1]
        for edge_index in range(4):
            nxt = (edge_index + 1) % 4
            mat = (RED_HI, RED, RED_DARK, RED_HI)[edge_index]
            quad(a[edge_index], a[nxt], b[nxt], b[edge_index], WEAPON, mat)

    # Acute end-points close the same blade at both extremes. They are
    # simply tapered continuations of the blade, not mounted spearheads.
    left_tip = (-43.5, cy, cz)
    right_tip = (45.0, cy, cz)
    for edge_index in range(4):
        nxt = (edge_index + 1) % 4
        quad(left_tip, rings[0][nxt], rings[0][edge_index], rings[0][edge_index],
             WEAPON, RED_HI if edge_index in (0, 3) else RED_DARK)
        quad(rings[-1][edge_index], rings[-1][nxt], right_tip, right_tip,
             WEAPON, RED_HI if edge_index in (0, 3) else RED_DARK)

    # A compact dark hand-wrap sits around the middle; narrow steel-red
    # binding rings are flush with it and never project as crossguards.
    rounded_staff_x(0.4, 13.2, cy, cz, 0.78, WEAPON, DARK, 8)
    for x in (0.8, 3.0, 5.2, 7.4, 9.6, 11.8, 13.0):
        rounded_staff_x(x, x + 0.22, cy, cz, 0.84, WEAPON, STEEL, 8)

    # Small forged facets along the blade's centerline add the irregular
    # crimson highlights visible in the artwork without creating blade heads.
    for x, half_width in ((-25.0, 0.72), (-16.0, 0.88), (19.0, 0.88), (28.0, 0.68)):
        box(x - 0.16, cy - half_width, cz - 0.06,
            x + 0.16, cy + half_width, cz + 0.06, WEAPON,
            RED_DARK, edge=RED_HI)

    # A short hanging chain is attached near the weapon hand, not to a guard.
    for i, y in enumerate((1.0, 2.3, 3.6, 4.9, 6.2, 7.5)):
        chain_link(22.8 + (i % 2) * 0.25, y, -6.8, WEAPON, 0.65,
                   STEEL_HI if i % 2 == 0 else STEEL)


def read_base():
    raw = BASE.read_bytes()
    if len(raw) < 112:
        raise ValueError(f"Base mesh is truncated: {BASE}")
    triangle_count = struct.unpack_from(">I", raw, 108)[0]
    expected = 112 + triangle_count * 3 * 34
    if expected != len(raw):
        raise ValueError(f"Base mesh length mismatch: expected {expected}, found {len(raw)}")
    records = []
    offset = 112
    for _ in range(triangle_count * 3):
        values = struct.unpack_from(">8f", raw, offset)
        bone, glow = struct.unpack_from(">BB", raw, offset + 32)
        offset += 34
        if bone >= 9 or not all(math.isfinite(x) for x in values):
            raise ValueError("Base mesh contains an invalid vertex")
        if bone != WEAPON:  # replace the original spear/staff geometry
            records.append((values, bone, bool(glow)))
    return records


def main():
    global vertices
    records = read_base()
    vertices = []
    build_details()
    records.extend(vertices)
    if len(records) % 3:
        raise ValueError("Mesh vertex count must be divisible by three")

    # World-space bind-pose pivots; the renderer applies the existing hierarchy
    # and attack channels around these anatomical joints.
    pivots = (
        (0.0, 0.0, 0.0),       # root / waist
        (-3.0, 0.0, -0.3),     # right hip
        (3.0, 0.0, -0.3),      # left hip
        (0.0, -5.0, 0.0),      # torso / waist hinge
        (0.0, -20.0, 0.0),     # helmet / neck
        (-9.0, -11.0, 0.0),    # right shoulder
        (9.0, -11.0, 0.0),     # left shoulder / weapon arm
        (11.0, -1.0, -6.0),    # weapon grip, held across the torso
        (0.0, -27.0, 4.0),     # mane attachment
    )

    with OUTPUT.open("wb") as out:
        out.write(struct.pack(">27f", *(x for p in pivots for x in p)))
        out.write(struct.pack(">I", len(records) // 3))
        for values, bone, glow in records:
            out.write(struct.pack(">8fBB", *values, bone, int(glow)))

    # Re-read the finished file to catch accidental format drift immediately.
    final = OUTPUT.read_bytes()
    count = struct.unpack_from(">I", final, 108)[0]
    if 112 + count * 3 * 34 != len(final):
        raise RuntimeError("Generated mesh failed its binary-size check")
    print(f"Wrote {OUTPUT.relative_to(ROOT)}: {count:,} triangles, {len(final):,} bytes")


if __name__ == "__main__":
    main()

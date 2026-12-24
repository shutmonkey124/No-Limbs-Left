"""Generates the limb wheel's sector textures (original, nothing copied from the game).

    python tools/wheel_texture.py

Writes src/main/resources/assets/nolimbsleft/textures/gui/limb_wheel_<part>.png: 256x256 each, the whole
wheel's square, one sector of the ring drawn in it where it sits (client.grab.LimbWheel.SECTORS: the
head on top, the held player's left arm on the right, then their left leg, right leg and right arm,
clockwise). White, tinted when drawn: a soft fill that brightens outwards and a bright rim. Keep the
spans here and in LimbWheel in step. Deterministic.
"""

import math
import os

import numpy as np
from PIL import Image

SIZE = 256
INNER = 44.0
OUTER = 124.0
GAP = 3.0
RIM = 2.2
SAMPLES = 4

# Sector -> (start, end) angles in degrees, clockwise from the right, y down (as on screen).
SECTORS = {
    "head": (240.0, 300.0),
    "left_arm": (300.0, 375.0),
    "left_leg": (15.0, 90.0),
    "right_leg": (90.0, 165.0),
    "right_arm": (165.0, 240.0),
}

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "nolimbsleft", "textures", "gui")


def sector(start, end):
    n = SIZE * SAMPLES
    offsets = (np.arange(n) + 0.5) / SAMPLES
    x, y = np.meshgrid(offsets, offsets)
    dx = x - SIZE / 2.0
    dy = y - SIZE / 2.0
    r = np.hypot(dx, dy)
    angle = np.degrees(np.arctan2(dy, dx)) % 360.0
    middle = math.radians((start + end) / 2.0)
    half = math.radians((end - start) / 2.0)
    # Distance (texels) to either straight edge of the sector, the gap being GAP wide along each edge.
    rel = (np.radians(angle) - middle + math.pi) % (2 * math.pi) - math.pi
    side = r * np.sin(half - np.abs(rel)) - GAP / 2.0
    inside = (r >= INNER) & (r <= OUTER) & (np.abs(rel) <= half) & (side >= 0)
    edge = np.minimum.reduce([r - INNER, OUTER - r, side])
    shade = 0.55 + 0.35 * (r - INNER) / (OUTER - INNER)
    value = np.where(edge < RIM, 1.0, shade)
    alpha = np.where(inside, np.where(edge < RIM, 1.0, 0.82), 0.0)
    value = value.reshape(SIZE, SAMPLES, SIZE, SAMPLES).mean(axis=(1, 3))
    alpha = alpha.reshape(SIZE, SAMPLES, SIZE, SAMPLES).mean(axis=(1, 3))
    rgba = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    lit = np.where(alpha > 0, value, 0)
    rgba[..., 0:3] = np.clip(lit * 255, 0, 255).astype(np.uint8)[..., None]
    rgba[..., 3] = np.clip(alpha * 255, 0, 255).astype(np.uint8)
    return rgba


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, (start, end) in SECTORS.items():
        path = os.path.join(OUT, "limb_wheel_" + name + ".png")
        Image.fromarray(sector(start, end), "RGBA").save(path)
        print("wrote", os.path.normpath(path))


if __name__ == "__main__":
    main()

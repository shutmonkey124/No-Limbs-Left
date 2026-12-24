"""Generates the mod's original gore textures (pixel art, nothing copied from the game).

    python tools/gore_textures.py

Writes, under src/main/resources/assets/nolimbsleft/textures/entity/:
  gore.png            128x128 atlas of the torn-limb and spine materials (tiles listed in TILES, read by
                      client.gore.GoreMaterial: keep both in step)
  blood_splatter.png  128x64 sheet of the blood on blocks and bodies (pictures listed in SPLATTERS, read
                      by client.gore.BloodPicture: keep both in step)
  gore_ichor.png, blood_ichor.png
                      the same two for a body with a shell (a spider): pale flesh, dark green blood

Deterministic: the same script always writes the same pixels.
"""

import math
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "nolimbsleft",
                   "textures", "entity")

# Tiles of gore.png: name -> (u, v, width, height), in texels.
TILES = {
    "flesh": (0, 0, 32, 16),
    "flesh_dark": (32, 0, 32, 16),
    "fat": (0, 16, 16, 16),
    "sinew": (16, 16, 16, 16),
    "bone": (32, 16, 16, 16),
    "marrow": (48, 16, 16, 16),
    "blood": (0, 32, 16, 16),
    "clot": (16, 32, 16, 16),
    "wound_edge": (32, 32, 16, 16),
    "vertebra": (48, 32, 16, 16),
    "disc": (0, 48, 16, 16),
    "cavity": (16, 48, 16, 16),
    "dermis": (32, 48, 16, 16),
    "cartilage": (48, 48, 16, 16),
    # Fibres along the tile's height, for what runs along a limb or hangs from it.
    "muscle": (64, 0, 32, 32),
    "tendon": (96, 0, 16, 32),
    "membrane": (112, 0, 16, 32),
    "muscle_end": (64, 32, 32, 16),
    "bone_break": (96, 32, 16, 16),
    "marrow_core": (112, 32, 16, 16),
    "vessel": (64, 48, 16, 32),
    "fat_strand": (80, 48, 16, 32),
    # Bodies of bone or wood, broken: nothing red.
    "bone_dry": (96, 48, 16, 16),
    "marrow_dry": (112, 48, 16, 16),
    "wood_raw": (96, 64, 16, 32),
    "brain": (0, 64, 16, 16),
    "gut": (16, 64, 16, 16),
    "lung": (32, 64, 16, 16),
    # An iron golem, torn: its plates' bright edges, the dark between them and its cast core, the core's ember, its vines.
    "iron_raw": (0, 96, 32, 16),
    "iron_cast": (32, 96, 16, 16),
    "iron_hollow": (48, 96, 16, 16),
    "ember": (64, 96, 16, 16),
    "vine": (80, 96, 16, 32),
    # A creeper, torn: nothing red.
    "powder": (112, 112, 16, 16),
    "leaf": (96, 112, 16, 16),
    "stalk": (112, 80, 16, 32),
}

# Pictures of blood_splatter.png: name -> (u, v, width, height), in texels.
SPLATTERS = {
    "splat": [(i * 16, 0, 16, 16) for i in range(4)],
    "smear": [(i * 16, 16, 16, 16) for i in range(3)],
    "body_run": [(48, 16, 8, 16), (56, 16, 8, 16)],
    "pool": [(0, 32, 32, 32), (32, 32, 32, 32)],
    "streak": [(64, 0, 32, 16), (64, 16, 32, 16)],
    "spray": [(64, 32, 16, 16), (80, 32, 16, 16)],
    "wall_run": [(96 + i * 8, 0, 8, 32) for i in range(4)],
}


def hexrgb(value):
    value = value.lstrip("#")
    return np.array([int(value[i:i + 2], 16) for i in (0, 2, 4)], dtype=float)


def palette(colors, t):
    """Picks along a list of colours by t in [0, 1] (array), with no blending: pixel art steps."""
    colors = [hexrgb(c) for c in colors]
    index = np.clip((t * len(colors)).astype(int), 0, len(colors) - 1)
    out = np.zeros(t.shape + (3,))
    for i, color in enumerate(colors):
        out[index == i] = color
    return out


def smooth_noise(rng, height, width, cell):
    """Value noise: random values on a coarse grid, bilinearly blended, wrapped."""
    gh, gw = max(1, height // cell), max(1, width // cell)
    grid = rng.random((gh + 1, gw + 1))
    grid[-1, :] = grid[0, :]
    grid[:, -1] = grid[:, 0]
    ys = np.linspace(0, gh, height, endpoint=False)
    xs = np.linspace(0, gw, width, endpoint=False)
    y0 = ys.astype(int)
    x0 = xs.astype(int)
    fy = (ys - y0)[:, None]
    fx = (xs - x0)[None, :]
    a = grid[y0][:, x0]
    b = grid[y0][:, x0 + 1]
    c = grid[y0 + 1][:, x0]
    d = grid[y0 + 1][:, x0 + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def fibers(rng, height, width, horizontal=True):
    """Muscle fibres: rows (or columns) of slowly varying shade, a few darker grooves."""
    length, across = (width, height) if horizontal else (height, width)
    lines = np.zeros((across, length))
    for i in range(across):
        base = rng.random() * 0.5 + 0.25
        drift = np.cumsum(rng.normal(0, 0.08, length))
        lines[i] = base + drift - drift.mean()
        if rng.random() < 0.3:
            lines[i] -= 0.35
    return lines if horizontal else lines.T


def sprinkle(img, rng, mask_prob, color, region=None):
    h, w, _ = img.shape
    spots = rng.random((h, w)) < mask_prob
    if region is not None:
        spots &= region
    img[spots] = hexrgb(color)


def bundles(rng, length, across, colors, groove, fascia, min_width=2, max_width=5, waviness=1.0):
    """
    Muscle seen along its fibres, {length} texels along and {across} across: bundles a few texels thick,
    each lit from above (a light row, its body, a dark row), wavering a little, dark grooves or pale
    fascia between them. Fibres run along axis 1.
    """
    shades = [hexrgb(c) for c in colors]
    top = len(shades) - 1
    img = np.zeros((across, length, 3))
    wave = smooth_noise(rng, 1, length, max(4, length // 4))[0]
    row = 0
    profile = []
    while row < across + 3:
        width = int(rng.integers(min_width, max_width + 1))
        tone = rng.uniform(0.25, 0.75)
        for r in range(width):
            t = r / max(1, width - 1)
            profile.append((tone + 0.22 - 0.40 * t, None))
        profile.append((0.0, "fascia" if rng.random() < 0.35 else "groove"))
        row += width + 1
    grain = smooth_noise(rng, across, length, 4)
    for x in range(length):
        shift = int(round((wave[x] - 0.5) * 2 * waviness)) + 1
        for y in range(across):
            level, kind = profile[min(len(profile) - 1, max(0, y + shift))]
            if kind == "groove":
                img[y, x] = hexrgb(groove)
            elif kind == "fascia" and grain[y, x] > 0.35:
                img[y, x] = hexrgb(fascia)
            elif kind == "fascia":
                img[y, x] = hexrgb(groove)
            else:
                value = level + 0.35 * (grain[y, x] - 0.5)
                img[y, x] = shades[int(np.clip(round(value * top), 0, top))]
    return img


def flesh_tile(rng, width, height, dark):
    if dark:
        colors = ["#30060a", "#46090e", "#5b0d12", "#721318", "#8a1c1f"]
        img = bundles(rng, width, height, colors, "#260508", "#7a3b38")
        glints = "#b55a52"
    else:
        colors = ["#5a0b10", "#771218", "#94191e", "#af2526", "#c63a34", "#d9574b"]
        img = bundles(rng, width, height, colors, "#4c0a0e", "#c9837a")
        glints = "#f3b0a2"
    # Wet glints: short dashes along the lightest fibres.
    light = img[:, :, 0] >= hexrgb(colors[-2])[0]
    for _ in range(2 if dark else 4):
        ys, xs = np.nonzero(light)
        if len(ys) == 0:
            break
        i = rng.integers(0, len(ys))
        img[ys[i], xs[i]:min(width, xs[i] + rng.integers(1, 4))] = hexrgb(glints)
    return img


def muscle_tile(rng, width, height):
    """The same muscle, its fibres down the tile's height."""
    colors = ["#560a0f", "#731117", "#90181d", "#ab2425", "#c23731", "#d65246"]
    img = bundles(rng, height, width, colors, "#4a090d", "#c9837a", 2, 4, 1.4).transpose(1, 0, 2)
    # Blood soaking it towards its torn end (down).
    soak = smooth_noise(rng, height, width, 4) + np.linspace(-0.75, 0.35, height)[:, None]
    img[soak > 0.62] = img[soak > 0.62] * np.array([0.72, 0.5, 0.5])
    return img


def muscle_end_tile(rng, width, height):
    """Muscle cut across: the ends of its fibres, round and glistening, dark between them."""
    img = np.zeros((height, width, 3))
    img[:] = hexrgb("#5b0c11")
    tone = smooth_noise(rng, height, width, 4)
    shades = ["#7a1218", "#941a1f", "#ad2727", "#c23a34"]
    for y in range(height):
        for x in range(width):
            if (x + (y // 2) % 2) % 2 == 0 or rng.random() < 0.45:
                pick = np.clip(tone[y, x] + rng.uniform(-0.2, 0.2), 0, 0.999)
                img[y, x] = hexrgb(shades[int(pick * len(shades))])
    sprinkle(img, rng, 0.05, "#e88a7c", tone > 0.5)
    sprinkle(img, rng, 0.06, "#3a060a", tone < 0.4)
    return img


def fat_tile(rng, size):
    """Yellow fat in lobules: a light middle, an orange rim, blood in the creases."""
    points = rng.random((14, 2)) * size
    yy, xx = np.mgrid[0:size, 0:size]
    distances = np.stack([np.hypot((xx - px + size / 2) % size - size / 2, (yy - py + size / 2) % size - size / 2)
                          for px, py in points])
    ordered = np.sort(distances, axis=0)
    crease = ordered[1] - ordered[0]
    tone = np.clip(1.0 - ordered[0] / 3.4, 0, 0.999)
    img = palette(["#c08048", "#d09a5c", "#deb573", "#ebcd8e"], tone)
    img[crease < 0.8] = hexrgb("#9c4f35")
    sprinkle(img, rng, 0.45, "#861b1b", crease < 0.8)
    sprinkle(img, rng, 0.10, "#96281f")
    sprinkle(img, rng, 0.10, "#f7e3b4", tone > 0.6)
    return img


def sinew_tile(rng, size):
    img = bundles(rng, size, size, ["#a86a62", "#c9948a", "#dfb9ae", "#eed5cb", "#faeee6"], "#a0605a", "#f7e6dc", 1, 3).transpose(1, 0, 2)
    sprinkle(img, rng, 0.05, "#a3242a")
    return img


def tendon_tile(rng, width, height):
    """A tendon or ligament down the tile: pearly cords, frayed and bloody towards its torn end (down)."""
    img = bundles(rng, height, width, ["#b98d80", "#d3b2a4", "#e6d0c3", "#f3e6db", "#fffaf2"], "#b08a7e", "#fdf3ea", 1, 3).transpose(1, 0, 2)
    soak = smooth_noise(rng, height, width, 3) + np.linspace(-0.7, 0.55, height)[:, None]
    img[soak > 0.75] = hexrgb("#c56a5f")
    img[soak > 0.95] = hexrgb("#8f1c1f")
    return img


def membrane_tile(rng, width, height):
    """A torn sheet of skin or connective tissue: thin, veined, with holes (transparent) growing towards its end (down)."""
    tone = smooth_noise(rng, height, width, 4)
    img = palette(["#8f2f2e", "#b0524a", "#cb7c6e", "#dfa494"], np.clip(tone, 0, 0.999))
    vein = np.abs(smooth_noise(rng, height, width, 8) - 0.5) < 0.05
    img[vein] = hexrgb("#6d1018")
    sprinkle(img, rng, 0.05, "#f2c9ba", tone > 0.6)
    holes = smooth_noise(rng, height, width, 4) + np.linspace(-0.35, 0.25, height)[:, None] > 0.72
    alpha = np.where(holes, 0, 255)
    rim = ~holes & (np.roll(holes, 1, 0) | np.roll(holes, -1, 0) | np.roll(holes, 1, 1) | np.roll(holes, -1, 1))
    img[rim] = hexrgb("#e9b9a6")
    return np.dstack([img, alpha])


def vessel_tile(rng, width, height):
    """Blood vessels down the tile: arteries (its left half) red and muscular, veins (its right half) dark and bluish."""
    img = np.zeros((height, width, 3))
    for x in range(width):
        artery = x < width // 2
        shades = ["#8c1a22", "#b8323a", "#d9595a", "#a3252d"] if artery else ["#3a1430", "#552044", "#74365c", "#451838"]
        img[:, x] = hexrgb(shades[x % 4])
    rings = rng.random(height) < 0.2
    img[rings] *= 0.82
    sprinkle(img, rng, 0.03, "#f0a9a0")
    img[height - 6:] *= np.linspace(0.9, 0.55, 6)[:, None, None]
    return img


def fat_strand_tile(rng, width, height):
    """Fat pulled into a string: beads of it along a thread, thinning and bloody towards its end (down)."""
    img = np.vstack([fat_tile(rng, width), fat_tile(rng, width)])
    soak = smooth_noise(rng, height, width, 3) + np.linspace(-0.7, 0.5, height)[:, None]
    img[soak > 0.8] = hexrgb("#a8372c")
    return img


def dermis_tile(rng, size):
    """The thickness of the skin, and its underside: pale pink, beaded with fat, bleeding."""
    tone = smooth_noise(rng, size, size, 2)
    img = palette(["#8a332e", "#a04a41", "#b56354", "#c67d6b"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.06, "#d9ad72", tone > 0.4)
    sprinkle(img, rng, 0.18, "#7c1418", tone < 0.5)
    return img


def cartilage_tile(rng, size):
    """The smooth head of a joint: warm ivory, close to the bone's own, hardly any grain."""
    tone = np.clip(0.8 * smooth_noise(rng, size, size, 8) + 0.2 * smooth_noise(rng, size, size, 4), 0, 0.999)
    img = palette(["#d8caa6", "#dfd2b0", "#e6dabb", "#ece2c6"], tone)
    return img


def bone_tile(rng, size):
    """Bone along its length: ivory, long hairline cracks and pits, lit along one edge, blood on it."""
    tone = 0.45 * fibers(rng, size, size, horizontal=False) + 0.55 * smooth_noise(rng, size, size, 4)
    img = palette(["#b5a27c", "#cdbd98", "#ddd1b1", "#ebe2c9", "#f6f0df"], np.clip(tone + 0.08, 0, 0.999))
    for _ in range(3):
        x, y = int(rng.integers(0, size)), int(rng.integers(0, size // 2))
        for _ in range(int(rng.integers(4, 9))):
            img[min(size - 1, y), x % size] = hexrgb("#8d7852")
            img[min(size - 1, y), (x + 1) % size] = hexrgb("#f8f3e4")
            y += 1
            x += int(rng.integers(-1, 2)) if rng.random() < 0.4 else 0
    smear = smooth_noise(rng, size, size, 3) + np.linspace(0.35, -0.45, size)[:, None]
    img[smear > 0.85] = hexrgb("#8e1a1c")
    img[(smear > 0.78) & (smear <= 0.85)] = hexrgb("#b4524a")
    return img


def bone_break_tile(rng, size):
    """Freshly broken bone: bright, granular, pink where the blood reached it."""
    tone = smooth_noise(rng, size, size, 1)
    img = palette(["#d9c7a4", "#ece0c4", "#f7f0de", "#fffdf4"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.10, "#d99c8a")
    sprinkle(img, rng, 0.05, "#a8433c")
    return img


def bone_dry_tile(rng, size):
    """A dry bone's broken wall: pale, chalky."""
    img = palette(["#cfc6b2", "#ddd6c4", "#e9e4d6", "#f4f1e8"], np.clip(smooth_noise(rng, size, size, 2), 0, 0.999))
    sprinkle(img, rng, 0.05, "#b5aa92")
    return img


def marrow_dry_tile(rng, size):
    """Inside a dry bone: a dark, dusty honeycomb."""
    img = palette(["#2b2621", "#3a332c", "#4b4238", "#5f5547"], np.clip(smooth_noise(rng, size, size, 1), 0, 0.999))
    sprinkle(img, rng, 0.08, "#857a66")
    return img


def wood_raw_tile(rng, width, height):
    """Wood torn open: pale fibres down the tile, a few dark ones."""
    return bundles(rng, height, width, ["#c39a5e", "#d3ad70", "#e0c086", "#ecd29d"], "#a37a45", "#f3dfb3", 1, 3).transpose(1, 0, 2)


def iron_raw_tile(rng, width, height):
    """Iron plate torn through: bright, drawn into ridges along the tear, dark pits, a rust fleck or two."""
    ridges = fibers(rng, height, width, horizontal=False)
    tone = 0.6 * ridges + 0.4 * smooth_noise(rng, height, width, 2)
    img = palette(["#6d6863", "#8c8680", "#aea79f", "#cdc6bd", "#e6e0d8", "#fbf8f3"], np.clip(tone + 0.12, 0, 0.999))
    sprinkle(img, rng, 0.05, "#4c4742", tone < 0.45)
    sprinkle(img, rng, 0.03, "#8a5a38")
    return img


def iron_cast_tile(rng, size):
    """Cast iron broken across: coarse dark grains, some catching the light."""
    tone = 0.5 * smooth_noise(rng, size, size, 1) + 0.5 * smooth_noise(rng, size, size, 4)
    img = palette(["#322d29", "#433d38", "#554e48", "#6a625b"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.07, "#978e85", tone > 0.5)
    sprinkle(img, rng, 0.04, "#5e3b24")
    return img


def iron_hollow_tile(rng, size):
    """Between the plates and the core: near black, rusted."""
    tone = smooth_noise(rng, size, size, 3)
    img = palette(["#120e0b", "#1b1511", "#261d16", "#33271d"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.07, "#4e3220", tone > 0.5)
    return img


def ember_tile(rng, size):
    """What moves it: a low glow in the cracks of black slag."""
    warp = smooth_noise(rng, size, size, 4) - 0.5
    vein = np.abs(smooth_noise(rng, size, size, 5) - 0.5 + 0.25 * warp)
    img = palette(["#ffd27a", "#ff9a3c", "#e0641f", "#8f3412", "#3f180b", "#23100a"], np.clip(vein * 3.4, 0, 0.999))
    sprinkle(img, rng, 0.03, "#ffe9b0", vein < 0.1)
    return img


def vine_tile(rng, width, height):
    """A vine down the tile, its fibres paler towards its torn end."""
    img = bundles(rng, height, width, ["#39521f", "#4a6a28", "#5d8233", "#739a42"], "#2b3f18", "#8bab58", 1, 3).transpose(1, 0, 2)
    fade = smooth_noise(rng, height, width, 3) + np.linspace(-0.8, 0.4, height)[:, None]
    img[fade > 0.7] = hexrgb("#a9b878")
    return img


def brain_tile(rng, size):
    """Brain: greyish pink folds, lit on their upper side, dark winding furrows, a few vessels."""
    yy, xx = np.mgrid[0:size, 0:size].astype(float)
    warp = smooth_noise(rng, size, size, 4) * 7.0
    fold = np.sin((xx + warp) * 1.55) * np.cos((yy - warp) * 1.25)
    img = palette(["#7c4a4c", "#a8716d", "#c48f87", "#d8aaa0", "#e8c3b8"], np.clip(fold * 0.5 + 0.5, 0, 0.999))
    sprinkle(img, rng, 0.05, "#8e2529", fold < 0.0)
    return img


def gut_tile(rng, size):
    """Bowels: loops lying side by side, round and wet, thin vessels across them."""
    img = np.zeros((size, size, 3))
    loop = ["#8a4038", "#b9685a", "#d58c79", "#e6a892", "#c0705f"]
    wave = smooth_noise(rng, 1, size, 4)[0]
    for x in range(size):
        for y in range(size):
            img[y, x] = hexrgb(loop[int(y + round(wave[x] * 2)) % len(loop)])
    img[:, ::5] *= 0.9
    sprinkle(img, rng, 0.05, "#a02c2c")
    sprinkle(img, rng, 0.03, "#f6d2c4")
    return img


def lung_tile(rng, size):
    """Lung: dull pink sponge, small dark hollows, bluish patches."""
    tone = 0.6 * smooth_noise(rng, size, size, 4) + 0.4 * smooth_noise(rng, size, size, 1)
    img = palette(["#8d4a50", "#a9626a", "#bf7b80", "#cf9496"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.12, "#6e3139")
    sprinkle(img, rng, 0.05, "#e2b3b0", tone > 0.5)
    return img


def powder_tile(rng, size):
    """Gunpowder: dark grey grains, a few pale, black between them."""
    tone = 0.35 * smooth_noise(rng, size, size, 4) + 0.65 * rng.random((size, size))
    img = palette(["#1b1b1d", "#29292c", "#38383b", "#474749", "#58585a"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.07, "#7d7d7c")
    sprinkle(img, rng, 0.03, "#a5a39c")
    sprinkle(img, rng, 0.08, "#101012")
    return img


def leaf_tile(rng, size):
    """The thickness of a creeper's leafy skin: pale green pith, veins, moss."""
    tone = 0.6 * smooth_noise(rng, size, size, 2) + 0.4 * rng.random((size, size))
    img = palette(["#4f7a34", "#6b9a45", "#8ab75a", "#a9cf74"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.10, "#c9e29a", tone > 0.45)
    sprinkle(img, rng, 0.12, "#33541f", tone < 0.5)
    return img


def stalk_tile(rng, width, height):
    """A green stalk down the tile, stringy, paler where it is torn (down)."""
    img = bundles(rng, height, width, ["#2c4a1c", "#3d6627", "#527f35", "#6c9a48", "#8bb560"], "#223a16", "#b4d08a", 1, 3).transpose(1, 0, 2)
    torn = smooth_noise(rng, height, width, 3) + np.linspace(-0.7, 0.55, height)[:, None]
    img[torn > 0.75] = hexrgb("#a9c67e")
    img[torn > 0.95] = hexrgb("#d3e2ae")
    return img


def marrow_core_tile(rng, size):
    """Marrow inside a broken bone: dark red jelly, spongy bone showing through."""
    tone = smooth_noise(rng, size, size, 2)
    img = palette(["#38070a", "#560d10", "#761a19", "#973227", "#b85440"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.10, "#d9b48c", tone > 0.45)
    sprinkle(img, rng, 0.05, "#f3a596", tone > 0.6)
    return img


def marrow_tile(rng, size):
    c = (size - 1) / 2.0
    yy, xx = np.mgrid[0:size, 0:size]
    r = np.sqrt((xx - c) ** 2 + (yy - c) ** 2)
    angle = np.arctan2(yy - c, xx - c)
    jag = 1.0 + 0.9 * np.sin(angle * 5 + rng.random() * 6) * (rng.random((size, size)) > 0.4)
    inner = c - 1.7 - jag * 0.5
    tone = smooth_noise(rng, size, size, 2)
    img = palette(["#3e0d08", "#5a170e", "#7a2a17", "#9a4228", "#b8664a"], np.clip(tone, 0, 0.999))
    ring = r > inner
    bone = palette(["#bfae86", "#d8cba7", "#ebe2c8"], np.clip(smooth_noise(rng, size, size, 3), 0, 0.999))
    img[ring] = bone[ring]
    img[(r > inner - 0.9) & ~ring] = hexrgb("#c79a7a")
    sprinkle(img, rng, 0.08, "#2a0604", ~ring)
    return img


def blood_tile(rng, size, colors, gloss):
    tone = smooth_noise(rng, size, size, 4)
    img = palette(colors, np.clip(tone, 0, 0.999))
    sprinkle(img, rng, gloss, "#c8423e", tone > 0.65)
    return img


def wound_edge_tile(rng, size):
    tone = smooth_noise(rng, size, size, 2)
    img = palette(["#5f0a0e", "#7f1216", "#9c1b1e", "#b52a29", "#c94238"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.07, "#e7a07f", tone > 0.6)
    sprinkle(img, rng, 0.03, "#f6cfc0", tone > 0.7)
    return img


def vertebra_tile(rng, size):
    """Spongy bone of a vertebra: pale, pitted, ridged across, streaked with blood."""
    tone = 0.45 * fibers(rng, size, size) + 0.55 * smooth_noise(rng, size, size, 3)
    img = palette(["#9c8462", "#b9a37c", "#cfbd97", "#e0d3b2", "#ece3cb"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.07, "#8a6f50")
    sprinkle(img, rng, 0.03, "#6b5238", tone < 0.35)
    for y in range(0, size, 5):
        img[y, rng.random(size) < 0.6] = hexrgb("#a88f6a")
    smear = smooth_noise(rng, size, size, 3) + np.linspace(-0.4, 0.3, size)[None, :]
    img[smear > 0.82] = hexrgb("#8a1a1b")
    img[(smear > 0.74) & (smear <= 0.82)] = hexrgb("#b0574c")
    return img


def disc_tile(rng, size):
    """The disc between two vertebrae: glossy, bluish white cartilage in rings, pink at the rim."""
    c = (size - 1) / 2.0
    yy, xx = np.mgrid[0:size, 0:size]
    ring = np.sqrt((xx - c) ** 2 + ((yy - c) * 1.6) ** 2) / c
    tone = np.clip(0.65 - 0.35 * ring + 0.25 * smooth_noise(rng, size, size, 3), 0, 0.999)
    img = palette(["#c49a98", "#d9c3c0", "#e5dcd8", "#eef0ef", "#f6fbfb"], tone)
    sprinkle(img, rng, 0.05, "#ffffff", tone > 0.6)
    sprinkle(img, rng, 0.04, "#b4524a", tone < 0.3)
    return img


def cavity_tile(rng, size):
    """The hole the spine left: dark, wet, clotted."""
    tone = smooth_noise(rng, size, size, 3)
    img = palette(["#120102", "#1d0203", "#2a0405", "#3a0607", "#4f0a0b"], np.clip(tone, 0, 0.999))
    sprinkle(img, rng, 0.03, "#7a1214", tone > 0.6)
    return img


def write_gore():
    rng = np.random.default_rng(1337)
    atlas = np.zeros((128, 128, 4), dtype=np.uint8)

    def put(name, rgb):
        u, v, w, h = TILES[name]
        atlas[v:v + h, u:u + w, :3] = np.clip(rgb[:, :, :3], 0, 255).astype(np.uint8)
        atlas[v:v + h, u:u + w, 3] = rgb[:, :, 3] if rgb.shape[2] == 4 else 255

    put("flesh", flesh_tile(rng, 32, 16, dark=False))
    put("flesh_dark", flesh_tile(rng, 32, 16, dark=True))
    put("fat", fat_tile(rng, 16))
    put("sinew", sinew_tile(rng, 16))
    put("bone", bone_tile(rng, 16))
    put("marrow", marrow_tile(rng, 16))
    put("blood", blood_tile(rng, 16, ["#4f0407", "#640609", "#7a0b0d", "#8c1012"], 0.06))
    put("clot", blood_tile(rng, 16, ["#240203", "#330405", "#430608", "#52090b"], 0.015))
    put("wound_edge", wound_edge_tile(rng, 16))
    put("vertebra", vertebra_tile(rng, 16))
    put("disc", disc_tile(rng, 16))
    put("cavity", cavity_tile(rng, 16))
    put("dermis", dermis_tile(rng, 16))
    put("cartilage", cartilage_tile(rng, 16))
    put("muscle", muscle_tile(rng, 32, 32))
    put("tendon", tendon_tile(rng, 16, 32))
    put("membrane", membrane_tile(rng, 16, 32))
    put("muscle_end", muscle_end_tile(rng, 32, 16))
    put("bone_break", bone_break_tile(rng, 16))
    put("marrow_core", marrow_core_tile(rng, 16))
    put("vessel", vessel_tile(rng, 16, 32))
    put("fat_strand", fat_strand_tile(rng, 16, 32))
    put("bone_dry", bone_dry_tile(rng, 16))
    put("marrow_dry", marrow_dry_tile(rng, 16))
    put("wood_raw", wood_raw_tile(rng, 16, 32))
    put("brain", brain_tile(rng, 16))
    put("gut", gut_tile(rng, 16))
    put("lung", lung_tile(rng, 16))
    put("iron_raw", iron_raw_tile(rng, 32, 16))
    put("iron_cast", iron_cast_tile(rng, 16))
    put("iron_hollow", iron_hollow_tile(rng, 16))
    put("ember", ember_tile(rng, 16))
    put("vine", vine_tile(rng, 16, 32))
    # Their own numbers: tiles added before or after change nothing in them.
    rng = np.random.default_rng(7001)
    put("powder", powder_tile(rng, 16))
    put("leaf", leaf_tile(rng, 16))
    put("stalk", stalk_tile(rng, 16, 32))
    Image.fromarray(atlas, "RGBA").save(os.path.join(OUT, "gore.png"))


BLOOD_DEEP = "#430406"
BLOOD_BODY = "#530608"
BLOOD_EDGE = "#6c0a0d"
BLOOD_GLINT = "#942f29"


def blood_picture(rng, field, glints=0.05):
    """
    Blood lying on a surface where {field} is above 0 (higher: thicker): a lighter thin rim, darker where it
    is thick, lit along its upper left edge as something wet, a few glints.
    """
    height, width = field.shape
    inside = field > 0
    padded = np.pad(field, 1, constant_values=-1.0)
    lit = inside & ((padded[:-2, 1:-1] <= 0) | (padded[1:-1, :-2] <= 0))
    rim = inside & ((padded[2:, 1:-1] <= 0) | (padded[1:-1, 2:] <= 0) | (field < 0.22))
    out = np.zeros((height, width, 4))
    out[inside, :3] = hexrgb(BLOOD_BODY)
    out[inside & (field > 0.5), :3] = hexrgb(BLOOD_DEEP)
    out[inside, 3] = 240
    out[rim, :3] = hexrgb(BLOOD_BODY)
    out[rim, 3] = 225
    out[lit, :3] = hexrgb(BLOOD_EDGE)
    out[lit, 3] = 230
    gloss = inside & ~lit & ~rim & (rng.random((height, width)) < glints)
    out[gloss, :3] = hexrgb(BLOOD_GLINT)
    return out


def blobs_field(width, height, blobs):
    """The highest of round blobs (x, y, radius), 1 in their middle and 0 at their rim, below 0 outside."""
    yy, xx = np.mgrid[0:height, 0:width].astype(float)
    field = np.full((height, width), -1.0)
    for x, y, radius in blobs:
        field = np.maximum(field, 1.0 - np.hypot(xx - x, yy - y) / radius)
    return field


def splat(rng, size, blobs, spread, satellites, stretch=1.0, angle=0.0):
    """One splatter: overlapping round blobs around the centre, thin spikes thrown out of it, loose droplets."""
    c = (size - 1) / 2.0
    ca, sa = math.cos(angle), math.sin(angle)
    parts = []

    def add(u, v, radius):
        u *= stretch
        parts.append((c + u * ca - v * sa, c + u * sa + v * ca, radius))

    for _ in range(blobs):
        bx, by = rng.normal(0, spread, 2)
        add(bx, by, rng.uniform(2.0, 3.4))
    for _ in range(satellites):
        theta = rng.uniform(0, 2 * math.pi)
        reach = rng.uniform(4.8, 6.8)
        if rng.random() < 0.6:
            for step in np.arange(2.0, reach - 0.8, 0.7):
                add(math.cos(theta) * step / stretch, math.sin(theta) * step, 0.95)
        add(math.cos(theta) * reach / stretch, math.sin(theta) * reach, rng.uniform(0.8, 1.35))
    return blood_picture(rng, blobs_field(size, size, parts))


def streak(rng, width, height):
    """Blood that landed at a slant or was dragged (towards the right): thick where it hit, thinning to threads and droplets."""
    middle = (height - 1) / 2.0
    parts = [(4.5, middle, 3.4), (6.5, middle + rng.uniform(-0.8, 0.8), 3.0)]
    for _ in range(4):
        y = middle + rng.uniform(-2.6, 2.6)
        reach = rng.uniform(width * 0.5, width * 0.85)
        for x in np.arange(6.0, reach, 0.8):
            parts.append((x, y + (y - middle) * 0.25 * x / width, 2.2 * (1.0 - x / (reach + 4.0)) + 0.35))
        parts.append((min(width - 2.0, reach + rng.uniform(1.5, 4.0)), y + (y - middle) * 0.3, rng.uniform(0.7, 1.2)))
    return blood_picture(rng, blobs_field(width, height, parts))


def spray(rng, size):
    """A fine spatter: droplets only."""
    parts = [(rng.uniform(1.5, size - 2.5), rng.uniform(1.5, size - 2.5), rng.choice([0.7, 0.9, 1.1, 1.6], p=[0.4, 0.3, 0.2, 0.1]))
             for _ in range(13)]
    return blood_picture(rng, blobs_field(size, size, parts), 0.0)


def pool(rng, size):
    """A pool of blood: one wide, lobed shape, thick and glossy, a long light on it."""
    c = (size - 1) / 2.0
    yy, xx = np.mgrid[0:size, 0:size].astype(float)
    angle = np.arctan2(yy - c, xx - c)
    radius = np.hypot(xx - c, yy - c)
    edge = np.full((size, size), size * 0.40)
    for lobes in (2, 3, 5, 7):
        edge += size * 0.055 / math.sqrt(lobes) * 1.6 * np.sin(lobes * angle + rng.uniform(0, 2 * math.pi))
    field = 1.0 - radius / np.minimum(edge, size / 2.0 - 0.6)
    out = blood_picture(rng, field, 0.0)
    # The sky in it: a broken light along its upper left, inside the rim.
    band = np.abs(field - 0.30) < 0.045
    side = np.cos(angle - math.radians(225.0)) > 0.55
    shine = band & side & (rng.random((size, size)) < 0.75)
    out[shine, :3] = hexrgb(BLOOD_GLINT)
    out[shine & (rng.random((size, size)) < 0.15), :3] = hexrgb("#c9695c")
    return out


def wall_run(rng, width, height):
    """One drip run down a wall, its heavy end at the bottom (the picture is let down with it)."""
    x = width / 2.0 - 0.5
    parts = []
    drift = x
    for y in range(height - 3):
        if rng.random() < 0.10:
            drift = min(x + 1, max(x - 1, drift + rng.choice([-1, 1])))
        parts.append((drift, y, 0.75 if rng.random() < 0.75 else 1.1))
    parts += [(drift, height - 4.0, 1.5), (drift, height - 3.0, 1.75)]
    out = blood_picture(rng, blobs_field(width, height, parts), 0.03)
    # Thinner, almost dry, where it has run past.
    out[:, :, 3] *= np.linspace(0.72, 1.0, height)[:, None]
    return out


def drips(rng, width, height):
    """Blood run down a body: a smear at the top and a few drips of different lengths, each ending in a drop."""
    out = np.zeros((height, width, 4))
    top = int(rng.integers(2, 4))
    ragged = rng.integers(0, 2, width)
    for x in range(width):
        out[ragged[x]:top + int(rng.integers(0, 2)), x, :3] = hexrgb(BLOOD_BODY)
        out[ragged[x]:top + int(rng.integers(0, 2)), x, 3] = 235
    columns = [x for x in range(width) if rng.random() < 0.6] or [width // 2]
    for x in columns:
        length = int(rng.integers(top + 4, height + 1))
        out[top:length, x, :3] = hexrgb(BLOOD_BODY)
        out[top:length, x, 3] = 230
        out[top:max(top, length - 4), x, 3] = 200
        out[length - 2:length, x, :3] = hexrgb(BLOOD_DEEP)
        out[length - 2, x, :3] = hexrgb(BLOOD_EDGE)
    return out


def write_splatter():
    rng = np.random.default_rng(4242)
    sheet = np.zeros((64, 128, 4))

    def put(name, index, picture):
        u, v, w, h = SPLATTERS[name][index]
        sheet[v:v + h, u:u + w] = picture

    for i in range(4):
        put("splat", i, splat(rng, 16, blobs=4 + i, spread=1.0 + 0.25 * i, satellites=4 + i))
    for i in range(3):
        put("smear", i, splat(rng, 16, blobs=5, spread=0.9, satellites=3 + i, stretch=1.6 + 0.2 * i, angle=rng.uniform(0, math.pi)))
    for i in range(2):
        put("body_run", i, drips(rng, 8, 16))
        put("pool", i, pool(rng, 32))
        put("streak", i, streak(rng, 32, 16))
        put("spray", i, spray(rng, 16))
    for i in range(4):
        put("wall_run", i, wall_run(rng, 8, 32))
    Image.fromarray(np.clip(sheet, 0, 255).astype(np.uint8), "RGBA").save(os.path.join(OUT, "blood_splatter.png"))


# What a tile of gore.png turns to under a shell, dark to light: its wet ones, and all the others.
ICHOR_WET = ("blood", "clot", "cavity", "wound_edge")
ICHOR_BLOOD = ["#0a1a12", "#12291c", "#1b3b29", "#285039", "#3a684b", "#5a8a66"]
ICHOR_FLESH = ["#3c4a35", "#65724f", "#8b9670", "#a9b18b", "#c4c9a7", "#dde0c6"]


def recoloured(img, colors):
    """{img} in {colors}, dark to light, by its brightness against its own."""
    light = img[..., :3].astype(float) @ np.array([0.42, 0.42, 0.16])
    shown = img[..., 3] > 0
    if not shown.any():
        return img
    low, high = np.percentile(light[shown], [3, 97])
    out = img.copy()
    out[..., :3] = palette(colors, np.clip((light - low) / max(1.0, high - low), 0.0, 0.999))
    return out


def write_ichor():
    gore = np.array(Image.open(os.path.join(OUT, "gore.png")).convert("RGBA"))
    for name, (u, v, w, h) in TILES.items():
        tile = np.s_[v:v + h, u:u + w]
        gore[tile] = recoloured(gore[tile], ICHOR_BLOOD if name in ICHOR_WET else ICHOR_FLESH)
    Image.fromarray(gore, "RGBA").save(os.path.join(OUT, "gore_ichor.png"))
    blood = np.array(Image.open(os.path.join(OUT, "blood_splatter.png")).convert("RGBA"))
    Image.fromarray(recoloured(blood, ICHOR_BLOOD), "RGBA").save(os.path.join(OUT, "blood_ichor.png"))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    write_gore()
    write_splatter()
    write_ichor()

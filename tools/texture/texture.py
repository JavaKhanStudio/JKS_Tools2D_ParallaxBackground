"""texture (r568): bake a texture into a finished page's atlas, so a page feels made of a material (paper first).

Simon on r568: « texture, process we can use on a element to make it feel a certain way »; on d23: the texture is baked
into the strips' pixels (no shader, no CSS), « easy to apply, and applied after. So we can test multiple bakes on one
base image ». So this runs on a page that is already done (a Ficelle MeS card: <visuel>/img/card/<WxH>/p.jplax with its
.atlas and .webp) and writes a NEW folder: the base is only read, every bake of it sits beside the others.

    python3 tools/texture/texture.py BASE_DIR OUT_DIR --recipe cut-paper [--seed 7] [--set grain.amount=0.1 ...]
    python3 tools/texture/texture.py --list

BASE_DIR holds one or more pages (*.jplax) and their atlases (*.atlas, pages .webp or .png). OUT_DIR gets the same
files: the .jplax copied as they are (nothing moves: the layers keep their places, sizes and speeds), each atlas copied,
each atlas page image rewritten with the recipe baked into every region, and texture.json naming the base, the recipe
and its numbers, so a bake can be made again.

A region is textured on its own, its noise seeded by its NAME (not by where the packer put it), and the noise is
periodic across the region, so a strip that tiles has no seam. Only the region's pixels change: the gutter between
regions stays as it was. Nothing is random beyond the seed: the same base, recipe and seed give the same bytes.

A RECIPE is a list of steps, each a function below with its numbers (RECIPES, or a .json file of the same shape):
    tone      paper colour: lightens toward the paper's white, takes some saturation out (gouache, card stock)
    grain     fine paper grain: the lightness modulated by small-scale noise
    fibres    long thin fibres, lighter and darker, at random angles (kraft, rice paper)
    mottle    paper's formation: a soft cloudiness a few tens of pixels across
    bevel     a cut sheet's edge: lighter where it faces the light, darker where it faces away
    tooth     cold-press tooth: a bumpy height lit from one side (watercolour paper)
    deckle    torn edges: the silhouette's edge eaten by noise, a light rim of torn paper core along it
    halo      cut-paper lift: a soft shadow around the silhouette, on what is behind it (inside the region only)
"""
import argparse
import json
import os
import re
import shutil
import sys
import zlib

import numpy as np
from PIL import Image

RECIPES = {
    "grain": [
        {"step": "grain", "amount": 0.035, "size": 1.0},
        {"step": "mottle", "amount": 0.025, "size": 18.0},
    ],
    "card-stock": [
        {"step": "tone", "paper": "#f4eedf", "lift": 0.10, "desaturate": 0.12},
        {"step": "mottle", "amount": 0.03, "size": 18.0},
        {"step": "grain", "amount": 0.03, "size": 1.0},
        {"step": "fibres", "amount": 0.03, "length": 30, "width": 0.8},
    ],
    "watercolour": [
        {"step": "tone", "paper": "#f7f1e3", "lift": 0.08, "desaturate": 0.08},
        {"step": "tooth", "amount": 0.14, "size": 5.0, "light": 135},
        {"step": "mottle", "amount": 0.04, "size": 24.0},
    ],
    "kraft": [
        {"step": "tone", "paper": "#d9b98c", "lift": 0.12, "desaturate": 0.20},
        {"step": "mottle", "amount": 0.04, "size": 18.0},
        {"step": "fibres", "amount": 0.06, "length": 50, "width": 1.0},
        {"step": "grain", "amount": 0.035, "size": 1.2},
    ],
    "cut-paper": [
        {"step": "tone", "paper": "#f4eedf", "lift": 0.06, "desaturate": 0.10},
        {"step": "mottle", "amount": 0.03, "size": 18.0},
        {"step": "grain", "amount": 0.025, "size": 1.0},
        {"step": "bevel", "amount": 0.30, "width": 1.2, "light": 110},
        {"step": "halo", "amount": 0.45, "blur": 6.0, "dx": 3.0, "dy": 4.0},
    ],
    "torn-paper": [
        {"step": "tone", "paper": "#f4eedf", "lift": 0.06, "desaturate": 0.10},
        {"step": "mottle", "amount": 0.03, "size": 18.0},
        {"step": "grain", "amount": 0.025, "size": 1.0},
        {"step": "deckle", "depth": 0.6, "size": 1.6, "wander": 0.8, "rim": 1.8, "rimLight": 0.5},
        {"step": "halo", "amount": 0.40, "blur": 6.0, "dx": 3.0, "dy": 4.0},
    ],
}


# ---- periodic noise: white noise shaped in the frequency domain, so it wraps across the region ---------------------

def _freqs(h, w):
    fy = np.fft.fftfreq(h)[:, None]
    fx = np.fft.fftfreq(w)[None, :]
    return fy, fx


def _normalise(a):
    a = a - a.mean()
    s = a.std()
    return a / s if s > 0 else a


def band_noise(rng, h, w, size):
    """Noise whose features are about `size` px across, mean 0, deviation 1, periodic on both axes."""
    white = rng.standard_normal((h, w))
    fy, fx = _freqs(h, w)
    sigma = 1.0 / (2.0 * np.pi * max(size, 0.3))
    gain = np.exp(-(fx ** 2 + fy ** 2) / (2 * sigma ** 2))
    return _normalise(np.real(np.fft.ifft2(np.fft.fft2(white) * gain)))


def fibre_noise(rng, h, w, length, width, angles=5):
    """Long thin streaks: noise stretched along a few random directions, summed; periodic."""
    fy, fx = _freqs(h, w)
    white = np.fft.fft2(rng.standard_normal((h, w)))
    out = np.zeros((h, w))
    for theta in rng.uniform(0, np.pi, angles):
        c, s = np.cos(theta), np.sin(theta)
        along, across = fx * c + fy * s, -fx * s + fy * c
        sa, sc = 1.0 / (2 * np.pi * length), 1.0 / (2 * np.pi * width)
        gain = np.exp(-(along ** 2) / (2 * sa ** 2) - (across ** 2) / (2 * sc ** 2))
        out += np.real(np.fft.ifft2(white * gain))
    out = _normalise(out)
    # keep the strongest streaks only: fibres, not a wash
    return np.sign(out) * np.maximum(np.abs(out) - 1.2, 0) * 2.0


def gauss(a, sigma):
    """A periodic gaussian blur by FFT (the region wraps, as its noise does)."""
    if sigma <= 0:
        return a
    h, w = a.shape
    fy, fx = _freqs(h, w)
    gain = np.exp(-2 * (np.pi ** 2) * (sigma ** 2) * (fx ** 2 + fy ** 2))
    return np.real(np.fft.ifft2(np.fft.fft2(a) * gain))


def shift(a, dx, dy):
    """Sub-pixel periodic shift by FFT."""
    h, w = a.shape
    fy, fx = _freqs(h, w)
    return np.real(np.fft.ifft2(np.fft.fft2(a) * np.exp(-2j * np.pi * (fx * dx + fy * dy))))


def hex_rgb(text):
    text = text.lstrip("#")
    return np.array([int(text[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64) / 255.0


# ---- the steps: each takes rgb (h, w, 3) in 0..1, alpha (h, w) in 0..1 and a numpy Generator --------------------

def step_tone(rgb, alpha, rng, paper="#f4eedf", lift=0.08, desaturate=0.1):
    grey = rgb.mean(axis=2, keepdims=True)
    rgb = rgb + (grey - rgb) * desaturate
    return rgb + (hex_rgb(paper) - rgb) * lift, alpha


def step_grain(rgb, alpha, rng, amount=0.06, size=1.0):
    n = band_noise(rng, *alpha.shape, size)
    return rgb * (1 + amount * n)[..., None], alpha


def step_fibres(rgb, alpha, rng, amount=0.05, length=40, width=1.2):
    n = fibre_noise(rng, *alpha.shape, length, width)
    return rgb * (1 + amount * n)[..., None], alpha


def step_mottle(rgb, alpha, rng, amount=0.03, size=18.0):
    """Paper's formation: the fibres lie thicker in some places, a soft cloudiness a few tens of pixels across."""
    n = band_noise(rng, *alpha.shape, size)
    return rgb * (1 + amount * n)[..., None], alpha


def step_bevel(rgb, alpha, rng, amount=0.25, width=1.2, light=110):
    """A cut sheet's edge catching the light: the silhouette's edge lighter where it faces `light` (degrees, 90 up), darker
    where it faces away, `width` px into the sheet."""
    pad = int(np.ceil(width * 3)) + 2
    soft = gauss(padded(alpha, pad), width)[pad:-pad, pad:-pad]
    gy, gx = np.gradient(soft)
    a = np.radians(light)
    facing = -(gx * np.cos(a) - gy * np.sin(a))  # the edge's outward normal against the light, y down in the image
    facing = np.clip(facing * width * 2.5, -1, 1) * (alpha > 0.5)
    rgb = np.where(facing[..., None] > 0, rgb + (1 - rgb) * (amount * facing)[..., None], rgb * (1 + amount * facing)[..., None])
    return rgb, alpha


def step_tooth(rgb, alpha, rng, amount=0.2, size=6.0, light=135):
    height = band_noise(rng, *alpha.shape, size) + 0.5 * band_noise(rng, *alpha.shape, size / 2.5)
    gy, gx = np.gradient(height)
    a = np.radians(light)
    shade = -(gx * np.cos(a) + gy * -np.sin(a))  # light from `light` degrees, y up
    shade = shade / (np.abs(shade).std() * 3 + 1e-9)
    return rgb * (1 + amount * shade)[..., None], alpha


def padded(a, pad):
    """Edge-replicated by `pad` px on every side: the silhouette's math must not wrap (a strip's bottom would cast its
    shadow at its top) and a region's border is where the strip goes on, not an edge to tear."""
    return np.pad(a, pad, mode="edge")


def warp(a, dx, dy):
    """`a` sampled at (x + dx, y + dy), bilinear, clamped at the borders."""
    h, w = a.shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float64)
    x = np.clip(xx + dx, 0, w - 1)
    y = np.clip(yy + dy, 0, h - 1)
    x0, y0 = np.floor(x).astype(int), np.floor(y).astype(int)
    x1, y1 = np.minimum(x0 + 1, w - 1), np.minimum(y0 + 1, h - 1)
    fx, fy = x - x0, y - y0
    return (a[y0, x0] * (1 - fx) * (1 - fy) + a[y0, x1] * fx * (1 - fy)
            + a[y1, x0] * (1 - fx) * fy + a[y1, x1] * fx * fy)


def step_deckle(rgb, alpha, rng, depth=0.8, size=1.6, wander=1.2, rim=2.0, rimLight=0.5):
    """Torn edges: the silhouette's edge pushed in and out by up to about `depth` px of noise (a warp: a thin spire
    wobbles, it is not eaten), never past the region's border; a rim `rim` px wide inside the new edge lightened toward
    white, as the torn paper's core shows."""
    pad = int(np.ceil((depth + wander) * 3 + rim * 3)) + 2
    a = padded(alpha, pad)
    h, w = a.shape
    # fine jags (`depth` px at about `size` px apart) on a slow wander (`wander` px over about 12 px): torn, not melted
    dx = band_noise(rng, h, w, size) * depth + band_noise(rng, h, w, 12.0) * wander
    dy = band_noise(rng, h, w, size) * depth + band_noise(rng, h, w, 12.0) * wander
    torn = warp(a, dx, dy)
    torn = np.clip((torn - 0.5) * 1.6 + 0.5, 0, 1)
    new_alpha = torn[pad:-pad, pad:-pad]
    inner = gauss(padded(new_alpha, pad), rim)[pad:-pad, pad:-pad]
    rim_mask = np.clip((1 - inner) * 2.0, 0, 1) * np.clip(new_alpha * 2, 0, 1)
    rim_mask *= 0.6 + 0.4 * np.clip(band_noise(rng, *alpha.shape, 1.5) * 0.5 + 0.5, 0, 1)
    rgb = rgb + (1 - rgb) * (rimLight * rim_mask)[..., None]
    return rgb, new_alpha


def step_halo(rgb, alpha, rng, amount=0.4, blur=6.0, dx=3.0, dy=4.0):
    """A shadow of the silhouette, shifted (dx right, dy DOWN in the image) and blurred, drawn where the region is
    transparent: on whatever is behind it. Black at `amount` alpha at most."""
    pad = int(np.ceil(blur * 3 + max(abs(dx), abs(dy)))) + 2
    shadow = gauss(shift(padded(alpha, pad), dx, dy), blur)[pad:-pad, pad:-pad]
    shadow = np.clip(shadow, 0, 1) * amount
    out_a = alpha + shadow * (1 - alpha)
    # colour: what was there over black shadow, un-premultiplied
    safe = np.where(out_a > 1e-6, out_a, 1)
    rgb = rgb * (alpha / safe)[..., None]
    return rgb, out_a


QUALITY = 90

STEPS = {"mottle": step_mottle, "bevel": step_bevel, "tone": step_tone, "grain": step_grain, "fibres": step_fibres, "tooth": step_tooth,
         "deckle": step_deckle, "halo": step_halo}


# ---- the bake ---------------------------------------------------------------------------------------------------

def region_seed(seed, name):
    return zlib.crc32(f"{seed}/{name}".encode()) & 0xFFFFFFFF


def bake_region(pixels, recipe, seed):
    """pixels: uint8 (h, w, 4). Returns the baked uint8 (h, w, 4). Fully transparent pixels keep their colour."""
    rgb = pixels[..., :3].astype(np.float64) / 255.0
    alpha = pixels[..., 3].astype(np.float64) / 255.0
    rng = np.random.default_rng(seed)
    for spec in recipe:
        args = {k: v for k, v in spec.items() if k != "step"}
        rgb, alpha = STEPS[spec["step"]](rgb, alpha, rng, **args)
    out = np.empty_like(pixels)
    out[..., :3] = np.clip(np.round(rgb * 255), 0, 255).astype(np.uint8)
    out[..., 3] = np.clip(np.round(alpha * 255), 0, 255).astype(np.uint8)
    clear = out[..., 3] == 0
    out[clear, :3] = pixels[clear, :3]
    return out


def read_atlas(path):
    """libGDX atlas: [(page file, [(region name, x, y, w, h, rotate)])]. A line is read by its colon, not its indent."""
    pages, page, region = [], None, None
    with open(path, encoding="utf-8") as f:
        lines = [ln.rstrip("\n") for ln in f]
    for raw in lines:
        line = raw.strip()
        if not line:
            page = None
            continue
        if ":" not in line:
            if page is None:
                page = (line, [])
                pages.append(page)
            else:
                region = {"name": line, "rotate": False}
                page[1].append(region)
            continue
        key, value = (s.strip() for s in line.split(":", 1))
        if region is not None and page[1] and page[1][-1] is region:
            if key == "xy":
                region["x"], region["y"] = (int(v) for v in value.split(","))
            elif key == "size":
                region["w"], region["h"] = (int(v) for v in value.split(","))
            elif key == "rotate":
                region["rotate"] = value in ("true", "90")
    return pages


def bake_page_image(src, dst, regions, recipe, seed, quality=QUALITY):
    im = Image.open(src).convert("RGBA")
    px = np.array(im)
    for r in regions:
        x, y, w, h = r["x"], r["y"], r["w"], r["h"]
        if r["rotate"]:
            w, h = h, w
        box = px[y:y + h, x:x + w]
        baked = bake_region(np.rot90(box, -1) if r["rotate"] else box, recipe, region_seed(seed, r["name"]))
        px[y:y + h, x:x + w] = np.rot90(baked, 1) if r["rotate"] else baked
    out = Image.fromarray(px, "RGBA")
    if dst.lower().endswith(".webp"):
        # lossy as Ficelle's cards are (plaxify's write_page: 82, alpha 100), a little higher so the grain survives;
        # exact keeps the colour under alpha 0 (the bleed plaxify wrote there)
        out.save(dst, "WEBP", quality=quality, alpha_quality=100, method=6, exact=True)
    else:
        out.save(dst, "PNG", optimize=True)


def load_recipe(name):
    if name in RECIPES:
        return RECIPES[name]
    with open(name, encoding="utf-8") as f:
        return json.load(f)


def apply_sets(recipe, sets):
    """--set step.key=value (the first step of that name), or step#2.key=value for its second."""
    recipe = json.loads(json.dumps(recipe))
    for s in sets:
        m = re.fullmatch(r"(\w+)(?:#(\d+))?\.(\w+)=(.+)", s)
        if not m:
            raise SystemExit("--set wants step.key=value, got " + s)
        step, nth, key, value = m.group(1), int(m.group(2) or 1), m.group(3), m.group(4)
        hits = [spec for spec in recipe if spec["step"] == step]
        if len(hits) < nth:
            hits = [{"step": step}]
            recipe.append(hits[0])
            nth = 1
        try:
            hits[nth - 1][key] = json.loads(value)
        except json.JSONDecodeError:
            hits[nth - 1][key] = value
    return recipe


def bake(base, out, recipe, seed, recipe_name, quality=QUALITY):
    base, out = os.path.abspath(base), os.path.abspath(out)
    if base == out:
        raise SystemExit("OUT_DIR is BASE_DIR: a bake never writes over its base")
    atlases = sorted(f for f in os.listdir(base) if f.endswith(".atlas"))
    if not atlases:
        raise SystemExit("no .atlas in " + base)
    os.makedirs(out, exist_ok=True)
    for f in sorted(os.listdir(base)):
        if f.endswith((".jplax", ".atlas")):
            shutil.copyfile(os.path.join(base, f), os.path.join(out, f))
    done = set()
    for a in atlases:
        for image, regions in read_atlas(os.path.join(base, a)):
            if image in done:
                continue
            done.add(image)
            bake_page_image(os.path.join(base, image), os.path.join(out, image), regions, recipe, seed, quality)
    with open(os.path.join(out, "texture.json"), "w", encoding="utf-8") as f:
        json.dump({"base": base, "recipe": recipe_name, "seed": seed, "quality": quality, "steps": recipe}, f, indent=1)
        f.write("\n")


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("base", nargs="?")
    p.add_argument("out", nargs="?")
    p.add_argument("--recipe", default="grain", help="a name in RECIPES or a .json file")
    p.add_argument("--seed", type=int, default=7)
    p.add_argument("--set", action="append", default=[], help="step.key=value, e.g. grain.amount=0.1")
    p.add_argument("--quality", type=int, default=QUALITY, help="a .webp page's lossy quality (a .png is lossless)")
    p.add_argument("--list", action="store_true")
    a = p.parse_args(argv)
    if a.list:
        for name, steps in RECIPES.items():
            print(name.ljust(12), ", ".join(s["step"] for s in steps))
        return 0
    if not a.base or not a.out:
        p.error("BASE_DIR and OUT_DIR, or --list")
    recipe = apply_sets(load_recipe(a.recipe), a.set)
    bake(a.base, a.out, recipe, a.seed, a.recipe, a.quality)
    steps = ", ".join(s["step"] for s in recipe)
    print(f"baked {a.recipe} ({steps}) -> {a.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

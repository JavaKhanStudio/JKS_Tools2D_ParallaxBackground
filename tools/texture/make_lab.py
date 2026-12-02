"""The texture lab's data (r568): every recipe of texture.py baked over every base in core/test-data/texture.

    python3 tools/texture/make_lab.py [OUT]      OUT defaults to core/build/texture-lab (never committed)

A base is a folder of core/test-data/texture: its page (p.jplax, .atlas, .webp) and base.json, the screen it was baked
for and its --wide (the margin lib/plaxcard.js keeps round what a screen sees), which the lab frames by.

Writes OUT/<base>/<take>/p.jplax + p.atlas + p.png for "as baked" (the base itself) and each recipe, and OUT/takes.json
(the lab's list: each take's name and steps). The lab draws PNG: a recipe is baked as the card ships it (lossy .webp at
texture.py's quality), then that .webp's decoded pixels are saved as PNG, so the lab shows the card's own pixels and the
browser build's preloader needs no .webp. A take already baked from the same base and recipe is kept.
"""
import json
import os
import shutil
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import texture  # noqa: E402

BASES = os.path.join(ROOT, "core", "test-data", "texture")
SEED = 7


def to_png(folder):
    """Every .webp atlas page in `folder` as a .png, the atlases renamed to it."""
    for f in os.listdir(folder):
        if f.endswith(".webp"):
            Image.open(os.path.join(folder, f)).convert("RGBA").save(os.path.join(folder, f[:-5] + ".png"))
            os.remove(os.path.join(folder, f))
    for f in os.listdir(folder):
        if f.endswith(".atlas"):
            p = os.path.join(folder, f)
            with open(p, encoding="utf-8") as fh:
                text = fh.read()
            with open(p, "w", encoding="utf-8") as fh:
                fh.write(text.replace(".webp\n", ".png\n"))


def fresh(out, stamp):
    p = os.path.join(out, "stamp.json")
    if not os.path.exists(p):
        return False
    with open(p, encoding="utf-8") as f:
        return json.load(f) == stamp


def main(argv):
    out_root = os.path.abspath(argv[0]) if argv else os.path.join(ROOT, "core", "build", "texture-lab")
    bases = sorted(d for d in os.listdir(BASES) if os.path.isdir(os.path.join(BASES, d)))
    takes = [{"name": "as baked", "dir": "base", "steps": "the card as it ships, no texture"}]
    for name, steps in texture.RECIPES.items():
        takes.append({"name": name, "dir": name, "steps": ", ".join(s["step"] for s in steps)})
    for base in bases:
        src = os.path.join(BASES, base)
        mtime = max(os.path.getmtime(os.path.join(src, f)) for f in os.listdir(src))
        for take in takes:
            out = os.path.join(out_root, base, take["dir"])
            recipe = texture.RECIPES.get(take["dir"])
            stamp = {"base": mtime, "recipe": recipe, "seed": SEED, "quality": texture.QUALITY,
                     "code": os.path.getmtime(texture.__file__)}
            if fresh(out, stamp):
                continue
            shutil.rmtree(out, ignore_errors=True)
            if recipe is None:
                os.makedirs(out)
                for f in os.listdir(src):
                    if f.endswith((".jplax", ".atlas", ".webp", ".png")) and f != "base.json":
                        shutil.copyfile(os.path.join(src, f), os.path.join(out, f))
            else:
                texture.bake(src, out, recipe, SEED, take["dir"])
            to_png(out)
            with open(os.path.join(out, "stamp.json"), "w", encoding="utf-8") as f:
                json.dump(stamp, f)
            print("texture lab:", base, take["name"])
    shown = []
    for base in bases:
        with open(os.path.join(BASES, base, "base.json"), encoding="utf-8") as f:
            meta = json.load(f)
        shown.append({"name": base, "screen": meta["screen"], "wide": meta["wide"]})
    with open(os.path.join(out_root, "takes.json"), "w", encoding="utf-8") as f:
        json.dump({"bases": shown, "takes": takes}, f, indent=1)
        f.write("\n")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

"""r575: the round-4 cumulus (HEAPS) drawn alone, in WebGL, in seconds: no GWT build per try.

    python3 tools/r575-cumulus/probe.py OUT.png [--frag FILE] [--time S] [--times A,B] [--layers JSON] [--style JSON]

r556's probe page (its sky, its settings, its land band), with this round's uniforms: each layer of LAYERS sets u_cloud
(coverage, slots across, softness, seed), u_shape (base, base spread, clock, tallness) and u_tone (light, lining,
opacity, fray). The shader is HEAPS_FRAGMENT read out of CloudsLab.java, or --frag FILE (the body after the HEAD). A
picture to read while tuning, not a test: the lab is what is judged.
"""
import argparse
import json
import os
import re
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))  # tools/: browser.py
sys.path.insert(0, os.path.join(os.path.dirname(HERE), "r556-clouds"))
import probe as r556  # noqa: E402
from browser import launch  # noqa: E402

LAB = os.path.join(HERE, "../../core/browser-test/launcher/jks/tools2d/parallax/browsertest/CloudsLab.java")
# Back to front: foot and height (world units), width (world units), slots across, base and its spread (x the layer's
# height), tallness (a cloud's height over its half width), coverage, haze, pace, seed.
LAYERS = [
    {"foot": 7.5, "height": 7, "width": 60, "slots": 24, "base": 0.35, "spread": 0.4, "tall": 1.1, "coverage": 0.8,
     "haze": 0.5, "speed": 0.35, "seed": 1},
    {"foot": 10, "height": 14, "width": 80, "slots": 14, "base": 0.35, "spread": 0.4, "tall": 1.4, "coverage": 0.55,
     "haze": 0.25, "speed": 0.6, "seed": 5},
    {"foot": 16, "height": 26, "width": 140, "slots": 11, "base": 0.3, "spread": 0.3, "tall": 1.6, "coverage": 0.5,
     "haze": 0.0, "speed": 1, "seed": 11},
]
# CloudsLab.HEAPS_STYLE's (softness, light, lining, opacity, fray); the layers above are the probe's own sky (its land
# band is low), not CloudsLab.HEAPS_LAYERS: the lab places them over its pages' land.
STYLE = {"soft": 0.1, "light": 1.6, "lining": 0.6, "opacity": 1, "fray": 0.45}

PAGE = r556.PAGE.replace(
    """      u(cloud, 'u_cloud', L.coverage, L.lobes, L.slot, cfg.style.soft);
      u(cloud, 'u_shape', L.base, L.tall, (time * cfg.churn) % 100, L.seed);
      u(cloud, 'u_tone', cfg.style.flat, cfg.style.rim, cfg.style.opacity, cfg.style.wisps);""",
    """      u(cloud, 'u_cloud', L.coverage, L.slots, cfg.style.soft, L.seed);
      u(cloud, 'u_shape', L.base, L.spread, time * cfg.churn, L.tall);
      u(cloud, 'u_tone', cfg.style.light, cfg.style.lining, cfg.style.opacity, cfg.style.fray);""")
# The sky writes alpha 1; the clouds keep it so: a cloud's soft edge otherwise lets the page's white through, an outline.
PAGE = PAGE.replace("gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);",
                    "gl.blendFuncSeparate(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA, gl.ONE, gl.ONE_MINUS_SRC_ALPHA);")
assert PAGE != r556.PAGE, "r556's probe page changed: its uniform lines are not found"


def lab_body():
    """HEAPS_FRAGMENT's GLSL after its HEAD, out of CloudsLab.java."""
    with open(LAB, encoding="utf-8") as f:
        java = f.read()
    start = java.index("static final String HEAPS_FRAGMENT = HEAD")
    text = java[start:java.index(";\n\n", start)]
    return "".join(json.loads('"' + piece.replace("\t", "\\t") + '"') for piece in re.findall(r'\+ "((?:[^"\\]|\\.)*)"', text))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("out")
    ap.add_argument("--time", type=float, default=0)
    ap.add_argument("--times", default="")
    ap.add_argument("--scroll", type=float, default=0)
    ap.add_argument("--churn", type=float, default=0.05)
    ap.add_argument("--frag", default="")
    ap.add_argument("--only", type=int, default=-1)
    ap.add_argument("--width", type=int, default=1520)
    ap.add_argument("--height", type=int, default=503)
    ap.add_argument("--style", default="{}")
    ap.add_argument("--layers", default="[]", help="JSON list of per-layer overrides, back to front")
    a = ap.parse_args()
    if a.frag:
        with open(a.frag, encoding="utf-8") as f:
            body = f.read()
    else:
        body = lab_body()
    layers = [dict(L) for L in LAYERS]
    for L, over in zip(layers, json.loads(a.layers)):
        L.update(over)
    cfg = {"width": a.width, "height": a.height, "worldW": r556.WORLD_W, "settings": r556.SETTINGS, "layers": layers,
           "style": {**STYLE, **json.loads(a.style)}, "only": a.only, "churn": a.churn, "sky": r556.SKY,
           "cloud": r556.HEAD + body + r556.TAIL}
    from playwright.sync_api import sync_playwright
    chrome = os.environ.get("CHROME") or shutil.which("google-chrome") or shutil.which("chromium")
    with sync_playwright() as p:
        browser = launch(p, chrome)
        page = browser.new_page(viewport={"width": a.width, "height": a.height})
        page.set_content(PAGE.replace("CONFIG", json.dumps(cfg)))
        page.wait_for_function("window.ready === true")
        errors = page.evaluate("window.errors")
        if errors:
            sys.exit("the shader does not compile:\n" + "\n".join(errors))
        times = [float(t) for t in a.times.split(",")] if a.times else [a.time]
        for n, t in enumerate(times):
            page.evaluate("([t, s]) => window.draw(t, s)", [t, a.scroll])
            out = a.out if len(times) == 1 else a.out.replace(".png", f"-{n}.png")
            page.locator("#c").screenshot(path=out)
            print("still:", out)
        browser.close()


if __name__ == "__main__":
    main()

#!/usr/bin/env bash
# The texture lab (r568): a finished page (Ficelle's deux-generaux MeS card, core/test-data/texture) drawn twice by the
# real reader compiled with GWT, in WebGL, each panel's atlas one take: the card as baked, or a recipe of
# tools/texture/texture.py baked over it (tools/texture/make_lab.py, into core/build/texture-lab, first). Choices: A's and
# B's take, the view (the card, its middle at 1:1, x3), the base; a slider: the camera's drift.
#   tools/texture-lab.sh                 the lab: a Chrome window, served until it closes
#   tools/texture-lab.sh --shot F.png    one still, headless (3 s in)
#   tools/texture-lab.sh --views DIR     one still per take in B (A as baked) and view, headless: DIR/t<take>v<view>.png
#   tools/texture-lab.sh --clip F.mp4    a clip, headless: 12 s at 30 fps, stepped at game speed (window.textureLabAct)
#   tools/texture-lab.sh --slider K=V    before --shot/--views/--clip: start control K (its data-key) at V, a choice at its option's index
#   tools/texture-lab.sh --copy F.png    checks "Copy settings", headless: moves two controls, clicks, fails unless the JSON
#                                        names every control and the two moved; F is the page
# Bakes the takes (tools/texture/make_lab.py: only what changed), then builds with ./gradlew :core:browserTestWar
# (--no-build skips both). Needs Chrome, python3 with numpy and Pillow and, headless, Python Playwright and ffmpeg.
# on-screen: with no argument this is the texture lab, a window Simon asked for; the rest is headless Chrome.
set -u
cd "$(dirname "$0")/.." || exit 1
MODE=open OUT="" BUILD=1 SLIDERS=""
while [ $# -gt 0 ]; do
	case "$1" in
		--shot) MODE=shot; OUT="$(realpath -m "$2")"; shift ;;
		--clip) MODE=clip; OUT="$(realpath -m "$2")"; shift ;;
		--copy) MODE=copy; OUT="$(realpath -m "$2")"; shift ;;
		--views) MODE=views; OUT="$(realpath -m "$2")"; shift ;;
		--slider) SLIDERS="$SLIDERS $2"; shift ;;
		--no-build) BUILD=0 ;;
		*) echo "unknown argument: $1" >&2; exit 2 ;;
	esac
	shift
done
. tools/lab-serve.sh
[ $MODE = open ] && refuse_agent_window tools/texture-lab.sh
if [ $BUILD = 1 ]; then
	python3 tools/texture/make_lab.py || exit 1
fi
lab_serve texture-lab.html $BUILD
[ $MODE = open ] && lab_open 1580,760

# Headless: Playwright drives the system Chrome on the GPU (tools/lab_driver.py), steps the lab through window.textureLabAct
# and screenshots it.
lab_frames
python3 - "$URL?clip=1" "$CHROME" "$FRAMES" "$MODE" "$SLIDERS" <<'PY' || exit 1
import sys
sys.path.insert(0, "tools")
from lab_driver import Lab
url, chrome, frames, mode, sliders = sys.argv[1:]
with Lab(url, chrome, "texture") as lab:
    lab.sliders(sliders)
    if mode == "shot":
        lab.act(3)
        lab.shot(frames + "/still.png")
    elif mode == "views":
        lab.set("textureA", 0)
        for v in range(lab.options("view")):
            lab.set("view", v)
            for t in range(lab.options("textureB")):
                lab.set("textureB", t)
                lab.act(0.1)
                lab.shot(frames + "/t%dv%d.png" % (t, v))
    elif mode == "copy":
        lab.set("textureB", "4")
        lab.set("view", "1")
        lab.copy({"textureA", "textureB", "view", "base", "drift"},
                 {"textureB": {"started": 0, "now": 4}, "view": {"started": 0, "now": 1}}, B="kraft")
        lab.shot(frames + "/still.png")
    else:
        lab.clip(frames, 360)
PY
if [ $MODE = views ]; then
	mkdir -p "$OUT" && cp "$FRAMES"/t*.png "$OUT"/ && echo "stills: $OUT/t*.png"
elif [ $MODE = shot ] || [ $MODE = copy ]; then
	cp "$FRAMES/still.png" "$OUT" && echo "still: $OUT"
else
	lab_encode "$OUT"
fi

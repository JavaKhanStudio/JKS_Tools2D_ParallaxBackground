#!/usr/bin/env bash
# widths.sh OUT [--no-build] — the clouds lab's WISPS view (its last, "earlier rounds") at 1100 and 390 wide, 6 s in,
# for r558's look ask: OUT/wisps-1100.png and OUT/wisps-390.png, the phone's with panel A (the day) tapped, zoomed
# over the stage as lab.js does. VIEW=N NAME=x: another view (r575: VIEW=0 NAME=heaps), OUT/x-1100.png, OUT/x-390.png.
# headless: Playwright drives the system Chrome headless on the GPU (tools/lab_driver.py), no window.
set -u
cd "$(dirname "$0")/../.." || exit 1
OUT="$(realpath -m "${1:?usage: widths.sh OUT [--no-build]}")"
[ "${2:-}" = --no-build ] || ./gradlew -q :core:browserTestWar >/dev/null || exit 1
CHROME="${CHROME:-$(command -v google-chrome || command -v chromium || command -v chromium-browser)}"
WAR="$PWD/core/build/browserTest/war"
mkdir -p "$OUT"
PORT=$(python3 -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])')
python3 -m http.server "$PORT" --bind 127.0.0.1 --directory "$WAR" >/dev/null 2>&1 &
SERVER=$!
trap 'kill $SERVER 2>/dev/null' EXIT
for _ in $(seq 50); do python3 -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:$PORT/clouds-lab.html')" 2>/dev/null && break; sleep 0.1; done
python3 - "http://127.0.0.1:$PORT/clouds-lab.html?clip=1" "$CHROME" "$OUT" "${VIEW:-5}" "${NAME:-wisps}" <<'PY'
import sys
sys.path.insert(0, "tools")
from lab_driver import Lab

url, chrome, out, view, name = sys.argv[1:]
for width, height in [(1100, 800), (390, 844)]:
    with Lab(url, chrome, "clouds", viewport=(width, height)) as lab:
        lab.sliders(f"view={view}")
        lab.act(6)
        if width < 900:
            box = lab.page.locator("canvas").first.bounding_box()
            lab.page.mouse.click(box["x"] + box["width"] / 6, box["y"] + box["height"] / 4)
        lab.shot(f"{out}/{name}-{width}.png")
        print(f"{out}/{name}-{width}.png")
PY

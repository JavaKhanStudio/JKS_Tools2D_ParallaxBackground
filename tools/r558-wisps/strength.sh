#!/usr/bin/env bash
# strength.sh [ROUND_DIR] — how much each part of WISPS moves the clouds round's stills (r558).
#
# A round only proves what moves its stills past the frame checks' 2 / 255. This renders the round with libGDX
# (tools/parallax-lab-shots.sh, off screen) as written, then once per variant, each page changed in one way:
#   plain     every WISPS layer drawn as an IMAGE layer: a reader that leaves WISPS out
#   sun       the sun or moon put across the view from where it stands (1 - x, 1 - y): a reader that lights wrong
#   still     no churn: a reader whose octaves do not slide
#   colours   the lit and shaded colours swapped
#   lining    no silver lining
# and prints, per variant, its strongest still's mean difference and share of pixels off by over 32. The clouds are a
# small part of a still: only leaving WISPS out moves the mean past 2 / 255, so the round gates on pixelsOff (0.1%), as
# the glint round does. It fails when a variant's strongest still has less than MIN_OFF (default 0.25, percent) of its
# pixels off: that part is not seen by the round. Writes build/r558/strength/.
# headless: tools/parallax-lab-shots.sh renders in cage.
set -u
cd "$(dirname "$0")/../.." || exit 1
ROUND="${1:-engines/rounds/clouds}" MIN_OFF="${MIN_OFF:-0.25}" OUT=build/r558/strength
VARIANTS=(plain sun still colours lining)
rm -rf "$OUT"; mkdir -p "$OUT"
python3 - "$ROUND" "$OUT" "${VARIANTS[@]}" <<'PY' || exit 1
import json, os, sys
round_dir, out, variants = sys.argv[1], sys.argv[2], sys.argv[3:]
r = json.load(open(os.path.join(round_dir, 'round.json')))


def change(layer, variant):
    if variant == 'plain':
        layer['kind'] = 'IMAGE'
    elif variant == 'sun':
        layer['cloudSunX'], layer['cloudSunY'] = 1 - layer['cloudSunX'], 1 - layer['cloudSunY']
    elif variant == 'still':
        layer['cloudChurn'] = 0.0
    elif variant == 'colours':
        layer['cloudLit'], layer['cloudShade'] = layer['cloudShade'], layer['cloudLit']
    elif variant == 'lining':
        layer['cloudLining'] = 0.0


for variant in variants:
    os.makedirs(os.path.join(out, variant + '-round'), exist_ok=True)
    scenes = []
    for scene in r['scenes']:
        page = json.load(open(scene['page']))
        for layer in page['pageModel']['pageList']:
            if layer.get('shaderEffect') == 'WISPS':
                change(layer, variant)
        path = os.path.join(out, variant + '-round', os.path.basename(scene['page']))
        json.dump(page, open(path, 'w'))
        # The game's sun overrides the page's: moved too, for the sun variant.
        sun = scene.get('cloudSun')
        moved = dict(scene, page=path)
        if variant == 'sun' and sun:
            moved['cloudSun'] = [1 - sun[0], 1 - sun[1]]
        scenes.append(moved)
    json.dump(dict(r, scenes=scenes), open(os.path.join(out, variant + '-round', 'round.json'), 'w'))
PY
tools/parallax-lab-shots.sh "$ROUND" "$OUT/written" >/dev/null || exit 1
for v in "${VARIANTS[@]}"; do
	tools/parallax-lab-shots.sh "$OUT/$v-round" "$OUT/$v" >/dev/null || exit 1
done
python3 - "$OUT" "$MIN_OFF" "${VARIANTS[@]}" <<'PY'
import glob, os, sys
import numpy as np
from PIL import Image
out, least, variants = sys.argv[1], float(sys.argv[2]), sys.argv[3:]
status = 0
for variant in variants:
    stills = {}
    for written in sorted(glob.glob(os.path.join(out, 'written', '*-t*.png'))):
        name = os.path.basename(written)
        a = np.asarray(Image.open(written).convert('RGB'), dtype=np.int16)
        b = np.asarray(Image.open(os.path.join(out, variant, name)).convert('RGB'), dtype=np.int16)
        d = np.abs(a - b)
        stills[name] = (d.mean(), 100 * (d.max(axis=2) > 32).mean())
    if not stills:
        sys.exit('FAIL: no still rendered')
    name = max(stills, key=lambda n: stills[n][1])
    mean, off = stills[name]
    ok = off >= least
    status |= not ok
    print(f'{"PASS" if ok else "FAIL"}: {variant:8s} moves {name}: {off:.2f}% of its pixels by over 32 '
          f'(at least {least}%), mean {mean:.2f} / 255')
sys.exit(status)
PY

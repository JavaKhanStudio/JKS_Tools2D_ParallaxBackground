#!/usr/bin/env bash
# headless: tools/clouds-lab.sh --views, headless Chrome
# lab-mutate.sh OUT — r558's proof: the clouds lab's WISPS panels (its last view, "earlier rounds", panels A to C)
# draw through the shipped WISPS (GdxLayerEffects.WISPS), not the lab's copy. Takes the lab's stills from a scratch
# worktree of HEAD, then from the same worktree with the shipped WISPS' lit and shaded colours swapped. Fails unless
# view 5 moves (by over 0.01/255) and the HEAPS and CUMULUS views (0 to 4, r575) do not move at all.
set -u
cd "$(dirname "$0")/../.." || exit 1
[ $# = 1 ] || { echo "usage: $0 OUT" >&2; exit 2; }
OUT="$(realpath -m "$1")"
G=core/src/jks/tools2d/parallax/GdxLayerEffects.java
mkdir -p "$OUT"
WT=$(mktemp -d -p .git r558-mutant.XXXX)
trap 'git worktree remove --force "$WT" >/dev/null 2>&1; rm -rf "$WT"' EXIT
git worktree add --detach "$WT" HEAD >/dev/null 2>&1 || exit 1
"$WT/tools/clouds-lab.sh" --views "$OUT/plain" >/dev/null 2>&1 || { echo "clouds-lab.sh failed on HEAD" >&2; exit 1; }
sed -i 's|"	vec3 color = mix(u_shade, u_lit, lit);|"	vec3 color = mix(u_lit, u_shade, lit);|' "$WT/$G"
grep -q 'vec3 color = mix(u_lit, u_shade, lit);' "$WT/$G" || { echo "the mutant no longer applies to $G" >&2; exit 1; }
"$WT/tools/clouds-lab.sh" --views "$OUT/mutant" >/dev/null 2>&1 || { echo "clouds-lab.sh failed on the mutant" >&2; exit 1; }
python3 - "$OUT" <<'PY'
import sys
import numpy as np
from PIL import Image
out = sys.argv[1]
moves = {0: False, 1: False, 2: False, 3: False, 4: False, 5: True}
bad = 0
for k, should in moves.items():
    a = np.asarray(Image.open(f"{out}/plain/view{k}.png").convert("RGB"), float)
    b = np.asarray(Image.open(f"{out}/mutant/view{k}.png").convert("RGB"), float)
    d = np.abs(a - b).mean()
    ok = d > 0.01 if should else d == 0
    bad += not ok
    print(f"view{k}: mean {d:.4f}/255, {'moves' if should else 'stays'}: {'OK' if ok else 'FAIL'}")
sys.exit(1 if bad else 0)
PY

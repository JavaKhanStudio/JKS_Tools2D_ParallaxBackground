#!/usr/bin/env bash
# r558: proves the clouds round sees a wrong copy of WISPS. Puts in, one at a time and in one engine's copy only:
# Godot drawing WISPS through FOG; Godot ignoring the game's sun (c04); Godot's view y not turned up for the sun;
# Godot's octaves not churning; Godot's cells across not rounded to whole ones; Godot without the silver lining; jME's
# material never told WISPS (drawn through WAVE); jME's finest octave not churning; jME's lit and shaded colours
# swapped; three.js's lit and shaded colours swapped; three.js ignoring the game's sun; three.js's sun without the
# view's aspect. Runs that engine's frame check on engines/rounds/clouds for each and fails unless every run FAILs.
# Restores the files on exit. ONLY=<regex> runs the mutants whose name matches it.
# headless: the frame checks render in cage (Godot, jME) and headless Chrome (three.js).
set -u
cd "$(dirname "$0")/../.." || exit 1
GD=engines/godot/addons/jks_parallax/plax_effects.gd
BG=engines/godot/addons/jks_parallax/plax_background.gd
JME=engines/jme/src/jks/tools2d/parallax/jme/JmeLayerEffects.java
JS=engines/threejs/src/plax.js
SAVED=$(mktemp -d)
cp "$GD" "$SAVED/gd"; cp "$BG" "$SAVED/bg"; cp "$JME" "$SAVED/jme"; cp "$JS" "$SAVED/js"
restore() { cp "$SAVED/gd" "$GD"; cp "$SAVED/bg" "$BG"; cp "$SAVED/jme" "$JME"; cp "$SAVED/js" "$JS"; }
trap 'restore; rm -rf "$SAVED"' EXIT
LOG=build/r558/mutant.log
mkdir -p build/r558
status=0
run() {
	if [ -n "${ONLY:-}" ] && ! [[ "$1" =~ $ONLY ]]; then restore; return; fi
	if "$2" engines/rounds/clouds >"$LOG" 2>&1; then
		echo "NOT CAUGHT: $1 passes clouds"; status=1
	else
		echo "caught: $1 ($(grep -o 'FAIL.*' "$LOG" | tail -1))"
	fi
	restore
}
mutate() {
	sed -i "$2" "$1"
	grep -q "$3" "$1" || { echo "mutation did not apply: $2"; exit 2; }
}
GODOT=engines/godot/tools/frame-check.sh JMEC=engines/jme/tools/frame-check.sh THREE=engines/threejs/tools/frame-check.sh
mutate "$GD" 's/"WISPS": _WISPS,/"WISPS": _FOG,/' '"WISPS": _FOG,'
run "Godot drawing WISPS through FOG" $GODOT
mutate "$BG" 's/		if _cloud_sun_set:/		if false:/' '		if false:'
run "Godot ignoring the game's sun" $GODOT
mutate "$GD" 's/(light - vec2(SCREEN_UV.x, 1.0 - SCREEN_UV.y))/(light - SCREEN_UV)/' '(light - SCREEN_UV)'
run "Godot's view y not turned up for the sun" $GODOT
mutate "$GD" 's/	var churned := seconds \* float(model.cloudChurn)/	var churned := 0.0 * seconds * float(model.cloudChurn)/' 'churned := 0.0 \*'
run "Godot's octaves not churning" $GODOT
mutate "$GD" 's/	var cells := maxf(1.0, floorf(width \/ (height \* maxf(0.01, float(model.cloudStretch))) + 0.5))/	var cells := maxf(1.0, width \/ (height * maxf(0.01, float(model.cloudStretch))))/' 'var cells := maxf(1.0, width /'
run "Godot's cells across not whole" $GODOT
mutate "$GD" 's/tone.x \* thin \* near);/0.0 * thin * near);/' '0.0 \* thin \* near);'
run "Godot without the silver lining" $GODOT
mutate "$JME" 's/material.setBoolean("Wisps", kind == Enum_ShaderEffect.WISPS);/material.setBoolean("Wisps", false);/' 'material.setBoolean("Wisps", false);'
run "jME never told WISPS" $JMEC
mutate "$JME" 's/s.churnB.set(clouds\[20\], clouds\[21\]);/s.churnB.set(0, 0);/' 's.churnB.set(0, 0);'
run "jME's finest octave not churning" $JMEC
mutate "$JME" 's/s.lit.set(clouds\[8\], clouds\[9\], clouds\[10\]);/s.lit.set(clouds[11], clouds[12], clouds[13]);/' 's.lit.set(clouds\[11\]'
run "jME's lit colour the shaded one" $JMEC
mutate "$JS" 's/	vec3 color = mix(shade, lit, lit_by);/	vec3 color = mix(lit, shade, lit_by);/' 'mix(lit, shade, lit_by)'
run "three.js's lit and shaded colours swapped" $THREE
mutate "$JS" 's/        l.cloudSun = this._cloudSun;/        l.cloudSun = null;/' 'l.cloudSun = null;'
run "three.js ignoring the game's sun" $THREE
mutate "$JS" 's/(light - vec2(SCREEN_UV.x, 1.0 - SCREEN_UV.y)) \* vec2(across.x \/ up.x, 1.0)/(light - vec2(SCREEN_UV.x, 1.0 - SCREEN_UV.y))/' '(light - vec2(SCREEN_UV.x, 1.0 - SCREEN_UV.y));'
run "three.js's sun without the view's aspect" $THREE
exit $status

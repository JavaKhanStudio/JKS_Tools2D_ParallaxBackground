# Effect layers: particles, shaders, and the empty layer

Design for atelier r146 (2026-09-30), written before any code: a page should hold layers that are not an image, the
first being particle effects (snow, rain, dust, fireflies) and shaders (a heat haze, a water ripple), and it must say
plainly, in the editor, what a given engine cannot draw. r147 (a layer made of a sequence of images) adds a layer kind
too: the `kind` field below is shared with it.

**Decided** (Simon, 2026-09-30, on r146): particles use **each engine's native system** (option B below), shaders a
**closed list the library ships** (A), and the **empty layer ships first**, as phase 0. The sections below keep the
options as they were weighed; the phases at the end are the plan as decided.

## What has to hold

- **One page, three engines.** A page draws the same in libGDX (and the browser), Godot and jME: that is what
  `engines/godot/tools/frame-check.sh` and `engines/jme/tools/frame-check.sh` prove, frame by frame, at 2/255. An effect either
  draws the same there too, or the editor says, on the effect's own controls, which engine will not draw it.
- **No allocation per frame** (`FrameAllocationTest`): particles live in a pool sized when the page is built.
- **Fill rate is the cost** (`:demo:stress`, in the editor repository): a particle is a quad, and hundreds of overlapping ones cost more than
  the whole page. An effect carries a hard cap, and the editor shows it.
- **`core/src` is GWT**: no reflection, no `java.util.Random` seeding tricks that differ in JavaScript. A seeded
  generator written in the code, the same on every engine, makes particles deterministic, and so comparable by pixels.
- **jME draws through `JmeBatch`**, which implements only `draw(region, x, y, width, height)`. libGDX's own
  `ParticleEffect` draws sprites through `draw(texture, float[] vertices, ...)`, and throws there.

## The layer kinds

`Parallax_Model` gains `kind` (format 5): `IMAGE` (every page so far, the default when the field is missing),
`EMPTY`, `PARTICLES`, `SHADER`, and later r147's `SEQUENCE`. A layer keeps its place in the back-to-front order, its
speeds, decal and size, whatever its kind: an effect between the far hills and the trees scrolls at the speed of that
depth, and the trees are drawn over it.

- **`EMPTY`** draws nothing. It holds a slot a game can fill: `ParallaxPageReader` calls a `LayerHook` the game
  registered under the layer's `name` (`setLayerHook`), in draw order, once per tile of the layer the view shows: a box
  the world's size times `sizeRatio`, scrolled and tiled as an image would be, the batch at the page's tint and fade.
  Shipped in r177 (format 5); `engines/rounds/effects` is its round. That is the
  escape hatch for anything the page cannot describe (a libGDX `ParticleEffect`, a Godot `GPUParticles2D`, a game
  sprite that should sit between two layers), and it is portable by construction: each engine calls its own hook.
- **`PARTICLES`** is an engine's own particle effect, named by file in the page, one file per engine (below).
- **`SHADER`** is one of a closed list of effects the library ships (below).

## Particles: options

| | A. Our own emitter, in the page | B. Each engine's native system | C. Hook only (`EMPTY`) |
|---|---|---|---|
| What the page stores | rate, lifetime, speed and angle ranges, gravity, wind, size and alpha over life, an atlas region, a cap, a seed | a file per engine (libGDX `.p`, a Godot `.tscn`) | a name |
| Same picture everywhere | yes, ported line by line like `act`/`tile`, and checked by the pixel rounds with a fixed seed | no: three systems, three looks | whatever the game does |
| jME | draws through `draw(region, x, y, w, h)`: works as is | no 2D particle system; would need `ParticleEffect` → throws (since parallax-readers:r31 it runs libGDX's) | the game's |
| Editor | edits and previews it | can only preview libGDX's | shows an outline of the slot |
| Cost to build | one emitter in Java, one in GDScript, a pixel round | three tools, three formats, no check | small |

Recommended was A, with C underneath. **Decided: B, with C underneath.** The page stores, for a `PARTICLES` layer,
one effect file per engine, as paths relative to the page like its images: a libGDX `.p` (drawn by `core` with
libGDX's `ParticleEffect`, in a desktop game and in the browser) and a Godot scene holding a `GPUParticles2D` or
`CPUParticles2D` (instanced by `plax_background.gd` at the layer's place in the draw order). What follows from it:

- **jME draws libGDX's effect.** It has no 2D particle system, so `PlaxBackground` runs the page's libGDX `.p`
  through `JmeBatch` (parallax-readers:r31: until then it drew none), compared by pixels with libGDX in
  `engines/rounds/particles`.
- **The same page looks different per engine.** Each file is drawn by its own system: nothing compares them by pixels.
  The rounds check what can be checked: the effect is there, at its layer's place in the draw order, where the layer
  scrolled it, and an engine with no file for it draws nothing and says so once.
- **An engine with no file is a missing engine, not an error**: the editor marks it on the layer.
- **Allocation and cost stay ours to hold.** `ParticleEffect` keeps its particles in arrays sized by its emitters'
  max count; `FrameAllocationTest` must still count zero bytes with a particle layer playing, and `:demo:stress`
  measures one.

**Decided** (Simon, 2026-10-01, on r178): where the effect sits when the view moves is **a setting on the layer**,
`particlesAnchor` (format 6). `LAYER` pins it to the bottom-left corner of the layer's box, the corner a tile is placed
by: it scrolls with the layer and is drawn once per tile the view shows, as an `EMPTY` layer's hook is called (smoke,
spray; snow ends at the effect's edge). `VIEW` emits it from the view, at the layer's decal, drawn once whatever the
page repeats on; the particles already out move by the layer's scroll, so the depth still shows, and the emitter never
leaves the view (snow, rain). Shipped in r178: `ParallaxParticles` keeps the particles in the layer's own space and
moves them to each tile as it draws them, so one simulation serves every tile; a tile is culled by where its particles
are, not by its box. The pages in `core/test-data/particles` render both (`tools/parallax-lab-shots.sh
core/test-data/particles OUT`).

Shipped in Godot in r179: `plax_background.gd` draws each layer on its own canvas, so the scene's node sits between
two. Godot cannot draw one particle node at several places, so a `LAYER` effect is one instance per tile the view
shows, each its own simulation, made as a tile scrolls in and pooled as it leaves; a `VIEW` effect is one instance
moved with the layer, its `ParticleProcessMaterial.emission_shape_offset` moved back by as much, which keeps the
emitter in the view and lets the particles drift (a `CPUParticles2D` has no such offset: it is converted to a
`GPUParticles2D`). The scene is in screen pixels, unscaled. `engines/rounds/particles` checks it.

## Shaders: options

There is no shader language the three engines share: libGDX takes GLSL ES (and WebGL in a browser), jME GLSL in a
material definition, Godot its own shading language.

| | A. A closed list the library ships | B. Raw shader source in the page | C. Hook only |
|---|---|---|---|
| What the page stores | an effect name and its few numbers (`WAVE`: amplitude, wavelength, speed) | GLSL for libGDX, optionally a Godot and a jME version | a name |
| Same picture everywhere | yes, each effect written three times and checked by pixels | only where someone wrote each version; otherwise the editor flags the missing engine | the game's |
| Editor | a list and sliders | a text box, compiled for libGDX only | an outline |

**Recommended and decided: A.** Start with two: `WAVE` (a horizontal ripple, for water and heat) applied to the layer below it,
or to its own image, and `FOG` (a scrolling noise that fades the layers behind it). Each one is a batch shader in
libGDX (a flush per shaded layer, which the stress run must measure), a `CanvasItem` shader in Godot, and a material
on `JmeBatch`'s meshes in jME, which means `JmeBatch` learns per-run materials.

Shipped in r180 (format 7): a `SHADER` layer is an image layer drawn through its effect, so the effect applies to **its
own image**: every engine draws it without reading the screen back, and its tiling, mirror, fade and tint are the
`IMAGE` path's. The layer below gets a ripple by being drawn as a `SHADER` layer itself; a plain white band through
`FOG` is a fog over the layers behind it. The page stores `shaderEffect` and three numbers, `shaderAmplitude`,
`shaderWavelength`, `shaderSpeed`, in world units and seconds on the image as drawn (README's layer settings say what
each means per effect). Each effect works on the image's own coordinates, taken from the texture coordinates, and
moves on the reader's clock (`act`), its phase wrapped to one wavelength on the CPU so a shader is handed small
numbers; `FOG` is a sum of three sines, not a hash, so every GPU computes the same. `core` draws through a
`LayerEffects` the engine sets: `GdxLayerEffects` (GLSL ES 1.0) by default, jME's `JmeLayerEffects` (a
`ParallaxEffect` material per layer, `JmeBatch.setEffect` starting a run of its own); Godot's `plax_effects.gd` is a
`ShaderMaterial` on the layer's canvas. `engines/rounds/shaders` compares Godot and jME with libGDX at 2/255
(0.30 and 0.07), and fails with an effect left out, its phase frozen or a ripple reversed; the browser suite compiles
both effects in WebGL and checks `FOG`'s pixels against its formula. On a still page two `WAVE` and one `FOG` layer
took a frame from 0.70 to 0.90 ms, a flush each (`tools/r180-shader-round/stress.sh`).

Depth haze, r211 (format 9, Simon on r208): a `FOG` layer's `shaderHaze` mixed every layer of its page behind it
toward the mist's white by `1 − (1 − haze)^n`, n layers back. Replaced by the page fog in r217.

Page fog, r217 (format 10, Simon on r212: "allow the fog to get harder, affecting each layer more intensely ... make
the fog a global shader"): the page stores `fogStrength` and `fogColor`, and each `IMAGE`, `SEQUENCE` and `SHADER` layer
is mixed toward the colour by `1 − exp(−strength (1 / speed − 1 / front))`, speed its speed ratio X, front the page's
fastest (Simon chose the speed over the stack order, and a colour of the page's own, untinted, over the white times the
tint). A format 9 page's largest haze becomes its strength; `shaderHaze` is no longer written. `EMPTY` and `PARTICLES`
layers are drawn as is. Every effect shader ends in `hazed()` toward `u_fog`; the reader hands each layer its fog
through `LayerEffects.begin(batch, layer, phase, fog, fogColor)`, and an `IMAGE` or `SEQUENCE` layer goes through a
`PLAIN` shader (jME's `Plain` define, Godot's `"PLAIN"` material). That was a flush per layer, and on the editor
repository's `:demo:stress` a frame went from 0.64 to 1.45 ms at 10 layers, 1.2 to 5.4 ms at 40: the flushes, not
the shader switches, which keeping the shader bound did not change. So libGDX draws a fogged page's image layers
through one `PAGE_FOG` shader (`LayerEffects.beginPageFog`): the batch colour carries the layer's fog in its red and
its page in its green, the tint and both pages' fog colours are uniforms; a `SHADER` layer, a hook or particles
switch away from it and back. Fogged, 0.67 ms at 10 layers and 1.25 at 40, as unfogged. jME and Godot draw a
material per layer anyway. `engines/rounds/fog` (written by `core/test-data/haze/make_round.py`) compares Godot
and jME with libGDX in every repeat mode, in three colours, through a `SEQUENCE` layer, from a format 9 page and
through a cross-fade between two fogs while tinting (0.35 and 0.13 / 255); leaving the fog out moves its stills by
6.9 to 46 / 255 (`tools/r217-fog/strength.sh`), and `tools/r217-fog/mutate.sh` fails a wrong colour or depth in
Godot, jME or libGDX's page shader.

Glint, r427 (format 17, Simon on r408: "ship GLINT as the lab draws it now", as "a strength on any SHADER layer,
applied after its effect"): the page stores one number, a `SHADER` layer's `glintStrength` (0: none). Every effect
shader ends in `glinted()` before `hazed()`: the image's crests, a pixel brighter than the water 0.2 world units above
and below it (read at the texture coordinate the effect sampled, so a `WAVE`'s shifted rows glint where they are drawn,
clamped to the region), are lit in pieces that two waves pick and a third fades in and out in place, inside a sun's
column in the view's middle. The animation lab's other knobs (size 0.8, density 0.6, twinkle 0.3 a second, crest 0.2,
sun 0.5 and 0.3 of the view) are `GdxLayerEffects.GLINT_*`, copied in `plax_effects.gd`; `GdxLayerEffects.glintUniforms`
hands every engine the numbers. The waves are whole turns over the effect's period, which a glinting layer takes as
FOG's (8 wavelengths across, 10 up) whatever its effect (`ParallaxLayer.glints`), so the glint loops and runs on across
the layer's wrap; WAVE's ripple is unchanged by the longer period. Off, it is a branch on a uniform; on, two more
texture reads a pixel. Timed on the editor's `:demo:stress` in cage (RTX 5060, 1280x720; editor r94,
`tools/r94-glint-cost.sh`), before r427 and after: off, the branch costs nothing (a copy without glinted() times as
the glinting one), but the four glint uniforms set per SHADER layer cost about 12 us of CPU a layer (40 full-screen WAVE
layers 3.74 to 4.25 ms, 200 small WAVE or FOG layers +2.4 and +3.6 ms; a copy without the uniforms is back at 3.35 ms
CPU against 3.28). Since r469 libGDX sets them only for a glinting layer: one that does not glint sets u_glint to 0,
and only when its program's (shared by every layer of its effect) was not 0 already (`GdxLayerEffects.glintOff`); the
40 layers are back to 3.97 ms a frame against 65ba7e5's 3.77 and r427's 4.74, 3.36 ms CPU against 3.18 and 3.91
(three runs each, interleaved, `tools/r469-glint-uniforms/cost.txt`), and the glint round's g04, a sea that does not
glint over one that does, fails a reader leaving the glint on (`tools/r469-glint-uniforms/mutate.sh`). On, a full-screen sea glinting costs nothing measurable alone (0.31 ms), about 12 us of GPU a
layer stacked forty deep (4.25 to 4.75 ms). The Intel GPU of a desktop window was not timed. The glint is sparse by design, so `engines/rounds/glint`
(the beach sea zoomed in on) gates on pixels off (`pixelsOff` 0.05%): leaving it out moves 0.13 to 0.6% of a still
by over 32 (`tools/r427-glint/strength.sh`), and `tools/r427-glint/mutate.sh` fails a Godot copy without it, with
the sun off the middle, frozen, a one-sided crest or the effect's own period, and a jME material never handed it.

Swell, r431 (no format change, Simon on r419: "ship SWELL as the lab draws it now"): `SWELL` appended to
`Enum_ShaderEffect`, the animation lab's GLSL (r375, r407) written three times. Each pixel is read from where two
crossing travelling waves move it (`l += amplitude × (0.6 sin p1 + 0.4 sin p2, 0.5 (0.6 cos p1 − 0.4 cos p2))`), the
image wrapped across with `fract` and held at its top and bottom rows, then `glinted()` and `hazed()` as every effect.
Its waves turn 8 and 5 times over 8 wavelengths across, 6 and 9 over 10 up, so its periods are FOG's
(`Enum_ShaderEffect.period`): at one wavelength the second wave jumped each time the layer wrapped (r419). A reader
before r431 fails a page naming it ("written by a newer version"), as for any effect it does not know: the format
stores the effect by name, its layout unchanged. The beach sea it was made for is soft: plain, it is only 1.35/255 off
its swell on the mean, under the rounds' 2/255, so `engines/rounds/shaders` gates it on a crisp checker (s09 tiled on
X, 18 units wide so no tile edge falls on its period; s10 flipped and not repeating: 3.6 to 7.8/255 by
`tools/r180-shader-round/strength.sh`) and the glint round's g03
draws the sea itself, swelled and glinting, under its `pixelsOff` gate. `tools/r431-swell/mutate.sh` fails a Godot copy
drawn through WAVE, over one wavelength, with the second wave at 1/1.7 turns, sideways only or laid on each tile, and a
jME material never told SWELL or with the second wave at 1/1.7.

Swell edges, r434 (no format change, Simon on the SWELL edges lab, `tools/effects-lab.sh --lab swell`: "wrap only on
the axes the page repeats on, hold on the others"): r431's SWELL wrapped across and held its top and bottom rows
whatever the page repeated on, a flat band at every tile edge on Y and the image's other side pulled in at a side that
does not repeat. The reader now tells the effects which axes its page repeats on every frame
(`LayerEffects.setRepeat`, beside `setView`), and SWELL picks per axis, `mix(clamp(f), fract(f), u_wrap)`: libGDX's
`u_wrap`, jME's `m_Wrap`, Godot's `wrap` (`PlaxEffects.apply`'s last argument). Unset, it wraps across and holds up and
down, the rule before. The shaders round's s11 is the checker tiled on X and Y, 10 by 2.5 units, scrolled up;
`tools/r434-swell-wrap/mutate.sh` fails a Godot or jME copy with the old rule or never given the repeat (6.4/255 on
s11). Pads, mirrors and trimmed regions still meet a neighbour that is not the opposite edge; WAVE keeps its X clamp.
Dev post: `docs/devlog/swell-edges.md`.

Mirror, r455 (format 18, Simon on r419: "with glint, with this set of params", and on r455: its numbers fixed, its
glint's sun his on MIRROR only, the water's horizon and depth stored): `MIRROR` appended to `Enum_ShaderEffect`, the
animation lab's "SWELL + MIRROR by the water's colour" written three times (`GdxLayerEffects.MIRROR`, `plax_effects.gd`
`_MIRROR`, `ParallaxEffect.frag` under a Mirror define). It is SWELL, then: a facet's tilt (the swell's slope up the
water, its push's sines differentiated; three finer ripples, whole turns over 8 wavelengths across and 10 up; the
painting's relief, its brightness's slope over 0.05 world units, times the relief) moves the height in the sky the
pixel mirrors, from 0 at the water's horizon (`mirrorHorizon`, a fraction of the image's height) to 1 `mirrorDepth`
world units under it; `mirrorOf` maps that height to the page's top gradient (its bottom colour at 0, its top at 1, the
sun's haze white below, the deeper sky darker above), and the pixel's own colour is bent by mirrored over still, in
grey (tint 1), mixed in at the strength. Strength, relief, shine and tint are `GdxLayerEffects.MIRROR_*` (0.15, 3, 1,
1), its glint's sun `MIRROR_SUN_X`/`MIRROR_SUN_WIDTH` (0.25, 0.45; every other effect keeps 0.5, 0.3), both copied in
`plax_effects.gd`; `GdxLayerEffects.mirrorUniforms` hands every engine the rest: the horizon in `local()` (its fraction
of the layer's height less the region's trim) and the depth, and the sky, which the page sets on each layer it builds
(`ParallaxLayer.setMirrorSky`; Godot's `l.sky`, `l.zenith`). MIRROR stays SWELL plus a term: a game's lower detail
level draws the same layer through SWELL (r464). Rounds: the shaders round's s12 (the beach sea, repeating on X), s13
(flipped on Y, no repeat) and s14 (an odd violet and green sky, a stronger swell, shallower water), and the glint
round's g05 (MIRROR's sun, under `pixelsOff`). `tools/r455-mirror/strength.sh` holds them against the same scenes
through SWELL (3.6 to 3.8/255 on s12 and s13): r180's strength.sh would pass a reader drawing MIRROR as SWELL. On s12's
pale sky a wrong sky, a bend in colour or no fine ripples moved the stills by under 2/255: a facet bends the water by
the ratio of the sky's two colours, which clamps or cancels on most skies, so s14's were picked by
`tools/r455-mirror/model.py` (a numpy copy of the mirror) for the largest least of those. `tools/r455-mirror/mutate.sh`
fails nine wrong copies (Godot through SWELL, its sky white, its horizon at the image's top, no relief, no ripples,
tint 0, the shipped sun; jME never told MIRROR, its sky white). The animation lab's MIRROR + GLINT views draw through
the shipped program since (`tools/r455-mirror/lab-mutate.sh`); its MIRROR as tuned and by the water's colour without
GLINT stay the lab's GLSL, as a record.

Wisps, r558 (format 19, Simon on r556: WISPS "the only one worth a damn so far [...] for more realistic scenes", at the
clouds lab's numbers): `WISPS` appended to `Enum_ShaderEffect`, the lab's `CloudsLab.WISPS_FRAGMENT` written four times
(`GdxLayerEffects.WISPS`, `plax_effects.gd` `_WISPS`, `ParallaxEffect.frag` under a Wisps define, `plax.js`
`EFFECT_FRAGMENTS.WISPS`), ending in `glinted()` and `hazed()` as every effect. Streaks of value noise over whole cells
across the layer (its drawn width over a cell's height times its stretch, rounded once in
`GdxLayerEffects.cloudUniforms`, never in a shader), four octaves, a threshold the coverage sets less a height cost,
lit by how the noise falls toward the sun (a second, three-octave read), between the layer's two colours. The layer's
image is read by `glinted()` alone: that read keeps `u_texture` alive, which SpriteBatch sets by name. Its hash is a
permutation polynomial exact in 24-bit floats: under GL ES without high-precision fragments the libGDX shader stops
on an `#error`, and the layer is drawn plain (a sine hash is no way out: float32 and float64 drew other clouds, r556).
The churn: the lab slid its three finer octaves by a clock wrapped at 100, not whole cells, so they jumped at the wrap;
`cloudUniforms` hands each octave its offset instead, the reader's clock times the churn times its slide, wrapped in
double at its own period (k times the cells across, 289 up: the hash's own period), so it never jumps. The sun is
stored per layer (`cloudSunX`, `cloudSunY`, view fractions) and a game moves it with `ParallaxPageReader.setCloudSun`,
never stored, set on each layer before its draw (`ParallaxLayer.setCloudSunDrawn`; Godot's `l.cloud_sun`, three.js's
`l.cloudSun`). Round `engines/rounds/clouds` (c01 day, c02 night flipped and tiled inside the view, c03 dusk, c04 the
game's sun, all at the lab's numbers; c05 a check, sharp, fast and fully lined, its sun in the cloud band), gated on
`pixelsOff`: the clouds are a small part of a still, so a wrong light, colour, churn or lining moves the mean by under
2/255 but 0.5% to 3.5% of a still by over 32 (`tools/r558-wisps/strength.sh`); `tools/r558-wisps/mutate.sh` fails
twelve wrong Godot, jME and three.js copies (the finest octave's churn and the sun's aspect only through c05). The
clouds lab's WISPS panels draw through the shipped effect since, within 1/255 of its GLSL
(`tools/r558-wisps/lab-mutate.sh`). Not yet: the rings (a WISPS band round
a 3D sky), and dropping the sunward read at a lower detail level.

Detail levels, r464 (Simon on r462: "so someone using the parallax can hook up different quality level"; on r464: every
layer, the game free to set each one's, its glint at `MEDIUM` in SWELL's sun): a game's `Enum_Detail` (`OFF`, `MEDIUM`,
`HIGH`), set on the reader at run time and never stored, and per layer name a `LayerDetail`, the levels from which the
layer is shown, its effect, its glint and a MIRROR's reflection are drawn (by default always, `MEDIUM`, `MEDIUM`,
`HIGH`). The reader resolves them onto each layer before drawing it (`ParallaxLayer.setDetailDrawn`); an engine's
effects read `getDrawnEffect` (SWELL for a MIRROR without its reflection, null for a layer drawn as its image, through
the page fog's plain shader when fogged) and `drawsGlint`, while the periods stay the stored effect's, so the water does
not jump when a player changes the level. Godot sets its canvases' materials and visibility when the level or a rule
changes (`plax_detail.gd`). `DetailCases` records what each level begins; the shaders round's s15 (s14 at `MEDIUM`),
s16 (the checker at `OFF`), s17 (every layer's reflection kept at `MEDIUM`) and s18 (s03 at `OFF`, its mist shown from
`MEDIUM` only), and the glint round's g06 (g05 at `MEDIUM`: SWELL's sun) and g07 (its glint from `HIGH` only) are held
against a reader ignoring the level or the rules by `tools/r464-detail/strength.sh`; `tools/r464-detail/mutate.sh`
fails twelve wrong copies in Godot, jME and core.

## Saying what an engine cannot draw

`core/src` gets a table, `EffectSupport`: for each kind and each effect, whether libGDX, the browser, Godot and jME
draw it, and a line saying why not (until parallax-readers:r31, jME and particles). The editor reads it: every control of an
effect layer shows the engines it works on (a row of marks next to the kind selector), and a control whose value an
engine ignores is marked on that control; a `PARTICLES` layer with no Godot file marks Godot as missing. Each reader's
round writes the result the table claims, so the table cannot drift from the truth: a `yes` without a passing round
fails CI (a pixel round for shaders, a presence-and-order round for particles).

## Phases

Each is a task under r146, run in this order (`--after`). Every one that stores a field bumps the format once:
`CURRENT_VERSION`, Kryo, `Utils_Page_Json`, `plax_page.gd`, `PlaxFormatTest`, README's "File formats".

0. `kind` and a layer `name` (the hook's key) in the format, `EMPTY` drawn as nothing and its hook, in all three
   readers. A pixel round with an empty layer and a hook drawing a region between two layers.
1. `PARTICLES` in `core` (libGDX and the browser): the effect file paths in the format, `ParticleEffect` loaded with the
   page and drawn in order, `ParticleCases` placing it in every repeat mode, `FrameAllocationTest`, a stress run; the jME
   reader skipping it; `EffectSupport`.
2. `PARTICLES` in Godot: `plax_page.gd` reads the scene path, `plax_background.gd` instances it in draw order and moves
   it as the layer scrolls; a round that checks its place.
3. `SHADER`: `WAVE` and `FOG` in all three engines, `JmeBatch` materials, a pixel round, `EffectSupport`.
4. The editor: kind selector, particle file pickers, shader controls, support marks, live preview (libGDX). After the
   repo split (r132), in JKS_Tools2D_ParallaxEditor.
5. r147's `SEQUENCE`, on the same `kind` field: r147's own phases, after phase 0.

# Agent guide

What README.md does not say: the rules that break silently here. Concepts, settings and file shapes are in
README.md; branches and releases in RELEASING.md. `git show b5a7441:<path>` shows the code as it was before the 2026
repair.

## Modules

| Module    | What it is | Java | Run / check |
|-----------|------------|------|-------------|
| `core/`   | The runtime games depend on (`parallax-background` on Maven Central). Sources `src/` (GWT) and `src-jvm/`, tests `test/`. | `options.release = 11` for main, 17 for tests | `./gradlew :core:test`, `./gradlew :core:gwtCheck` |
| `webp/` | `:webp` (r523), published as `parallax-background-webp`: WebP atlas pages for libGDX, whose stb_image has none. `ParallaxWebp.install()` sets core's `Gvars_Parallax.setImageDecoder` (`pages/PageImageDecoder`, read by both page loads in `Utils_Etc2_Atlas`); TwelveMonkeys on desktop, Android's BitmapFactory by reflection. Core never takes ImageIO (Simon, r523). | 11 for main, 17 for tests | `./gradlew :webp:test`, `tools/r523-webp/frame-check.sh` (cage), `tools/android-webp-check.sh` (emulator) |
| `engines/godot/` | A Godot 4 project: the reader for other engines, first port (r87). `addons/jks_parallax` reads a `.jplax`/`.plaxpj` and its libGDX `.atlas`, and draws it as `core` does. See `docs/other-engines.md`. | - | `engines/godot/tools/frame-check.sh` (Godot 4, cage, Xwayland): libGDX and Godot frames of the same pages, compared. The board's Actions tab opens its demo through `tools/start-demo.sh godot` |
| `shots/` | `:shots`, the reference renderer (r130): `ParallaxShots` draws a round's scenes with `core` and saves the stills the Godot and jME frames are compared with. Not published. Split out of the grading lab's `--shots` mode, which the lab no longer has (r157). | 17 | `tools/parallax-lab-shots.sh ROUND OUT` |
| `engines/rounds/reader/` | `:rounds` (r312): `Round`, a reader round's `round.json` read once for `:shots` and `:jme`'s frame runner (Godot's `tests/shots.gd` reads it a third time). A new round field goes there. Gdx core only. Not published. | 17 | `./gradlew :rounds:build`, then the frame checks |
| `engines/threejs/` | The three.js reader (parallax-readers r34): `src/plax.js`, one ES module ported from core through the Godot reader, released as `jks-parallax-threejs-X.Y.Z.zip`; `tests/` its runners (pages in headless Chrome) and demo, `tests/vendor/three` three.js r170 for them. IMAGE, SEQUENCE, SHADER, EMPTY, PARTICLES, FLOOR and LURKER layers, the animated patch, the dolly, towers, planets, MIRROR, WISPS, the glint, detail levels, the page fog, cross-fades and their styles, tints, the rings so far. | - | `engines/threejs/tools/frame-check.sh` (Chrome, headless): round1, conformance, pixelart, sequence, shaders, fog, transfer, effects, particles, floor, lurker, animated, dolly, tower, planet, glint, clouds and rings, libGDX against three.js. `tests/demo.html` from a `python3 -m http.server` at the root |
| `engines/jme/` | `:jme`, the jMonkeyEngine reader (r112): `core` runs as is, `JmeBatch` implements libGDX's `Batch` with jME meshes. `src/` is published as `parallax-background-jme` (public API, released with core), `tests/` the frame runner and demo. | 17 | `engines/jme/tools/frame-check.sh` (cage, Xwayland): the Godot check's rounds, libGDX against jME. `./gradlew :jme:run`: the demo |

- Never open a window on Simon's screen. With `ATELIER_AGENT` set or `CLAUDECODE=1`, `:jme:run` and `:shots:run`
  render in a headless cage (`gradle/offscreen.gradle`, off with
  `ATELIER_NO_OFFSCREEN=1`, only when Simon asked to watch), and fail when there is no cage. A new JavaExec task calls
  `rootProject.offscreen(it)` or `rootProject.headless(it)`, or the build stops. Anything else that opens one goes
  through cage or `tools/offscreen.sh`: `tools/offscreen-lint.sh` (CI) fails a `tools/*.sh` that does neither, unless
  it carries `# on-screen: <why>` (a launch that opens no window: `# headless: <why>` above it). Cage renders on the
  NVIDIA GPU, a desktop window on the Intel one: compare frame times of the same.
  Under all of that, `.claude/settings.json` gives every Claude session here an empty `DISPLAY` and a
  `WAYLAND_DISPLAY` naming no socket (r118): a window outside cage fails to open instead of showing. When Simon asks to
  watch, put his back on the command: `DISPLAY=:0 WAYLAND_DISPLAY=wayland-0 ATELIER_NO_OFFSCREEN=1 ...`.
  `tools/agent-screen-check.sh` proves both halves.
- A Java 12+ API in `core/src` fails the build with an error about that API, not about the release level.
- Every dependency version, and the published `version`, is in `gradle.properties`.
- Repositories go in `settings.gradle` only: `FAIL_ON_PROJECT_REPOS` fails the build on a module-level one.
- The editor and the demo are JKS_Tools2D_ParallaxEditor, a private repository (a commercial product since r269:
  never link to it or offer it as a download) and an Atelier board (`parallax-editor`) of their own since the split
  (r130-r133, docs/repo-split.md). Beside this checkout, its build compiles this `core` instead of Maven's: run a `core` change in `:editor:run` or `:demo:stress`
  there. Nothing here may point into it.
- CI (`.github/workflows/ci.yml`, JDK 17, 21 and 25) runs `./gradlew build`, `tools/browser-test.sh`,
  `tools/offscreen-lint.sh`, `tools/lint.sh`: ruff (`ruff.toml`, function complexity included since r538: split a function it refuses), shellcheck and gdlint (`gdlintrc`) on every tracked
  `.py`, `.sh` and `.gd`, at versions pinned in it (r314), and `tools/python-tests.sh`: every tracked
  `tools/**/*_test.py`, each its own process at pinned numpy, Pillow and scipy (r411). A new `_test.py` runs there
  without a word; one that needs a GPU or `../JKS_Tools2D_ParallaxAI` goes in its `SKIP`, with the reason. So does
  `tools/shell-tests.sh` every tracked `tools/**/*-test.sh` (r534): a new one needing a GPU or a cage goes in its `SKIP`. A clone wires `git config core.hooksPath tools/githooks`:
  a commit is refused when what it stages fails that lint or `offscreen-lint.sh` (`tools/pre-commit-check.sh`, r339),
  a push to develop, master or release/* when the pushed commit does (`tools/pre-push-check.sh`, r332).
  `./gradlew build` and `browser-test.sh` stay yours. After that push, `tools/ci-watch.sh` waits for CI in the
  background and puts a red run on the board as a #build task "CI red on <branch>" (r339): fix it before pushing more.
  One job per reader: `godot-frames` runs `engines/godot/tools/frame-check.sh` under `xvfb-run` on Mesa llvmpipe
  (`ATELIER_NO_OFFSCREEN=1`, Godot from its GitHub release, `GODOT_VERSION` in the job), `jme-frames` runs
  `engines/jme/tools/frame-check.sh` the same way (no Godot), and each fails on a FAIL. A manual run's `break` input sets
  `BREAK` for `jme-frames`: `gh workflow run ci.yml --ref <branch> -f break=scroll` must fail it. `threejs-frames` runs
  `engines/threejs/tools/frame-check.sh` (libGDX under `xvfb-run`, three.js in headless Chrome on SwiftShader) and
  takes the same `break` input.

## `.plax` is a file format

- `core/src-jvm/jks/tools2d/parallax/heart/GVars_Serialization.prepareKryo`: registration order is the class id written
  into every exported `.plax`. Append only, never reorder.
- `kryo.setReferences(true)` stays: the 2019 files were written with references on, and with it off they decode as
  garbage without throwing.
- A new stored field needs a format bump in `pages/WholePage_Model_Serializer` (`CURRENT_VERSION`), written and read
  behind `currentVersion(kryo) >= N` in its serializer. Format 1 files (no version marker) must keep loading.
- A new stored field is also read in `core/src/.../pages/Utils_Page_Json`, the browser build's JSON loader: it maps
  fields by hand, and one it misses loads as its default without an error. Add it to `PlaxFormatTest.assertPageEquals`,
  which `JsonPageTest` uses.
- A new stored field is read a third time in `engines/godot/addons/jks_parallax/plax_page.gd` (`LAYER_DEFAULTS` for a
  layer's): one it misses loads as its default in a Godot game. And a fourth in `engines/threejs/src/plax.js`
  (`readPage`, `LAYER_DEFAULTS`) once the three.js reader draws what it is for.
- A new layer field is also written back from the `ParallaxLayer` by `pages/Utils_Page.buildFromPage`, the editor's
  save path: one it misses is dropped when the editor saves. `BuildFromPageTest` round-trips a page through it.
- `core/test-data/**` holds the test fixtures for `core/test/.../PlaxFormatTest` and the reader rounds' atlases:
  `samples/` is a byte copy of the 2019 editor's six `.plax` and the demo's pages (r130, `samples/README.md`). Never
  re-export or overwrite them, nor the originals in the editor repository.
- Change what a file holds and update README.md's "File formats" section in the same commit.
- The live link (r492, `docs/live-link.md`) serves the `.jplax` as Export writes it, its rev in a header: never a field in
  the body. Its contract is read by the editor's server and each reader's client; change it with `tools/live-link-stub.py`
  and `tools/live_link_stub_test.py`, and run `tools/r492-live-link/browser-check.py OUT` (real reader, https origin),
  `engines/threejs/tools/live-check.py OUT` (its client, `connectLive`) and
  `atlas-parsers.sh` there. Every tracked atlas, indented or not, is read alike by libGDX and both readers'
  parsers in `tools/r565-atlas-net/atlas-check.sh` (`--unindented`, `--swapped` its control; r567).

## Runtime (`core`)

- Each `Parallax_Heart` keeps its world size in its `ParallaxPageReader`, which hands it to the layers it takes; a layer
  takes its decal percentages of that size. `heart/Gvars_Parallax` only holds the last heart's size, the default for
  layers and pages built without a heart: nothing a heart runs may read it.
- `ParallaxPageReader.act()`/`draw()` and `heart/Parallax_Heart.act()`/`render()` run every frame: no allocation, no
  streams. `FrameAllocationTest` counts the reader's bytes over 2000 frames and fails on any. The editor repository's
  `./gradlew :demo:stress` measures a change on the GPU: the runtime is fill-rate bound, so time pixels, not code.
- Tiling reads the camera view, position and zoom: `tilesJustEnoughToCoverTheView` holds it.
- `engines/godot/addons/jks_parallax/plax_background.gd` ports `ParallaxLayer.act`, `ParallaxPageReader.tile`/`drawRegion`,
  the cross-fade, the tint and the gradients line for line: change how a page scrolls, fades or draws, change it there,
  and run `engines/godot/tools/frame-check.sh` (`engines/rounds/transfer` is its cross-fade round). Its PARTICLES
  layers are placed by `plax_particles.gd` (ParallaxPageReader's particle branch; round `engines/rounds/particles`),
  a FLOOR's rows measured, scrolled and drawn by `plax_floor.gd`, a SEQUENCE's cycle laid out and drawn by
  `plax_sequence.gd`, a tower's strips by `plax_tower.gd`, the gradients (SquareBackground) faded and drawn by
  `plax_gradients.gd` (r307, r324, r527: `gdlint` caps a script at 1000 lines).
- `engines/threejs/src/plax.js` ports the same pieces from `plax_background.gd`, `plax_page.gd` and `plax_atlas.gd`
  (`_actLayer`, `_tile`, `_drawRegion`, the cross-fade, the tint, the gradients; `loadAtlas`, `readPage`): change how a
  page scrolls, fades or draws, change it there too, and run `engines/threejs/tools/frame-check.sh` (`round1`,
  `conformance`, `pixelart`, `sequence`, `shaders`, `fog` and `transfer` prove it; `transfer` its cross-fade round since
  r40; a SEQUENCE layer's pieces are `PlaxSequence`'s, from `plax_sequence.gd`, the effects'
  `PlaxEffects`', from `plax_effects.gd`; a FLOOR's `PlaxFloor`, a LURKER's `PlaxLurker` and the animated patch's
  `PlaxAnim`, from `plax_floor.gd`, `plax_lurker.gd` and `plax_anim.gd`, r42). Its PARTICLES layers draw the page's libGDX `.p` (`PlaxParticles`, r41):
  libGDX 1.14's `ParticleEmitter`, `Sprite` and `MathUtils` random and sine table ported in Java's float arithmetic
  (`Math.fround`), so a seed drops the snow flake for flake as libGDX does (`engines/rounds/particles`, compared by
  pixels; a float counted as a double there, as the cross-fade's alpha was, ends a fade a step apart and the snow
  diverges). A kind
  it does not draw throws in `readPage` (`KINDS`): the rounds that need one are its 'unsupported' entries in
  `tools/readers-health/health.py`, each naming its task.
- `engines/jme` runs `ParallaxPageReader` itself, through `JmeBatch`, which implements only
  `draw(region, x, y, width, height)` (and a planet's quads and turned draw, r347), and ports `SquareBackground` in `JmeGradient`. Draw through another `Batch`
  method, change the gradients, or make `ParallaxPageReader` or `ParallaxLayer` reach a libGDX native (`OrthographicCamera.update` does), and
  run `engines/jme/tools/frame-check.sh`.
- Every runtime feature below is a row of `engines/rounds/features.json` (r28): its format, its tickets, the round
  scenes that check it, its browser `*Cases`. A new feature, or a round scene that checks one, is named there, not in
  `round.json` (the `core/test-data/*/make_round.py` rewrite those): the readers dashboard (`tools/readers-health.sh`)
  shows each feature's verdict per reader from it, and a feature no scene names as "no round".
- An IMAGE layer's animated patch (format 16, r393, r394: `animRegion`, `animX`, `animY`, `animFps`) is drawn after
  each tile by `ParallaxLayer.drawAnim`, its frame `floor(effect time × fps)` modulo the count
  (`ParallaxLayer.setAnimTime`). Godot's copy is `plax_anim.gd`, three.js's `plax.js`'s `PlaxAnim`; jME runs core's. The shots never reset the effect
  clock between scenes: scene k's stills are at about 12k + 0, 6 and 12 s, which `core/test-data/animated/make_round.py`
  reckons to keep every still off a frame change. Change the patch and run the three frame checks on `engines/rounds/animated`;
  `tools/r394-animated/mutate.sh` proves the round sees a wrong Godot copy. Its palms move too little to fail a wrong
  frame: the flags (a01) do. A SHADER layer's patches are drawn after all its tiles, its effect given the frame's
  region (`LayerEffects.beginPatch`; Godot's on a child canvas, jME's a second material: r397, a05).
- A `LURKER` layer (format 15, docs/lurker-layers.md) appears or vanishes only while nothing of it is on screen: its
  reader runs its sightings in `act()` (every step, against the last draw's view) and in `draw()`
  (`ParallaxPageReader.sightLurkers`, `reveal(name)`), its draws from `SequenceCycle.next`, integers only; where the
  layers in front cover it is baked once from the atlas (`src-jvm` `LurkerCover`, `tools/lurker-cover.sh`), never read
  from a texture at run time. jME runs core's; Godot's copy is `plax_lurker.gd` (r371, `reveal_lurker(name)`), three.js's
  `plax.js`'s `PlaxLurker` (r42, `revealLurker(name)`). Change
  the rule and run `LurkerCases` and the three frame checks on `engines/rounds/lurker` (`pixelsOff`: the figure is too small
  for the mean); `BREAK=lurker` must fail jME's, `tools/r370-lurker/mutate.sh` proves `LurkerCases` sees a wrong rule,
  `tools/r371-lurker/mutate.sh` that Godot's check sees a wrong copy.
- `ParallaxRings` (parallax-readers r47, docs/page-as-3d-sky.md) is a page round a 3D world as numbers only: each
  image layer's ring radius (`ParallaxDepth`, or compressed with `far`), elevations, height, repeat, draw order and fog
  (`fogOf`), and the gradients by elevation. Every 3D reader ports it line for line (three.js r48, Godot r49's
  `plax_rings.gd`; jME calls it, r50). Change it, and its `RingsCases` and the readers' ports change with it;
  `engines/rounds/rings` checks the ports' numbers (`./gradlew :rounds:rings`, `tools/compare-rings.py`), and
  `engines/godot/tools/r49-rings/mutate.sh` that Godot's check sees a wrong copy.
- An `EMPTY` layer (`Enum_LayerKind`, format 5) has no image: the reader calls the game's `LayerHook` per tile in its
  place, and so do `plax_background.gd` (`set_layer_hook`) and jME. A new layer kind goes in `Enum_LayerKind` (append
  only), in `plax_page.gd`'s `KINDS`, and in a round under `engines/rounds` (`effects` is EMPTY's).
- A `SHADER` layer's effects (`Enum_ShaderEffect`, format 7) are written three times, line for line:
  `core/src/.../GdxLayerEffects.java` (GLSL ES 1.0, WebGL too), `engines/godot/addons/jks_parallax/plax_effects.gd`
  and `engines/jme/resources/.../ParallaxEffect.frag`, all fed `GdxLayerEffects.uniforms`, and a fourth time in
  `engines/threejs/src/plax.js` (`PlaxEffects`, `EFFECT_FRAGMENTS`, r39, r44). Change one,
  change them all, and run the frame checks on `engines/rounds/shaders`; a new effect goes in `Enum_ShaderEffect` (append
  only), `plax_effects.gd`'s `EFFECTS` and that round, strong enough that leaving it out fails
  (`tools/r180-shader-round/strength.sh`). The reader draws them through the engine's `LayerEffects`, never
  `Batch.setShader`, which `JmeBatch` throws on. FOG's x and y are `along()`, the view's x minus
  `ParallaxLayer.getEffectStartX` (what `act()` wrapped kept in `wrappedX`, Godot's `wrapped_x`), its y minus the
  drawing height and `getEffectStartY` (`wrappedY`, `wrapped_y`), not the tile's own: the noise runs on across the
  tiles (r229 on X, round `shaders` s06, `tools/r229-fog-seam/mutate.sh`; r262 on Y, s07,
  `tools/r262-fog-seam-y/mutate.sh`). WAVE's y is `along().y` too (r273, s08, `tools/r273-wave-seam-y/mutate.sh`).
- A `SHADER` layer's glint (format 17, r427: `glintStrength`, its only stored number) ends every effect shader in
  `glinted()`, before `hazed()`, written four times like the effects and fed `GdxLayerEffects.glintUniforms` (Godot's
  `PlaxEffects._apply_glint`, its `GLINT_*` copied; three.js's `_applyGlint`). A glinting layer's period is at least FOG's
  (`ParallaxLayer.glints`, `periodAcross`/`periodUp`; Godot's `_across`/`_up`), so the glint loops across the wrap.
  Change it and run the three frame checks on `engines/rounds/glint`, gated by `pixelsOff` (the glint is too sparse for
  the mean); `tools/r427-glint/strength.sh` proves the round sees it, `mutate.sh` a wrong Godot or jME copy.
- A `MIRROR` layer (r455, format 18: `mirrorHorizon`, `mirrorDepth`) is SWELL, then the water a mirror of its page's
  sky, the page's top gradient handed to each layer it builds (`ParallaxLayer.setMirrorSky`, Godot's and three.js's `l.sky`/`l.zenith`),
  its numbers in `GdxLayerEffects.mirrorUniforms`, its glint's sun `MIRROR_SUN_*` (every other effect keeps `GLINT_SUN_*`).
  Change it and run the three frame checks on `engines/rounds/shaders` (s12-s14) and `engines/rounds/glint` (g05);
  `tools/r455-mirror/strength.sh` proves the round sees the mirror past SWELL, `mutate.sh` a wrong Godot or jME copy.
- A `WISPS` layer (r558, format 19: the `cloud*` layer fields) is clouds made in the shader, its image read by
  `glinted()` alone (what keeps `u_texture` alive for SpriteBatch). Its numbers are `GdxLayerEffects.cloudUniforms`,
  computed once for every engine: the cells across rounded there, each finer octave's churn offset wrapped in double at
  its period (k x cells across, 289 up), so the clouds never jump. Its sun is the layer's `cloudSunX`/`cloudSunY` or the
  game's (`ParallaxPageReader.setCloudSun`, never stored; Godot's `set_cloud_sun`, three.js's `setCloudSun`). Change it
  and run the three frame checks on `engines/rounds/clouds`, gated by `pixelsOff`; `tools/r558-wisps/strength.sh` proves
  the round sees each part, `mutate.sh` a wrong Godot, jME or three.js copy.
- Detail levels (r464, never stored: no format bump): `ParallaxPageReader.setDetail(Enum_Detail)` (the heart's and
  jME's `PlaxBackground.setDetail` forward to it) and per layer name a `LayerDetail` (`setLayerDetail`,
  `setLayerDefaultDetail`): from which level a layer is shown, its effect, its glint, a MIRROR's reflection drawn. The
  reader sets each layer's `setDetailDrawn` before drawing it; every engine's effects draw `ParallaxLayer.getDrawnEffect`
  (SWELL for a MIRROR below its mirror's level, null drawn plain) and `drawsGlint`, never `getShaderEffect`/`glints`,
  which keep the periods. Godot's copy is `plax_detail.gd` (`bg.detail`, `set_layer_detail`, the canvases' materials
  and visibility), three.js's `PlaxDetail` in `plax.js` (`l.drawnEffect`, `Quads.setEffect`). Change it and run the frame checks on `engines/rounds/shaders` (s15-s18) and `engines/rounds/glint`
  (g06, g07) and `DetailCases`; `tools/r464-detail/strength.sh` proves the rounds see a reader ignoring the level or the
  rules, `mutate.sh` a wrong Godot, jME or core copy.
- A page's depth fog (`fogStrength`, `fogColor`, format 10; format 9's `shaderHaze` is read as its strength) ends
  every one of those shaders in `hazed()`, toward the fog's colour (`u_fog`), and draws an IMAGE or SEQUENCE layer
  through a `PLAIN` one (jME's `Plain` define, Godot's `"PLAIN"` material); libGDX instead draws them all through one
  `PAGE_FOG` shader, each layer's fog in the batch colour (`LayerEffects.beginPageFog`), so a fogged page costs no
  flush per layer. The mix is written four times, `ParallaxPageReader.fogOf`/`frontSpeedOf` three (Godot's
  `PlaxEffects.fog_of`/`front_speed_of`, three.js's `PlaxEffects.fogOf`/`frontSpeedOf`). Run the three frame checks on `engines/rounds/fog`;
  `tools/r217-fog/strength.sh` proves leaving it out fails there, `tools/r217-fog/mutate.sh` that a wrong copy does.
- A transfert's dissolve (`TransfertStyle.dissolve`, r250, no format change) is in those shaders' `hazed()` too: its
  alpha times `dissolved()`, FOG's noise over the camera view (libGDX's and jME's vertex `v_view`/`viewPos`, Godot's
  `SCREEN_UV` with y turned up), set per layer through `LayerEffects.setDissolve`; the reader skips the page fog's
  shared shader during one. Run the three frame checks on `engines/rounds/transfer` (t09, t10; t15 a fogged page with WAVE and FOG layers);
  `tools/r250-dissolve/strength.sh` and `mutate.sh` prove the round sees it and a wrong copy.
- A transfert through a colour (`TransfertStyle.throughColor`, r251, no format change) is in `hazed()` too: after the
  fog, mixed toward `u_grade`'s rgb by its a (jME `m_Grade`, Godot `grade`), set per layer through
  `LayerEffects.setGrade`; the gradients take `TransfertStyle.gradient` (SquareBackground, JmeGradient, Godot's
  `plax_gradients.gd`). Run the three frame checks on `engines/rounds/transfer` (t11, t12, t16);
  `tools/r251-through-color/strength.sh` and `mutate.sh` prove the round sees it and a wrong copy.
- A fog creep (`TransfertStyle.fogCreep`, r252, no format change) is that same grade toward a mist, with its own
  amounts: `TransfertStyle.gradeAt`/`showsIncoming` (eased, far slots first, every slot swapped at the middle), copied
  in `plax_transfert_style.gd`'s `grade_at`/`shows_incoming`. Run the three frame checks on `engines/rounds/transfer`
  (t13, t14, t17); `tools/r252-fog-creep/strength.sh` and `mutate.sh` prove the round sees it and a wrong copy.
- A `SEQUENCE` layer's cycle (format 8) is drawn by `SequenceCycle` from integers only: GWT and GDScript round a float
  differently, so a float anywhere in the pick draws another ground in the browser or Godot. Its picks are pinned in
  `SequenceCases.sequenceCycleOfAKnownSeedIsPinned`: a change there is a change of every saved page's ground. Godot's
  copy is `plax_page.gd`'s `draw_cycle` (32-bit masked) and `plax_sequence.gd`'s `draw`:
  `engines/godot/tests/sequence_cycle.gd` holds them to the JVM's picks (`engines/rounds/sequence/picks.json`, written by
  `tools/r183-sequence/PickTable.java`) and to a walk over every slot; `engines/godot/tools/frame-check.sh` runs it with the
  `sequence` round. The three.js copy is `plax.js`'s `drawCycle`/`sequenceNext` (`>>> 0` after every shift) and
  `PlaxSequence.draw`: `engines/threejs/tests/sequence_cycle.html` holds them to the same, run by
  `engines/threejs/tools/frame-check.sh` with the `sequence` round.
- A `FLOOR` layer (r275, format 11) is drawn row by row, each row at its own speed and distance
  (`ParallaxLayer.measureFloor`/`drawFloor`, its strips cut when a setting changes, never in a frame), and
  `ParallaxPageReader.plant` moves every layer in front of it at the speed of the row under its foot, every `act()`,
  without touching its stored speed. Godot's copy is `plax_floor.gd`'s `measure`, `scroll`, `draw` and
  `plant`, three.js's `plax.js`'s `PlaxFloor` (r42); jME runs core's. Change the rows, the mapping or the planting and run the three frame checks on `engines/rounds/floor`;
  `tools/r275-floor/strength.sh` proves the round sees a floor against its flat twin, `mutate.sh` a wrong Godot copy.
- The dolly (r278, `ParallaxPageReader.setDolly`, no format change) draws each layer at its own zoom
  (`dollyZoom`: `1 - k (1 - zoom)`, k its speed over its page's front), tiled across its own view and placed from the
  view at zoom 1, through `DollyBatch` (its quads and particle vertices scaled into the camera's view); the effects keep
  the game's batch (jME's casts it) and take the layers' corner in `setView(width, height, left, floor)`. Godot's copy
  is `plax_background.gd`'s `_zoom_of`/`_anchor_of` (each layer in its own view at its own `_ppu`) and
  `plax_particles.gd`'s `place`; three.js's is `plax.js`'s `_zoomOf`/`_anchorOf` (r43). Change it and run the frame
  checks on `engines/rounds/dolly`;
  `tools/r278-dolly/mutate.sh` proves the round sees a wrong Godot copy.
- A tower (r276, format 12: `towerRadius`, `towerShade` on an IMAGE layer) is drawn by `ParallaxLayer.drawTower`
  (`ParallaxPageReader.towerRows` tiles it up): the front half of a cylinder in the view's middle, in
  `TOWER_STRIPS` strips of equal angle, each one `batch.draw`, its shade in the batch colour. Under libGDX's page fog
  the batch colour's red, green and alpha are the fog's: the shade rides in its blue, which `PAGE_FOG` reads as darkness
  (0 for every other layer). Godot's copy is `plax_tower.gd`; jME runs core's. Change it and run the three frame checks on
  `engines/rounds/tower`; `tools/r276-tower/strength.sh` proves the round sees the wrap and the shade, `mutate.sh`
  a wrong Godot copy and a wrong core law. Seen from close by (r350, format 14: the tower layer's `towerCamera`, in
  radii from its axis, above 1), each strip is scaled about the view's middle (`ParallaxLayer.towerScaleAt`: the
  courses arc) and the page's slower IMAGE, SHADER and SEQUENCE layers are drawn through `PanoramaBatch`
  (`ParallaxPageReader.nearTowerOf`/`panoramaRadiusOf`), Godot's `plax_panorama.gd`; round scenes w05-w08. three.js's
  copies are `plax.js`'s `PlaxTower` and `PlaxPanorama` (r43: the shade a per-corner colour, `Quads.shade`).
- A planet (r277, r347, format 13: the page's `planetRadius`) wraps a page's IMAGE, SHADER and SEQUENCE layers, still ones
  too, round one centre R under the middle of the view's bottom through `PlanetBatch`, which wraps the layer's batch
  (the dolly's, when dollied: R scaled to the layer's view, `planetInView`) and cuts each `draw(region, x, y, w, h)` at
  `PlanetBatch.STRIPS` strips fixed in the layer's view, each drawn as a quad (`draw(Texture, float[], ...)`) whose
  corners go to the angle dx / R, R + h from the centre (`placeX`/`placeY`; dx from the view's middle, h over its
  bottom); the tiles just over the view's top are drawn (`planetReachOf`). FLOOR and tower layers stay flat, each
  cross-faded page wrapped round its own. A PARTICLES effect is turned as one block as its layer box's middle is
  (`PlanetBatch.turn`), and a hook asks `ParallaxPageReader.planetPlaceAt`/`planetAngleAt` and draws turned
  (`JmeBatch` draws the quads and the turned region draw). Godot's copy is `plax_planet.gd` (quads by
  `draw_primitive`, from `_draw_region`), `planet_place_at`/`planet_angle_at` and `plax_particles.gd`'s placing;
  three.js's is `plax.js`'s `PlaxPlanet` (quads by `Quads.addCorners`), `planetPlaceAt`/`planetAngleAt` and
  `PlaxParticles.draw`'s `turn` (r43); jME runs core's. Change it and run the three frame checks on `engines/rounds/planet` (p08: a hook) and
  `engines/rounds/particles` (q09, q10); `tools/r277-planet/strength.sh` proves the round sees the planet,
  `mutate.sh` a wrong Godot copy (a leaning-less one among them) and a wrong core law.
- The browser suite's reader cases check tiling and cross-fades without a window, by recording draw calls on a
  `RecordingBatch`; `BrowserSuiteTest` runs them in `:core:test`. One class per subject (`TilingCases`,
  `TransferCases`, `HookCases`, `ParticleCases`, `ShaderCases`, `PageFogCases`, `SequenceCases`,
  `TransfertStyleCases`, `FloorCases`, `DollyCases`, `TowerCases`, `PlanetCases`, `LurkerCases`, `DepthCases`, `DetailCases`, `AnimatedPatchCases`, `RingsCases`), their builders in `ReaderFixtures`; a new subject's class goes in
  `BrowserSuite.all()`. Cover all four repeat modes (X, Y, XY, none).

## Browser (GWT)

- `core/src` is compiled to JavaScript by games. `./gradlew :core:gwtCheck` (part of `build`) proves it: no Kryo, no
  Jackson, no reflection, no `Cloneable`/`Object.clone()`, and only the JDK GWT emulates.
- Anything that reads or writes a file format goes in `core/src-jvm`, in the same package, and its file name in
  `Parallax.gwt.xml`'s excludes. Jackson annotations go in `pages/Json_MixIns`, Kryo serializers in `prepareKryo`: a
  mapper built without `Json_MixIns.MIX_INS` writes a different `.jplax`.
- A `core/src` member that needs `src-jvm` carries `@GwtIncompatible` and names the class fully qualified: an import of
  it fails the browser build.
- `ParallaxLayer.clone()` copies field by field: a new field goes there too, `ParallaxLayerTest` fails otherwise.
- `tools/browser-test.sh` runs `core/browser-test/cases` in headless Chrome (`--open`: in a window, the
  `browser-tests` lab). Those cases are GWT-safe code, no JUnit, no reflection; `BrowserSuiteTest` runs the same ones on
  the JVM. A test of what a browser game calls goes there; GWT floats are JavaScript doubles, so compare floats by
  `Float.floatToIntBits`, never by their printed text. GWT does not round a float either: a `static final float`
  holding `1 / 60f` steps a clock to another time than the literal does (r311 moved a lab's still 4/255), so a step
  that must match keeps the literal.
- Every headless Chrome here starts through `tools/browser.py` (r488): Playwright's `launch(p, chrome)`, a command
  line's `python3 tools/browser.py flags CHROME`. It draws WebGL on the GPU and falls back to SwiftShader, said on
  stderr, where there is none (CI); `PARALLAX_GL=soft` forces it. A new launch with flags of its own puts SwiftShader
  back on the CPU: about 5 cores a browser, 3-5 fps on a loaded machine.
- The HTML labs (`core/browser-test/webapp/*-lab.html`, r232) share one kit: `lab.css`, `lab.js` (Copy settings),
  `LabKit` (r311: the clip's clock, the panels, `exportClip`'s `<name>Act` that `tools/*-lab.sh` call, a lab shader's
  uniforms; r529: a lab's step, `clip`/`live` with its sliders, and its readout's `FrameCost`) and `LabControls.slider`, whose name shows up to its first " (", the rest a tooltip, one effect's sliders
  under its name in a `LabControls.section` (r419); a pick among names is a
  `LabControls.choice` (a select, its option's index as the value: r248), never a slider; a pick of what the panels
  show is on their titles over the canvas, `LabControls.panelChoice` (one panel's) or `stageChoice` (every panel's: a
  set, a pair of pages, a view), a name and a small ▾ (r428, `tools/r428-lab-chips/chips.sh OUT` clicks each). A new lab uses them, and
  `tools/r232-lab-kit/shots.sh OUT` (add the lab to its `shots.py`) fails a lab whose sliders need a scroll in the
  1580x800 window, a text under 14px, a value or a choice's name out of its box, a slider over names, or a page wider
  than a 390px phone. A new lab also gets a tile on `index.html`, the labs page `tools/browser-test.sh --open` shows
  (r418: the suite folded under the tiles), its still from `tools/r418-lab-tiles/tiles.sh` (add it to its `tiles.py`).
  Its launcher `tools/<name>-lab.sh` sources `tools/lab-serve.sh` (the WAR served, the window, the clip) and drives its
  headless modes through `tools/lab_driver.py`'s `Lab` (r528: the error capture, WebGL warnings included, sliders, the
  shot), keeping only its own modes: a fix to either reaches every lab.
- A lab is built to be judged at a glance (Simon, r452): split what is compared into clear panels, each titled with
  what it is; the one under judgement the largest and the first seen (A, top left), never a look-alike beside it
  unnamed; and any panel can be looked at alone. That last is the kit's: a lab places every panel through
  `LabKit.frame` (or `panel`/`quarter`), in the order of its titles, skipping the drawing when it returns false, and
  lab.js zooms the clicked or tapped one over the whole stage, the board's picture viewer's way (arrows, a swipe,
  Escape or "all" back). A panel's subject is framed in the panel itself (`AnimLab.HEART_FOCUS`): the zoom keeps that
  framing. `tools/r452-lab-zoom/zoom.sh OUT` (add the lab to its `zoom.py`) clicks every panel, desktop and phone, and
  fails a zoom showing another panel or coming back changed.

## Words

French names are kept: `transfert` = the cross-fade between two pages, `decal` = a
layer's starting offset in percent of the world.

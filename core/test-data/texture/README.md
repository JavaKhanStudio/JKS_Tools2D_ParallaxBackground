# Texture lab bases (r568)

Finished pages the texture bake (`tools/texture/texture.py`) is tried on. Each is a byte copy, never re-exported:

- `deux-generaux/`: the Mise en scène (MeS) card of Ficelle's deux-generaux capsule, 1280x800
  (`deux-generaux/deux-generaux/img/card/1280x800/p.*` in the deux-generaux repository, baked by Ficelle's
  `tools/plaxprops.py`).

`tools/texture-lab.sh` bakes every recipe of `texture.py` over each base into `core/build/texture-lab/` (never committed),
which the browser build copies beside the lab.

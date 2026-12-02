# r568 renders: the paper texture lab

- `all11.jpg`: every take, panel B of the lab at "its middle, 1:1" (a panel pixel one of a 1280x800 screen's), top
  left the card as baked. `allcard.jpg`: the same takes, the whole card.
- `atlas-castle-v1.jpg`: the first recipes on the atlas's castle region, 2x: halo wrapped round the region (a line at
  its top) and deckle melting the spires, both fixed. `atlas-castle-torn-v2.jpg`: the deckle as a warp.
- `texture-desktop.jpg`, `texture-phone.png`: tools/r232-lab-kit/shots.sh's shots of the lab.

Remake: `tools/texture-lab.sh --views DIR` (one still per take and view).
- `q82-vs-q90.png`: cut-paper's sky, 2x, at q82 (396 KB) and q90 (529 KB): the grain survives q82.
- all11/allcard: the last cell is the card as baked again, so the grid is two by four.
- `old11.jpg`, `oldcard.jpg` (I.R., after Simon's « Experiment with D a bit to give it an old picture look (for the WW2
  feel) »): the card as baked (OLD), kraft (D), kraft-old (1A), old-photo (1B), cut-paper-old (1C), cut-paper as picked
  (1D), at 1:1 and the whole card. Remake: `tools/texture-lab.sh --views DIR`, then
  `tools/r568/old_grid.py DIR 1 old11.jpg OLD=0 "D kraft=4" 1A=7 1B=8 1C=9 "1D cut-paper=5"` (0 for oldcard).

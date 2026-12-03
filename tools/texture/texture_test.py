"""texture.py (r568): a bake writes a new folder and leaves its base alone, is the same for the same seed, changes only
the regions' pixels, keeps a strip's tiling seam closed, and every recipe runs."""
import json
import os
import sys
import tempfile
import unittest

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import texture

ATLAS = """p.png
size: 96, 64
format: RGBA8888
filter: Linear,Linear
repeat: none
strip
  rotate: false
  xy: 4, 4
  size: 80, 24
  orig: 80, 24
  offset: 0, 0
  index: -1
blob
  rotate: false
  xy: 4, 36
  size: 40, 24
  orig: 40, 24
  offset: 0, 0
  index: -1
"""


def write_base(folder):
    px = np.zeros((64, 96, 4), np.uint8)
    px[..., :3] = (200, 30, 60)  # the gutter's colour: it must stay
    px[4:28, 4:84] = (90, 140, 170, 255)  # a full strip, as a tiled layer
    px[36:60, 4:44] = (40, 120, 80, 0)
    px[42:56, 10:38] = (40, 120, 80, 255)  # a cut-out with transparency round it
    Image.fromarray(px, "RGBA").save(os.path.join(folder, "p.png"))
    with open(os.path.join(folder, "p.atlas"), "w") as f:
        f.write(ATLAS)
    with open(os.path.join(folder, "p.jplax"), "w") as f:
        json.dump({"pageModel": {"atlasName": "p.atlas"}}, f)
    return px


def files(folder):
    out = {}
    for f in os.listdir(folder):
        with open(os.path.join(folder, f), "rb") as fh:
            out[f] = fh.read()
    return out


def read(folder):
    return np.array(Image.open(os.path.join(folder, "p.png")).convert("RGBA"))


class TextureTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.base = os.path.join(self.tmp.name, "base")
        os.makedirs(self.base)
        self.px = write_base(self.base)
        self.before = files(self.base)

    def tearDown(self):
        self.tmp.cleanup()

    def bake(self, name, recipe, seed=7):
        out = os.path.join(self.tmp.name, name)
        texture.bake(self.base, out, texture.RECIPES[recipe], seed, recipe)
        return out

    def test_every_recipe_bakes_a_new_folder_and_leaves_the_base(self):
        for recipe in texture.RECIPES:
            out = self.bake(recipe, recipe)
            self.assertEqual(sorted(os.listdir(out)), ["p.atlas", "p.jplax", "p.png", "texture.json"], recipe)
            self.assertFalse(np.array_equal(read(out), self.px), recipe + " changed nothing")
        self.assertEqual(files(self.base), self.before)

    def test_the_base_is_never_written_over(self):
        with self.assertRaises(SystemExit):
            texture.bake(self.base, self.base, texture.RECIPES["grain"], 7, "grain")

    def test_same_seed_same_bytes_another_seed_another_grain(self):
        a, b, c = self.bake("a", "card-stock"), self.bake("b", "card-stock"), self.bake("c", "card-stock", seed=8)
        self.assertTrue(np.array_equal(read(a), read(b)))
        self.assertFalse(np.array_equal(read(a), read(c)))

    def test_only_the_regions_change(self):
        for recipe in texture.RECIPES:
            px = read(self.bake(recipe, recipe))
            inside = np.zeros(px.shape[:2], bool)
            inside[4:28, 4:84] = inside[36:60, 4:44] = True
            self.assertTrue(np.array_equal(px[~inside], self.px[~inside]), recipe)

    def test_a_surface_step_keeps_the_alpha(self):
        for recipe in ("grain", "card-stock", "watercolour", "kraft"):
            px = read(self.bake(recipe, recipe))
            self.assertTrue(np.array_equal(px[..., 3], self.px[..., 3]), recipe)

    def test_a_tiled_strip_has_no_seam(self):
        """The strip's last column against its first (where the next tile starts) differs no more than two
        neighbouring columns inside it do."""
        for recipe in texture.RECIPES:
            px = read(self.bake(recipe, recipe))[4:28, 4:84, :3].astype(float)
            seam = np.abs(px[:, -1] - px[:, 0]).mean()
            inside = np.mean([np.abs(px[:, i + 1] - px[:, i]).mean() for i in range(px.shape[1] - 1)])
            self.assertLess(seam, inside * 2.5 + 1, recipe)

    def test_the_halo_falls_outside_the_cut_out_only(self):
        px = read(self.bake("cut", "cut-paper"))
        blob = px[36:60, 4:44, 3]
        self.assertTrue((blob[6:20, 6:34] == 255).all())
        self.assertGreater(blob[20:23, 9:38].max(), 20, "no shadow under the cut-out")
        self.assertLess(blob[0:3, 0:4].max(), 8, "shadow above-left, against its light")

    def test_set_changes_one_number(self):
        r = texture.apply_sets(texture.RECIPES["cut-paper"], ["grain.amount=0.2", "halo.dx=-2"])
        self.assertEqual(next(s for s in r if s["step"] == "grain")["amount"], 0.2)
        self.assertEqual(next(s for s in r if s["step"] == "halo")["dx"], -2)
        self.assertEqual(texture.RECIPES["cut-paper"][1]["step"], "mottle")



class CatalogueTest(unittest.TestCase):
    """docs/textures.md (r580): every recipe has its catalogue entry, its section and its swatch; the .md is what
    catalogue.py writes today."""

    def test_every_recipe_is_in_the_catalogue(self):
        for name in texture.RECIPES:
            entry = texture.CATALOGUE.get(name)
            self.assertIsNotNone(entry, name + ": add it to CATALOGUE, then run tools/texture/catalogue.py")
            self.assertTrue(entry.get("reads"), name)
            self.assertIn(entry.get("status"), (texture.PICKED, texture.UNPICKED), name)
            if entry["status"] == texture.PICKED:
                self.assertTrue(entry.get("for"), name + " is picked: say for what")
        self.assertEqual(sorted(texture.CATALOGUE), sorted(texture.RECIPES), "a CATALOGUE entry with no recipe")

    def test_the_doc_lists_every_recipe_with_its_swatch(self):
        import catalogue
        with open(catalogue.DOC, encoding="utf-8") as f:
            doc = f.read()
        self.assertEqual(doc, catalogue.markdown(), "docs/textures.md is stale: run tools/texture/catalogue.py")
        for name in ["none", *texture.RECIPES]:
            self.assertTrue(os.path.exists(os.path.join(catalogue.SWATCHES, name + ".webp")),
                            name + ": no swatch, run tools/texture/catalogue.py")
        for name in texture.RECIPES:
            self.assertIn("\n## " + name + "\n", doc)

    def test_catalogue_json_names_every_recipe(self):
        names = [e["name"] for e in texture.catalogue()]
        self.assertEqual(names, list(texture.RECIPES))


if __name__ == "__main__":
    unittest.main()

"""r568: the old-picture ask's grid: panel B of tools/texture-lab.sh --views stills, each stamped, two columns.

    python3 tools/r568/old_grid.py VIEWS_DIR VIEW OUT.jpg STAMP=TAKE_INDEX ...

STAMP '-' burns nothing (atelier attach --stamp burns it). TAKE_INDEX is the lab's take (0 as baked, then texture.RECIPES' order); VIEW 1 is "its middle, 1:1", 0 the whole card.
"""
import sys

from PIL import Image, ImageDraw, ImageFont

BOX = (772, 50, 1528, 522)  # panel B in a 1540x700 lab still


def main(argv):
    views, view, out, cells = argv[0], argv[1], argv[2], argv[3:]
    font = ImageFont.load_default(size=26)
    tiles = []
    for cell in cells:
        stamp, take = cell.split("=")
        im = Image.open(f"{views}/t{take}v{view}.png").convert("RGB").crop(BOX)
        if stamp == "-":
            tiles.append(im)
            continue
        d = ImageDraw.Draw(im)
        x0, y0, x1, y1 = d.textbbox((0, 0), stamp, font=font)
        d.rectangle((im.width - (x1 - x0) - 28, 8, im.width - 8, 8 + (y1 - y0) + 20), fill=(20, 20, 20))
        d.text((im.width - (x1 - x0) - 18, 18 - y0), stamp, font=font, fill=(255, 220, 80))
        tiles.append(im)
    w, h = tiles[0].size
    rows = (len(tiles) + 1) // 2
    grid = Image.new("RGB", (w * 2 + 6, h * rows + 6 * (rows - 1)), (0, 0, 0))
    for i, t in enumerate(tiles):
        grid.paste(t, ((i % 2) * (w + 6), (i // 2) * (h + 6)))
    grid.save(out, quality=92)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

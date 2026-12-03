#!/usr/bin/env python3
"""Writes the clouds round (r558): engines/rounds/clouds/c01.jplax to c05.jplax and its round.json, WISPS in the clouds
lab's three settings (CloudsLab: SKY_TOP, SKY_LOW, LIT, SHADE, WISPS_STYLE and its suns, Simon's pick on r556). Each
page is the setting's sky (one gradient down the view, as the lab draws it) and one WISPS layer at the lab's size and
size (1.6 x the world's width), its foot a fifth of the way up (the lab's is halfway, its panels framed on the sky), drifting as calm's clouds do. The layer's quad is the beach
atlas's far layer, l0: WISPS never reads it, so a reader drawing the layer plain draws that painting.
c01 the Mediterranean day, its sun the page's (left of the middle, high). c02 the cold forest night, its moon high on
the right, the layer flipped on X and 0.8 x the world's width: its tiles meet inside the view, where a cell count that
is not whole would show a seam. c03 the medieval fantasy dusk, its sun low on the right: lit bellies and the silver
lining. c04 c01's page with the game's sun (ParallaxPageReader.setCloudSun, never stored) low on the right: it must
draw otherwise than c01. c05 is a check, no setting: sharp, fast and fully lined, its sun in the cloud band.
Run from the repository root: python3 core/test-data/clouds/make_round.py."""
import json
import math
from pathlib import Path

OUT = Path('engines/rounds/clouds')
WORLD_WIDTH, WORLD_HEIGHT = 40, 22.5
SKY_TOP = [[0.16, 0.45, 0.86], [0.015, 0.03, 0.085], [0.27, 0.33, 0.64]]
SKY_LOW = [[0.74, 0.88, 0.97], [0.09, 0.15, 0.27], [0.99, 0.74, 0.50]]
LIT = [[1, 1, 1], [0.50, 0.60, 0.80], [1, 0.90, 0.68]]
SHADE = [[0.50, 0.64, 0.86], [0.045, 0.07, 0.15], [0.56, 0.38, 0.56]]
STYLE = [[0.52, 2.2, 6, 0.30, 0.45, 0.6, 0.2, 0.75, 0.04], [0.60, 2, 7, 0.35, 0.45, 0.5, 0.9, 0.7, 0.03],
         [0.56, 2.4, 6, 0.30, 0.45, 0.6, 0.6, 0.8, 0.04]]
# CloudsLab.SUN_ANGLE, SUN_FOOT, SUN_RISE: the sun or moon round an arc, in the view.
SUN_ANGLE = [118, 60, 20]
NAMES = ['Mediterranean day', 'cold forest night', 'medieval fantasy dusk']
FIELDS = ['cloudCoverage', 'cloudCellHeight', 'cloudStretch', 'cloudSoftness', 'cloudBase', 'cloudFlatness',
          'cloudLining', 'cloudOpacity', 'cloudChurn']


def color(rgb):
    return {'r': rgb[0], 'g': rgb[1], 'b': rgb[2], 'a': 1.0}


def sun(s):
    a = math.radians(SUN_ANGLE[s])
    return round(0.5 + 16 * math.cos(a) / WORLD_WIDTH, 4), round((12 + 8.5 * math.sin(a)) / WORLD_HEIGHT, 4)


def page(s, size=1.6, flip=False):
    x, y = sun(s)
    layer = {'regionName': 'l0', 'regionPosition': 0, 'flipX': flip, 'flipY': False,
             'parallaxScalingSpeedX': 0.011, 'parallaxScalingSpeedY': 0.0, 'speedXAtRest': 54.3,
             'sizeRatio': size, 'decal_X_Ratio': 0.0, 'decal_Y_Ratio': 20.0,
             'padX': 0.0, 'padXFactor': 0.0, 'padY': 0.0, 'padYFactor': 0.0, 'mirror': False,
             'kind': 'SHADER', 'name': 'clouds', 'shaderEffect': 'WISPS',
             'shaderAmplitude': 0.0, 'shaderWavelength': 0.0, 'shaderSpeed': 0.0,
             'cloudLit': color(LIT[s]), 'cloudShade': color(SHADE[s]), 'cloudSunX': x, 'cloudSunY': y}
    layer.update(zip(FIELDS, STYLE[s]))
    return {'topHalf_top': color(SKY_TOP[s]), 'topHalf_bottom': color(SKY_LOW[s]), 'topHalfSize': 0.0,
            'bottomHalf_top': color(SKY_LOW[s]), 'bottomHalf_bottom': color(SKY_LOW[s]), 'bottomHalfSize': 1.0,
            'repeatOnX': True, 'repeatOnY': False,
            'pageModel': {'atlasName': 'beach.atlas', 'outside': False, 'pageList': [layer]}}


def scene(id_, name, about, **extra):
    return dict({'id': id_, 'page': f'engines/rounds/clouds/{id_}.jplax', 'atlasDir': 'core/test-data/anim',
                 'name': name, 'about': about}, **extra)


pages = {'c01': page(0), 'c02': page(1, size=0.8, flip=True), 'c03': page(2), 'c04': page(0), 'c05': page(1)}
# c05 is no setting: the night's colours with sharp edges, a fast churn and a full silver lining, its sun inside the
# cloud band, so the finest octave's churn and the sun's reckoning in the view (its aspect) move whole edges.
pages['c05']['pageModel']['pageList'][0].update(cloudSoftness=0.08, cloudChurn=0.5, cloudLining=1.0)
for name, p in pages.items():
    (OUT / f'{name}.jplax').write_text(json.dumps(p, indent=1) + '\n')

round_ = {
    'round': 'clouds',
    'about': 'WISPS (r558, format 19): the cloud shader Simon kept on r556, streaks of value noise made in the shader, '
             'in the clouds lab\'s three settings at its numbers. Written by core/test-data/clouds/make_round.py. Read '
             'by shots/.../ParallaxShots, engines/godot/tests/shots.gd, engines/jme\'s JmeParallaxShots and '
             'engines/threejs/tests/shots.js. The clouds are a small part of a still: a wrong light, colour, churn or '
             'lining moves the mean by under 2 / 255, so pixelsOff gates it (0.5% to 3.5% of a still off by over 32; '
             'tools/r558-wisps/strength.sh). mutate.sh proves the round sees a wrong Godot, jME or three.js copy.',
    'pixelsOff': 0.1,
    'scenes': [
        scene('c01', 'wisps-day', 'the Mediterranean day: white wisps over a blue sky, shaded blue on their far side '
              'from the sun, which stands left of the middle, high (the page\'s cloudSun)'),
        scene('c02', 'wisps-night-flipped-tiled', 'the cold forest night: moonlit wisps, dark blue shade, the moon '
                     'high on the right, a strong silver lining near it; the layer flipped on X and 0.8 x the world '
                     'wide, its tiles meeting inside the view with no seam (whole cells across)'),
        scene('c03', 'wisps-dusk-low-sun', 'the medieval fantasy dusk: warm lit sides and violet shade, the sun low on '
                     'the right, its silver lining on the thin edges near it'),
        scene('c04', 'wisps-day-games-sun', 'c01\'s page with the game\'s sun low on the right '
                     '(ParallaxPageReader.setCloudSun, never stored): the lit sides turn toward it',
              cloudSun=[0.9, 0.3]),
        scene('c05', 'wisps-sharp-fast-sun-inside', 'no setting, a check: the night\'s colours with sharp edges '
                     '(softness 0.08), a fast churn (0.5 cells a second) and a full silver lining, the game\'s sun '
                     'inside the cloud band on the left: the finest octave\'s churn and the sun\'s place in the view '
                     '(the view\'s aspect) move whole edges', cloudSun=[0.3, 0.62]),
    ],
}
(OUT / 'round.json').write_text(json.dumps(round_, indent=1) + '\n')

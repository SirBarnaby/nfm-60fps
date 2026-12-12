"""Draw order, as the player sees it (-Dnfm.motiontest.order).

The game has no depth buffer: it sorts what it draws by distance and draws
the farthest first, so a polygon drawn later covers one drawn before. Where
that order is wrong, something shows through what is in front of it: a
wheel over the body in front of it, a car over the snow it stands in.

The order probe writes the scene the game kept for a tick, as the graphics
card places it, with every corner's depth from the camera (order-*.bin:
the scene list, then each polygon's corner depths, see
RetainedScene.writeDepths) and the cars' polygons by their tags
(cars-*.txt). This script fills every polygon into a picture at half size
twice: in the game's order (the last drawn wins a pixel), and keeping the
nearest at each pixel (the depth between the corners as the picture's
perspective has it: 1/depth changes evenly across the screen). Where the two
differ and the polygon the game left on top is farther than the one it
covered (by more than 1% and a unit), the game drew something over a thing
in front of it. Those places are listed by what drew the two polygons (a
car's body or wheels, the stage, an extra), and each pair is told apart:

  in front  the covered polygon is nearer wherever the two overlap: drawing
            the other over it is wrong everywhere, an order bug
  crossing  each is nearer in part of where they overlap (they pass through
            each other or touch): no order of the two is right everywhere

The graphics card draws a race with a depth test (GpuDisplay, Shaders'
DEPTH_FS): it first finds the nearest surface at every pixel, then draws in
the game's order only what is not behind it by more than the same 1% and a
unit. By default this script works that out too, as the player sees it on
the card: the nearest of the polygons with depth (all corners placed, none
nearer than the camera's own 50 units: those write no depth, nor does a
mark laid on a surface, a car's shadow: see SceneList.MARK), then the
game's order, a polygon kept at a pixel where it lies within the tolerance
of the nearest there or has no depth (a sky or ground band, the far
mountains and clouds, a corner the game worked out on the screen; a
polygon reaching the eye is tested on its
corners as placed, clamped at 50). It lists the pairs left, and by what
drew them the pixels the test hides that the game's order showed: a mark
laid on a surface but under it (a shadow, a far trail) shows there, to be
lifted onto it. With --software it reads the picture in the game's order
alone, as the software renderer (and the hidden runs) draw it. Left out on
both: see-through polygons count as solid (the card leaves their dithered
pixels out of the depth too), and pixels are judged at half size.

Usage: order.py <dir> [--software] [--top 12] [--json out.json] [--pictures <dir> [--only <group>]]
                [--scenes <name>...]
       order.py --self-test
Exit code 1 when a pair lying wholly in front is left (the picture spec's
"Nothing is drawn over what is in front of it"), or when the depth flags the
card gives a polygon (written after the depths, ProjectedScene#depthFlags)
are not what its corners' depths say: no depth where a corner has none, a
mark where it was drawn as one.
"""
import argparse
import glob
import json
import os
import re
import struct
import sys
import tempfile
from collections import defaultdict

import numpy as np
from PIL import Image, ImageDraw

FILL, DRAW, FILL_RECT, FILL_X, DRAW_X = 2, 3, 4, 6, 7
TAG, PANE, MARK = 8, 10, 12
NO_DEPTH, MARKED, FAR = 1, 2, 3  # the card's depth flags (SceneGeometry: a vertex's role / ROLE_NO_DEPTH)
UNTAGGED = 2**31 - 1
ITEMS = -(2**30)
W, H = 1280, 720
SCALE = 0.5  # the pictures are filled at half size
NEAR_Z = 50.0  # corners nearer than this are placed clamped (Medium.cz): such polygons are left out
TOLERANCE = 0.01  # a polygon is behind another where it is farther by more than this share and a unit
LEAST_PIXELS = 6  # pairs covering fewer half-size pixels than this are touching edges, not listed
CROSSING = 0.05  # a pair crosses where the top one is nearer over at least this share of where they overlap
# the weather's items by the first number of each (WeatherFeature's *_ITEM and *_ITEMS), so its pairs are told by layer
WEATHER_ITEMS = [(0, 'fall'), (64, 'weather'), (90, 'dry'), (92, 'snow trench'), (93, 'snow bed'), (94, 'reflection'),
                 (95, 'snow field'), (96, 'bolt'), (97, 'wash'), (98, 'snow road'), (100, 'splash'), (101, 'lens'),
                 (200, 'spray'), (1200, 'wiper'), (1300, 'helmet wiper'), (1310, 'car lights'),
                 (1400, 'snow on car'), (1600, 'snow heap'), (1800, 'snow drift'), (2000, 'snow by wheel'),
                 (2200, 'snow trench by car'), (2600, 'snow bank'), (3000, 'snow puff')]


def read(path):
    """The scene list (int32 array), each polygon's corner depths by where its exact x corners start, and the depth
    flags the card gives each polygon by the same (None in a probe written before them: 1 no depth, 2 a mark, 0 its
    depth written, see ProjectedScene#depthFlags)."""
    raw = open(path, 'rb').read()
    (n,) = struct.unpack_from('>i', raw, 0)
    data = np.frombuffer(raw, dtype='>i4', count=n, offset=4)
    at = 4 + 4 * n
    (count,) = struct.unpack_from('>i', raw, at)
    at += 4
    depths = {}
    for _ in range(count):
        start, k = struct.unpack_from('>ii', raw, at)
        at += 8
        depths[start] = np.frombuffer(raw, dtype='>f4', count=k, offset=at).astype(np.float64)
        at += 4 * k
    flags = None
    if at < len(raw):
        (count,) = struct.unpack_from('>i', raw, at)
        pairs = np.frombuffer(raw, dtype='>i4', count=2 * count, offset=at + 4)
        flags = {int(pairs[2 * j]): int(pairs[2 * j + 1]) for j in range(count)}
    return data, depths, flags


def load_cars(path):
    """A car polygon's tag -> (car, its polygon, 'wheel' or 'body'), from cars-*.txt."""
    cars = {}
    if os.path.exists(path):
        for line in open(path):
            tag, car, poly, part = line.split()
            cars[int(tag)] = (int(car), int(poly), part)
    return cars


def owner(tag, names, cars):
    """What drew a polygon, as a short name: an extra's id, 'car N body/wheel/shadow', 'stage', 'ground'."""
    if tag is None or tag == UNTAGGED:
        return 'untagged'
    if tag < ITEMS:
        v = tag + 2**31
        name = names.get(v >> 22, 'extra ' + str(v >> 22))
        if name == 'weather':
            item = v & 0x3fffff
            return 'weather ' + [n for first, n in WEATHER_ITEMS if first <= item][-1]
        return name
    if tag < 0:
        return 'ground'
    car = cars.get(tag & ~3)
    if car is not None:
        return f'car {car[0]} ' + (car[2] if tag & 3 == 0 else 'shadow')
    return 'stage'


def kind(name):
    """An owner's name without the car's number: what the pairs are grouped by."""
    return re.sub(r'^car \d+ ', 'car ', name)


def polygons(data, depths):
    """The filled polygons in the order drawn: (tag, xy (n,2) in the picture, z (n,) or None, rgb, mark: a mark
    laid on a surface, which writes no depth, and where its exact x corners start in the list or None)."""
    out = []
    i = 0
    tag = None
    color = 0
    marking = False
    pane_at = None
    size = len(data)
    d = data
    while i < size:
        op = int(d[i])
        if op == TAG:
            tag = int(d[i + 1])
            i += 2
        elif op == 1:
            color = int(d[i + 1]) & 0xffffff
            i += 2
        elif op in (5, 9, 11):
            i += 2
        elif op == MARK:
            marking = int(d[i + 1]) != 0
            i += 2
        elif op == FILL_RECT:
            i += 5
        elif op == PANE:
            pane_at = (float(d[i + 1]), float(d[i + 2]))
            i += 5
        elif op in (FILL, DRAW, FILL_X, DRAW_X):
            n = int(d[i + 1])
            if op in (FILL_X, DRAW_X):
                start = i + 2 + 2 * n
                bits = np.asarray(d[start:start + 2 * n], dtype=np.uint32)
                f = bits.view(np.float32).astype(np.float64)
                xy = np.stack([f[:n], f[n:]], axis=1)
                z = depths.get(start)
                i = start + 2 * n
                exact_at = start
            else:
                xy = np.stack([np.asarray(d[i + 2:i + 2 + n], dtype=np.float64),
                               np.asarray(d[i + 2 + n:i + 2 + 2 * n], dtype=np.float64)], axis=1)
                z = None
                exact_at = None
                i += 2 + 2 * n
            if pane_at is not None:
                xy = xy + pane_at
            if op in (FILL, FILL_X):
                out.append((tag, xy, z, color, marking, exact_at))
        else:
            raise ValueError(f'op {op} at {i}')
    return out


def plane(xy, z):
    """1/depth across the screen as a*x + b*y + c, fitted through the corners (exact for a flat polygon)."""
    w = 1.0 / z
    a = np.column_stack([xy[:, 0], xy[:, 1], np.ones(len(z))])
    coef, *_ = np.linalg.lstsq(a, w, rcond=None)
    return coef


def mask(xy):
    """The polygon's pixels at half size: (x0, y0, bool array) or None when it covers none."""
    p = xy * SCALE
    x0 = max(0, int(np.floor(p[:, 0].min())))
    y0 = max(0, int(np.floor(p[:, 1].min())))
    x1 = min(int(W * SCALE), int(np.ceil(p[:, 0].max())) + 1)
    y1 = min(int(H * SCALE), int(np.ceil(p[:, 1].max())) + 1)
    if x1 <= x0 or y1 <= y0:
        return None
    img = Image.new('1', (x1 - x0, y1 - y0), 0)
    ImageDraw.Draw(img).polygon([(float(x - x0), float(y - y0)) for x, y in p], fill=1)
    m = np.asarray(img, dtype=bool)
    if not m.any():
        return None
    return x0, y0, m


def group(over, covered):
    """The group a pair is counted in: what drew the two, without the cars' numbers, '(same car)' when one car drew both."""
    same_car = over.startswith('car ') and over.split()[:2] == covered.split()[:2]
    return f'{kind(over)} over {kind(covered)}' + (' (same car)' if same_car else '')


def kept(w, near_w):
    """Where a polygon at 1/depth w is kept by the card's depth test, the nearest surface there at near_w: not
    behind it by more than the tolerance (no nearest surface: kept)."""
    with np.errstate(divide='ignore', invalid='ignore'):
        limit = np.where(np.isfinite(near_w), near_w / ((1 + TOLERANCE) + near_w), -np.inf)
    return w >= limit


def analyse_scene(path, names, only=None, card=True):
    """One scene: the pairs drawn in the wrong order, as the card draws it with its depth test (or in the game's
    order alone, {@code card} false), the pixels the test hides by what drew them, and the pictures' buffers
    (marking only the pairs of groups holding {@code only}, when given)."""
    data, depths, flags = read(path)
    cars = load_cars(os.path.join(os.path.dirname(path), re.sub(r'^order-(.*)\.bin$', r'cars-\1.txt',
                                                                os.path.basename(path))))
    polys = polygons(data, depths)
    w, h = int(W * SCALE), int(H * SCALE)
    top = np.full((h, w), -1, dtype=np.int32)  # the game's order: the last drawn
    near = np.full((h, w), -1, dtype=np.int32)  # the nearest
    near_w = np.full((h, w), -np.inf)
    colour = np.zeros((h, w, 3), dtype=np.uint8)
    planes = {}
    masks = {}
    tested = {}  # a polygon reaching the eye: 1/depth on its corners as placed (clamped), for the card's test
    for k, (tag, xy, z, rgb, marked, _) in enumerate(polys):
        m = mask(xy)
        if m is None:
            continue
        x0, y0, mm = m
        sl = (slice(y0, y0 + mm.shape[0]), slice(x0, x0 + mm.shape[1]))
        colour[sl][mm] = ((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255)
        top[sl][mm] = k
        masks[k] = m
        if z is None or len(z) != len(xy) or not np.isfinite(z).all():
            continue  # no depth written (a sky or ground band or far scenery, behind everything; a corner on the lens)
        if (z < NEAR_Z).any():
            tested[k] = plane(xy, np.maximum(z, NEAR_Z))  # reaching the eye: writes no depth
            continue
        coef = plane(xy, z)
        planes[k] = coef
        if marked:
            continue  # a mark laid on a surface (a car's shadow) writes no depth: it never hides anything
        ys, xs = np.nonzero(mm)
        px = (xs + x0 + 0.5) / SCALE
        py = (ys + y0 + 0.5) / SCALE
        wv = coef[0] * px + coef[1] * py + coef[2]
        cur = near_w[ys + y0, xs + x0]
        nearer = wv > cur
        near_w[ys[nearer] + y0, xs[nearer] + x0] = wv[nearer]
        near[ys[nearer] + y0, xs[nearer] + x0] = k
    shown = top  # the game's order alone
    if card:
        # the card: the game's order again, each polygon kept where the depth test lets it through
        shown = np.full((h, w), -1, dtype=np.int32)
        colour = np.zeros((h, w, 3), dtype=np.uint8)
        for k, (tag, xy, z, rgb, _, _) in enumerate(polys):
            m = masks.get(k)
            if m is None:
                continue
            x0, y0, mm = m
            ys, xs = np.nonzero(mm)
            coef = planes.get(k, tested.get(k))
            if coef is not None:
                px = (xs + x0 + 0.5) / SCALE
                py = (ys + y0 + 0.5) / SCALE
                keep = kept(coef[0] * px + coef[1] * py + coef[2], near_w[ys + y0, xs + x0])
                ys, xs = ys[keep], xs[keep]
            shown[ys + y0, xs + x0] = k
            colour[ys + y0, xs + x0] = ((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255)
    # what the depth test hides that the game's order showed, by what drew it and what shows instead
    hidden = defaultdict(int)
    gone = (top != shown) & (top >= 0)
    if gone.any():
        under, over = np.unique(np.stack([top[gone], shown[gone]], axis=1), axis=0, return_counts=True)
        for (a, b), n in zip(under, over):
            hidden[(owner(polys[a][0], names, cars), owner(polys[b][0], names, cars) if b >= 0 else 'nothing')] += \
                int(n)
    # where the polygon shown is not the nearest, and is farther than it by more than the tolerance
    ys, xs = np.nonzero((shown != near) & (near >= 0) & (shown >= 0))
    pairs = defaultdict(int)
    for y, x in zip(ys, xs):
        a, b = int(shown[y, x]), int(near[y, x])
        if a not in planes:
            continue
        px, py = (x + 0.5) / SCALE, (y + 0.5) / SCALE
        za = 1.0 / max(1e-12, planes[a] @ (px, py, 1.0))
        zb = 1.0 / max(1e-12, planes[b] @ (px, py, 1.0))
        if za > zb * (1 + TOLERANCE) + 1.0:
            pairs[(a, b)] += 1
    found = []
    wrong = np.zeros((h, w), dtype=np.int8)
    for (a, b), count in pairs.items():
        if count < LEAST_PIXELS:
            continue
        crossing = bool(crosses(planes[a], masks[a], planes[b], masks[b]))
        na = owner(polys[a][0], names, cars)
        nb = owner(polys[b][0], names, cars)
        za = float(np.mean(polys[a][2]))
        zb = float(np.mean(polys[b][2]))
        found.append({'over': na, 'covered': nb, 'pixels': count, 'crossing': crossing,
                      'over_index': a, 'covered_index': b, 'over_depth': round(za, 1), 'covered_depth': round(zb, 1),
                      'at': [int(v) for v in np.mean(polys[b][1], axis=0)]})
        if only is None or only in group(na, nb):
            sel = (shown == a) & (near == b)
            wrong[sel] = 1 if crossing else 2
    hides = [{'hidden': a, 'under': b, 'pixels': n} for (a, b), n in sorted(hidden.items(), key=lambda kv: -kv[1])]
    if card and gone.any():
        # the pixels the test hides (of the groups holding {@code only}, when given), marked
        held = np.array([only is None or only in owner(t, names, cars) for t, _, _, _, _, _ in polys] + [False])
        wrong[gone & held[top] & (wrong == 0)] = 3
    return found, colour, wrong, len(polys), hides, flag_check(polys, flags)


def crosses(pa, ma, pb, mb):
    """Whether the top polygon (plane pa, mask ma) is nearer than the covered one over a real share of where the
    two overlap: they cross, each in front in part."""
    xa, ya, a = ma
    xb, yb, b = mb
    x0, y0 = max(xa, xb), max(ya, yb)
    x1 = min(xa + a.shape[1], xb + b.shape[1])
    y1 = min(ya + a.shape[0], yb + b.shape[0])
    if x1 <= x0 or y1 <= y0:
        return False
    both = a[y0 - ya:y1 - ya, x0 - xa:x1 - xa] & b[y0 - yb:y1 - yb, x0 - xb:x1 - xb]
    ys, xs = np.nonzero(both)
    if len(ys) == 0:
        return False
    px = (xs + x0 + 0.5) / SCALE
    py = (ys + y0 + 0.5) / SCALE
    za = 1.0 / np.maximum(1e-12, pa[0] * px + pa[1] * py + pa[2])
    zb = 1.0 / np.maximum(1e-12, pb[0] * px + pb[1] * py + pb[2])
    in_front = za * (1 + TOLERANCE) + 1.0 < zb  # the top polygon nearer: drawn over rightly there
    return in_front.mean() >= CROSSING


def picture(colour, wrong, path):
    """The scene as drawn, every wrongly covered pixel marked: magenta where the polygon on top lies wholly behind
    the one it covers, yellow where the two cross; cyan where the card's depth test hides what the game's order
    showed."""
    img = colour.copy()
    img[wrong == 2] = (255, 0, 255)
    img[wrong == 1] = (255, 220, 0)
    img[wrong == 3] = (0, 230, 255)
    Image.fromarray(img).resize((W, H), Image.NEAREST).save(path)


def flag_check(polys, flags):
    """Whether the card gives each of the scene's polygons the depth flag its corners' depths say (3 behind
    everything: a corner on a sky or ground band or of the far scenery, infinitely far; 1 on the lens: a corner with no depth; 2 a mark
    laid on a surface; 0 its depth written): how many were checked, how many differ and
    the first that does (where its corners start, the flag wanted, the card's); None for a probe without them."""
    if flags is None:
        return None
    checked = differ = 0
    first = None
    for _, _, z, _, marked, at in polys:
        if at is None or z is None:
            continue  # not in the recording: no depth here, none on the card (all its corners worked out there)
        want = FAR if np.isinf(z).any() else NO_DEPTH if np.isnan(z).any() else MARKED if marked else 0
        got = flags.get(at)
        checked += 1
        if got != want:
            differ += 1
            first = first or (at, want, got)
    return checked, differ, first


def analyse(folder, names, pictures=None, only=None, scenes=None, card=True):
    paths = sorted(glob.glob(os.path.join(folder, 'order-*.bin')))
    if scenes:
        paths = [p for p in paths if any(s in os.path.basename(p) for s in scenes)]
    report = []
    for path in paths:
        found, colour, wrong, count, hides, flags = analyse_scene(path, names, only, card)
        name = re.sub(r'^order-|\.bin$', '', os.path.basename(path))
        report.append({'scene': name, 'polygons': count, 'pairs': found, 'hidden': hides, 'flags': flags})
        if pictures and wrong.any():
            os.makedirs(pictures, exist_ok=True)
            picture(colour, wrong, os.path.join(pictures, name + '.png'))
    return report


def summary(report):
    """Pairs by what drew the two, added up over the scenes: in front and crossing, pairs and pixels."""
    groups = defaultdict(lambda: {'in front': 0, 'in front px': 0, 'crossing': 0, 'crossing px': 0, 'scenes': set(),
                                  'worst': None})
    for scene in report:
        for p in scene['pairs']:
            g = groups[group(p['over'], p['covered'])]
            k = 'crossing' if p['crossing'] else 'in front'
            g[k] += 1
            g[k + ' px'] += p['pixels']
            g['scenes'].add(scene['scene'])
            if not p['crossing'] and (g['worst'] is None or p['pixels'] > g['worst'][1]['pixels']):
                g['worst'] = (scene['scene'], p)
    return groups


def summary_hidden(report):
    """The pixels the card's depth test hides that the game's order showed, by what drew them and what shows
    instead, added up over the scenes."""
    groups = defaultdict(lambda: {'pixels': 0, 'scenes': set(), 'worst': None})
    for scene in report:
        for h in scene.get('hidden', []):
            g = groups[f"{kind(h['hidden'])} under {kind(h['under'])}"]
            g['pixels'] += h['pixels']
            g['scenes'].add(scene['scene'])
            if g['worst'] is None or h['pixels'] > g['worst'][1]:
                g['worst'] = (scene['scene'], h['pixels'])
    return groups


SOURCES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'nfm', 'lit')


def mirrored():
    """The numbers this script takes from the game, each with the one in its sources: (name, here, there; None
    where the sources do not say), or None where the sources are not beside this script."""
    if not os.path.isdir(SOURCES):
        return None

    def find(rel, pattern):
        with open(os.path.join(SOURCES, *rel.split('/')), encoding='utf-8') as f:
            m = re.search(pattern, f.read())
        return float(m.group(1)) if m else None

    ops = [('FILL_POLYGON', FILL), ('DRAW_POLYGON', DRAW), ('FILL_RECT', FILL_RECT), ('FILL_POLYGON_EXACT', FILL_X),
           ('DRAW_POLYGON_EXACT', DRAW_X), ('TAG', TAG), ('PANE', PANE), ('MARK', MARK)]
    found = [('SceneList.' + name, here, find('gpu/SceneList.java', rf'static final int {name} = (\d+);'))
             for name, here in ops]
    found.append(('Medium.cz', NEAR_Z, find('Medium.java', r'public static int cz = (\d+);')))
    found.append(('DEPTH_FS push back', 1 + TOLERANCE,
                  find('gpu/Shaders.java', r'\(([\d.]+) \* depth\.y \+ pos\.z\)')))
    no_depth = find('gpu/SceneGeometry.java', r'ROLE_NO_DEPTH = (\d+);')
    mark = find('gpu/SceneGeometry.java', r'ROLE_MARK = (\d+);')
    found.append(('ROLE_MARK / ROLE_NO_DEPTH', MARKED, mark / no_depth if mark and no_depth else None))
    return found


def self_test():
    """Three pairs of squares, in made-up scenes written as the probe writes them: one nearer square drawn first
    and a farther one over it (an order bug, wholly in front), two squares crossing each other in depth drawn in
    either order (crossing), and a farther square drawn first (right). Found as such, and nothing else."""
    def square(x, y, side, z):  # z per corner: top left, top right, bottom right, bottom left
        return [x, x + side, x + side, x], [y, y, y + side, y + side], z

    def scene(shapes, flip=None):  # with flip, the card's depth flags too, the one of shape flip wrong
        data = []
        depth_rows = []
        flags = []
        for tag, (xs, ys, zs), *marked in shapes:
            data += [TAG, tag] + ([MARK, 1] if marked else [])
            n = len(xs)
            start = len(data) + 2 + 2 * n
            data += [FILL_X, n] + [int(v) for v in xs] + [int(v) for v in ys]
            data += [struct.unpack('>i', struct.pack('>f', float(v)))[0] for v in xs]
            data += [struct.unpack('>i', struct.pack('>f', float(v)))[0] for v in ys]
            data += [MARK, 0] if marked else []
            depth_rows.append((start, zs))
            flags.append((start, (MARKED if marked else 0) ^ (NO_DEPTH if len(flags) == flip else 0)))
        raw = struct.pack('>i', len(data)) + struct.pack(f'>{len(data)}i', *data)
        raw += struct.pack('>i', len(depth_rows))
        for start, zs in depth_rows:
            raw += struct.pack('>ii', start, len(zs)) + struct.pack(f'>{len(zs)}f', *zs)
        if flip is not None:
            raw += struct.pack('>i', len(flags)) + b''.join(struct.pack('>ii', a, f) for a, f in flags)
        return raw

    def extra(n):  # an extra's tag, so each shape is named by what drew it
        return (n << 22) - 2**31

    names = {1: 'near', 2: 'far', 3: 'cross', 4: 'lean', 5: 'back', 6: 'front', 7: 'surface', 8: 'mark', 9: 'sunk',
             10: 'floor', 11: 'sunk shadow', 12: 'shadow', 13: 'body'}
    near_first = [(extra(1), square(100, 100, 200, [300] * 4)), (extra(2), square(200, 200, 200, [600] * 4))]
    # the second square leans: nearer than the first on its left, farther on its right
    crossing = [(extra(3), square(600, 100, 200, [500] * 4)), (extra(4), square(650, 150, 200, [300, 900, 900, 300]))]
    right = [(extra(5), square(900, 300, 200, [800] * 4)), (extra(6), square(950, 350, 200, [400] * 4))]
    # marks laid on a surface: one within the tolerance of it, one under it by more
    marks = [(extra(7), square(100, 450, 250, [500] * 4)), (extra(8), square(120, 470, 60, [503] * 4)),
             (extra(9), square(220, 470, 60, [520] * 4))]
    # marks drawn as such (SceneList.MARK) on a floor: one under it by more than the tolerance, hidden as any; one
    # over it, a body drawn after it lying behind it by more: the mark writes no depth, so the body shows
    shadows = [(extra(10), square(600, 450, 250, [500] * 4)), (extra(11), square(620, 470, 60, [520] * 4), True),
               (extra(12), square(720, 470, 60, [490] * 4), True), (extra(13), square(700, 460, 100, [505] * 4))]
    ok = True
    for card in (False, True):
        with tempfile.TemporaryDirectory() as d:
            open(os.path.join(d, 'order-test.bin'), 'wb').write(scene(near_first + crossing + right + marks + shadows))
            report = analyse(d, names, card=card)
        pairs = report[0]['pairs']
        wholly = [p for p in pairs if not p['crossing']]
        cross = [p for p in pairs if p['crossing']]
        hidden = {h['hidden']: h['pixels'] for h in report[0]['hidden']}
        if card:
            # the card draws each pixel's nearest: no pair left; the far square hidden where the near one is (a
            # 100 square, 50 at half size), the leaning one where it is behind, the sunk marks wholly, nothing else
            good = (not pairs and abs(hidden.get('far', 0) - 2500) <= 150 and hidden.get('lean', 0) > 500
                    and abs(hidden.get('sunk', 0) - 900) <= 70 and abs(hidden.get('sunk shadow', 0) - 900) <= 70
                    and set(hidden) == {'far', 'lean', 'sunk', 'sunk shadow'})
        else:
            # the far square over the near one and the sunk marks over their surfaces, wholly in front; the two
            # leaning squares crossing; the right order, the mark within the tolerance and the body over the
            # mark that writes no depth not listed
            good = ({(p['over_index'], p['covered_index']) for p in wholly} == {(1, 0), (8, 6), (10, 9)}
                    and len(cross) == 1 and {cross[0]['over_index'], cross[0]['covered_index']} == {2, 3}
                    and len(pairs) == 4 and not hidden)
        ok &= good
        print(f'self test ({"card" if card else "software"}): {"ok" if good else "FAILED"} ({len(wholly)} wholly '
              f'in front, {len(cross)} crossing; '
              + '; '.join(f"{p['over_index']} over {p['covered_index']} {p['pixels']} px "
                          + ('crossing' if p['crossing'] else 'in front') for p in pairs)
              + (('; hidden: ' + ', '.join(f'{k} {v} px' for k, v in hidden.items())) if hidden else '') + ')')
    # the card's depth flags as the corners' depths say, then with one wrong (the mark's)
    shapes = near_first + crossing + right + marks + shadows
    def flags_of(raw):
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, 'order-test.bin')
            open(path, 'wb').write(raw)
            data, depths, flags = read(path)
        return flag_check(polygons(data, depths), flags)

    right_flags = flags_of(scene(shapes, flip=-1))
    wrong_flags = flags_of(scene(shapes, flip=11))
    good = right_flags[:2] == (len(shapes), 0) and wrong_flags[:2] == (len(shapes), 1)
    ok &= good
    print(f'self test (depth flags): {"ok" if good else "FAILED"} (as they should be: {right_flags[1]} of '
          f'{right_flags[0]} differ; one wrong: {wrong_flags[1]} of {wrong_flags[0]})')
    found = mirrored()
    if found is None:
        print('self test (numbers from the game): left out, its sources are not beside this script')
    else:
        wrong = [f'{name} {here:g} here, {"none" if there is None else f"{there:g}"} there'
                 for name, here, there in found if there is None or abs(here - there) > 1e-9]
        ok &= not wrong
        print(f'self test (numbers from the game): {"FAILED" if wrong else "ok"} ({len(found) - len(wrong)} of '
              f'{len(found)} as the sources have them' + ('; ' + '; '.join(wrong) if wrong else '') + ')')
    return ok


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('dir', nargs='?')
    ap.add_argument('--top', type=int, default=12)
    ap.add_argument('--json')
    ap.add_argument('--pictures', help='a folder for each scene with a pair, the wrongly covered pixels marked')
    ap.add_argument('--only', help='mark only the pairs of groups holding this in the pictures')
    ap.add_argument('--scenes', nargs='*', help='only the scenes whose names hold one of these')
    ap.add_argument('--self-test', action='store_true')
    ap.add_argument('--software', action='store_true',
                    help='the game\'s order alone, as the software renderer draws it (no depth test)')
    args = ap.parse_args()
    if args.self_test:
        sys.exit(0 if self_test() else 1)
    if not args.dir:
        ap.error('the probe\'s folder is needed')
    names = {}
    fp = os.path.join(args.dir, 'features.txt')
    if os.path.exists(fp):
        for line in open(fp):
            k, v = line.split()
            names[int(k)] = v
    card = not args.software
    report = analyse(args.dir, names, args.pictures, args.only, args.scenes, card)
    groups = summary(report)
    scenes = len(report)
    wholly = sum(g['in front'] for g in groups.values())
    print(f'== draw order ({"the card, with its depth test" if card else "the game\'s order alone"}): {scenes} '
          f'scenes, {wholly} pairs drawn over what lies wholly in front of them, '
          f'{sum(g["crossing"] for g in groups.values())} crossing')
    for name, g in sorted(groups.items(), key=lambda kv: -kv[1]['in front px'])[:args.top]:
        line = (f'  {name}: {g["in front"]} in front ({g["in front px"]} px), '
                f'{g["crossing"]} crossing ({g["crossing px"]} px), in {len(g["scenes"])} scenes')
        if g['worst']:
            s, p = g['worst']
            line += (f'; worst {s}: {p["pixels"]} px at {p["at"]}, depth {p["over_depth"]} over '
                     f'{p["covered_depth"]}')
        print(line)
    hidden = summary_hidden(report)
    if card:
        print(f'== the depth test hides {sum(g["pixels"] for g in hidden.values())} px the game\'s order showed')
        for name, g in sorted(hidden.items(), key=lambda kv: -kv[1]['pixels'])[:args.top]:
            print(f'  {name}: {g["pixels"]} px in {len(g["scenes"])} scenes; most in {g["worst"][0]}: '
                  f'{g["worst"][1]} px')
    checks = [(r['scene'], r['flags']) for r in report if r['flags'] is not None]
    flags_differ = sum(f[1] for _, f in checks)
    if checks:
        line = (f'== the card\'s depth flags: {sum(f[0] for _, f in checks)} polygons in {len(checks)} scenes, '
                f'{flags_differ} not as their corners\' depths say')
        bad = [(name, f[2]) for name, f in checks if f[1]]
        if bad:
            line += f'; first in {bad[0][0]}: corners at {bad[0][1][0]}, wanted {bad[0][1][1]}, the card {bad[0][1][2]}'
        print(line)
    else:
        print('== the card\'s depth flags: not in this probe (written before them)')
    if args.json:
        for g in list(groups.values()) + list(hidden.values()):
            g['scenes'] = sorted(g['scenes'])
        json.dump({'scenes': report, 'groups': groups, 'hidden': hidden},
                  open(args.json, 'w'), indent=1, default=str)
    sys.exit(1 if wholly or flags_differ else 0)


if __name__ == '__main__':
    main()

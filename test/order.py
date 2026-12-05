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

Usage: order.py <dir> [--top 12] [--json out.json] [--pictures <dir> [--only <group>]] [--scenes <name>...]
       order.py --self-test
Exit code 1 when a pair lying wholly in front is left (the picture spec's
"Nothing is drawn over what is in front of it").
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
TAG, PANE = 8, 10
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
    """The scene list (int32 array) and each polygon's corner depths by where its exact x corners start."""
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
    return data, depths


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
    """The filled polygons in the order drawn: (tag, xy (n,2) in the picture, z (n,) or None, rgb)."""
    out = []
    i = 0
    tag = None
    color = 0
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
            else:
                xy = np.stack([np.asarray(d[i + 2:i + 2 + n], dtype=np.float64),
                               np.asarray(d[i + 2 + n:i + 2 + 2 * n], dtype=np.float64)], axis=1)
                z = None
                i += 2 + 2 * n
            if pane_at is not None:
                xy = xy + pane_at
            if op in (FILL, FILL_X):
                out.append((tag, xy, z, color))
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


def analyse_scene(path, names, only=None):
    """One scene: the pairs drawn in the wrong order, and the pictures' buffers (marking only the pairs of groups
    holding {@code only}, when given)."""
    data, depths = read(path)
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
    for k, (tag, xy, z, rgb) in enumerate(polys):
        m = mask(xy)
        if m is None:
            continue
        x0, y0, mm = m
        sl = (slice(y0, y0 + mm.shape[0]), slice(x0, x0 + mm.shape[1]))
        colour[sl][mm] = ((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255)
        top[sl][mm] = k
        if z is None or len(z) != len(xy) or np.isnan(z).any() or (z < NEAR_Z).any():
            continue  # no depth (a sky or ground band, a corner kept as drawn) or reaching the eye
        coef = plane(xy, z)
        planes[k] = coef
        masks[k] = m
        ys, xs = np.nonzero(mm)
        px = (xs + x0 + 0.5) / SCALE
        py = (ys + y0 + 0.5) / SCALE
        wv = coef[0] * px + coef[1] * py + coef[2]
        cur = near_w[ys + y0, xs + x0]
        nearer = wv > cur
        near_w[ys[nearer] + y0, xs[nearer] + x0] = wv[nearer]
        near[ys[nearer] + y0, xs[nearer] + x0] = k
    # where the game's top polygon is not the nearest, and is farther than it by more than the tolerance
    ys, xs = np.nonzero((top != near) & (near >= 0) & (top >= 0))
    pairs = defaultdict(int)
    for y, x in zip(ys, xs):
        a, b = int(top[y, x]), int(near[y, x])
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
            sel = (top == a) & (near == b)
            wrong[sel] = 1 if crossing else 2
    return found, colour, wrong, len(polys)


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
    """The scene as the game drew it, every wrongly covered pixel marked: magenta where the polygon on top lies
    wholly behind the one it covers, yellow where the two cross."""
    img = colour.copy()
    img[wrong == 2] = (255, 0, 255)
    img[wrong == 1] = (255, 220, 0)
    Image.fromarray(img).resize((W, H), Image.NEAREST).save(path)


def analyse(folder, names, pictures=None, only=None, scenes=None):
    paths = sorted(glob.glob(os.path.join(folder, 'order-*.bin')))
    if scenes:
        paths = [p for p in paths if any(s in os.path.basename(p) for s in scenes)]
    report = []
    for path in paths:
        found, colour, wrong, count = analyse_scene(path, names, only)
        name = re.sub(r'^order-|\.bin$', '', os.path.basename(path))
        report.append({'scene': name, 'polygons': count, 'pairs': found})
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


def self_test():
    """Three pairs of squares, in made-up scenes written as the probe writes them: one nearer square drawn first
    and a farther one over it (an order bug, wholly in front), two squares crossing each other in depth drawn in
    either order (crossing), and a farther square drawn first (right). Found as such, and nothing else."""
    def square(x, y, side, z):  # z per corner: top left, top right, bottom right, bottom left
        return [x, x + side, x + side, x], [y, y, y + side, y + side], z

    def scene(shapes):
        data = []
        depth_rows = []
        for tag, (xs, ys, zs) in shapes:
            data += [TAG, tag]
            n = len(xs)
            start = len(data) + 2 + 2 * n
            data += [FILL_X, n] + [int(v) for v in xs] + [int(v) for v in ys]
            data += [struct.unpack('>i', struct.pack('>f', float(v)))[0] for v in xs]
            data += [struct.unpack('>i', struct.pack('>f', float(v)))[0] for v in ys]
            depth_rows.append((start, zs))
        raw = struct.pack('>i', len(data)) + struct.pack(f'>{len(data)}i', *data)
        raw += struct.pack('>i', len(depth_rows))
        for start, zs in depth_rows:
            raw += struct.pack('>ii', start, len(zs)) + struct.pack(f'>{len(zs)}f', *zs)
        return raw

    near_first = [(1000, square(100, 100, 200, [300] * 4)), (2000, square(200, 200, 200, [600] * 4))]
    # the second square leans: nearer than the first on its left, farther on its right
    crossing = [(3000, square(600, 100, 200, [500] * 4)), (4000, square(650, 150, 200, [300, 900, 900, 300]))]
    right = [(5000, square(900, 300, 200, [800] * 4)), (6000, square(950, 350, 200, [400] * 4))]
    with tempfile.TemporaryDirectory() as d:
        open(os.path.join(d, 'order-test.bin'), 'wb').write(scene(near_first + crossing + right))
        report = analyse(d, {})
    pairs = report[0]['pairs']
    wholly = [p for p in pairs if not p['crossing']]
    cross = [p for p in pairs if p['crossing']]
    ok = (len(wholly) == 1 and wholly[0]['over_index'] == 1 and wholly[0]['covered_index'] == 0
          and len(cross) == 1 and {cross[0]['over_index'], cross[0]['covered_index']} == {2, 3} and len(pairs) == 2)
    print(f'self test: {"ok" if ok else "FAILED"} ({len(wholly)} wholly in front, {len(cross)} crossing; '
          + '; '.join(f"{p['over_index']} over {p['covered_index']} {p['pixels']} px "
                      + ('crossing' if p['crossing'] else 'in front') for p in pairs) + ')')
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
    report = analyse(args.dir, names, args.pictures, args.only, args.scenes)
    groups = summary(report)
    scenes = len(report)
    wholly = sum(g['in front'] for g in groups.values())
    print(f'== draw order: {scenes} scenes, {wholly} pairs drawn over what lies wholly in front of them, '
          f'{sum(g["crossing"] for g in groups.values())} crossing')
    for name, g in sorted(groups.items(), key=lambda kv: -kv[1]['in front px'])[:args.top]:
        line = (f'  {name}: {g["in front"]} in front ({g["in front px"]} px), '
                f'{g["crossing"]} crossing ({g["crossing px"]} px), in {len(g["scenes"])} scenes')
        if g['worst']:
            s, p = g['worst']
            line += (f'; worst {s}: {p["pixels"]} px at {p["at"]}, depth {p["over_depth"]} over '
                     f'{p["covered_depth"]}')
        print(line)
    if args.json:
        for g in groups.values():
            g['scenes'] = sorted(g['scenes'])
        json.dump({'scenes': report, 'groups': groups},
                  open(args.json, 'w'), indent=1, default=str)
    sys.exit(1 if wholly else 0)


if __name__ == '__main__':
    main()

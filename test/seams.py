"""Motion across the ticks, as the player sees it (-Dnfm.motiontest.seams).

The race moves 19 times a second and every frame between two ticks is
placed from them, so what moves on screen is a chain of short moves, one a
tick. Within a tick the existing motion test (motion.py) finds rounding;
this script looks at where one tick's move hands over to the next, which is
where most temporal faults show:

  jump     a polygon is not where the last tick left it (gap at the seam)
  pop      a polygon appears or vanishes from one tick to the next
  judder   a polygon's speed or direction changes sharply at every tick
  breathe  a polygon shrinks and swells again within each tick (a turning
           thing whose corners move straight from one tick's pose to the next)

Each recorded tick has SEAM_STEPS + 1 scenes (t = 0 .. 1 between the last two
ticks); t = 1 of one tick and t = 0 of the next are the same moment. Both the
scene drawn the whole way (seam-*.bin, the software picture) and the kept one
the card places for every frame (seamkept-*.bin, the usual picture) are read.

Usage: seams.py <dir> [--kept-only] [--top 12] [--json out.json]
       seams.py --self-test   (split-screen panes are kept apart)
"""
import argparse
import glob
import json
import os
import re
import struct
import sys
from collections import defaultdict

import numpy as np
from scipy.spatial import cKDTree

FILL, DRAW, FILL_RECT, FILL_X, DRAW_X = 2, 3, 4, 6, 7
TAG, PANE = 8, 10
UNTAGGED = 2**31 - 1
ITEMS = -(2**30)
W, H = 1280, 720


def read(path):
    raw = open(path, 'rb').read()
    lists = []
    at = 0
    while at < len(raw):
        (n,) = struct.unpack_from('>i', raw, at)
        at += 4
        lists.append(np.frombuffer(raw, dtype='>i4', count=n, offset=at))
        at += 4 * n
    return lists


CARS = {}  # a car polygon's tag (pass 0) -> (car, its polygon, 'wheel' or 'body'), from cars.txt
PANES = {}  # split screen: a pane's ordinal in each scene -> (x, y, width, height) of the picture it is drawn in


def owner(tag, names):
    """What drew a polygon: ('extra', name, item), ('car', car, polygon, part), ('model', tag), ('ground', id)
    or ('untagged',)."""
    if tag is None or tag == UNTAGGED:
        return ('untagged',)
    if tag < ITEMS:
        v = tag + 2**31
        return ('extra', names.get(v >> 22, str(v >> 22)), v & 0x3fffff)
    if tag < 0:
        return ('ground', -1 - tag)
    car = CARS.get(tag & ~3)
    if car is not None:
        return ('car', car[0], car[1], car[2] if tag & 3 == 0 else 'shadow')
    return ('model', tag)


def group_of(own):
    if own[0] == 'extra':
        return own[1]
    if own[0] == 'car':
        return 'car ' + own[3]
    return 'stage model' if own[0] == 'model' else own[0]


def parse(data):
    """The polygons of one scene: list of (key, owner tag, fill, xy (n,2) float array, cover, rgb). The key is
    (tag, fill, corners, pane, how many such before): a split-screen pane's polygons (after its PANE, -1 with no
    panes) are placed in the picture where the pane is (PANES), so the two players' views never mix."""
    out = []
    i = 0
    tag = None
    pane = -1
    at = (0.0, 0.0)
    cover = 255
    color = 0
    seen = defaultdict(int)
    d = data
    size = len(d)
    while i < size:
        op = int(d[i])
        if op == TAG:
            tag = int(d[i + 1])
            i += 2
        elif op == 1:
            color = int(d[i + 1]) & 0xffffff
            i += 2
        elif op == 5 or op == 9 or op == 12:  # antialias, glow, mark: no corners
            i += 2
        elif op == 11:
            cover = int(d[i + 1])
            i += 2
        elif op == FILL_RECT:
            i += 5
        elif op == PANE:
            pane += 1
            PANES[pane] = tuple(int(v) for v in d[i + 1:i + 5])
            at = (float(d[i + 1]), float(d[i + 2]))
            i += 5
        elif op in (FILL, DRAW, FILL_X, DRAW_X):
            n = int(d[i + 1])
            if op in (FILL_X, DRAW_X):
                bits = np.asarray(d[i + 2 + 2 * n:i + 2 + 4 * n], dtype=np.uint32)
                f = bits.view(np.float32).astype(np.float64)
                xy = np.stack([f[:n], f[n:]], axis=1)
                i += 2 + 4 * n
            else:
                xy = np.stack([np.asarray(d[i + 2:i + 2 + n], dtype=np.float64),
                               np.asarray(d[i + 2 + n:i + 2 + 2 * n], dtype=np.float64)], axis=1)
                i += 2 + 2 * n
            if pane >= 0:
                xy = xy + at  # drawn in the pane's own coordinates
            fill = op in (FILL, FILL_X)
            base = (tag, fill, n, pane)
            seen[base] += 1
            out.append((base + (seen[base],), tag, fill, xy, cover, color))
        else:
            raise ValueError(f'op {op} at {i}')
    return out


def area(xy):
    x, y = xy[:, 0], xy[:, 1]
    return 0.5 * abs(np.dot(x, np.roll(y, -1)) - np.dot(y, np.roll(x, -1)))


def pane_of(p):
    """The split-screen pane a polygon of parse() is drawn in, -1 for the whole picture."""
    return p[0][3]


def on_screen(xy, margin=0, pane=-1):
    """Whether a polygon's middle is in the picture, or for a split-screen pane's polygon in its pane (the rest is
    clipped away)."""
    x0, y0, w, h = PANES.get(pane, (0, 0, W, H))
    c = xy.mean(axis=0)
    return x0 - margin <= c[0] <= x0 + w + margin and y0 - margin <= c[1] <= y0 + h + margin


def apart(p, q):
    """How far apart two polygons are: their middles, or their corners where those differ by more than a fifth
    of the polygon's size (a flake facing the eye turns a little with it from tick to tick: no jump)."""
    middle = float(np.hypot(*(p.mean(axis=0) - q.mean(axis=0))))
    corners = float(np.abs(p - q).max())
    size = float(np.ptp(p, axis=0).max())
    return max(middle, corners - 0.2 * size)


NEAR = 30.0  # px: farther than this from anything like it, a polygon is taken as gone and another as new


def match(a_polys, b_polys, near=NEAR):
    """Pairs (ia, ib, distance) of the same owner, kind and corners in the same split-screen pane, nearest first,
    at most {@code near} px apart at any corner; the rest unmatched."""
    groups = defaultdict(lambda: ([], []))
    for i, p in enumerate(a_polys):
        groups[(p[1], p[2], len(p[3]), pane_of(p))][0].append(i)
    for i, p in enumerate(b_polys):
        groups[(p[1], p[2], len(p[3]), pane_of(p))][1].append(i)
    pairs = []
    for (tag, fill, n, pane), (ia, ib) in groups.items():
        if not ia or not ib:
            continue
        if len(ia) == 1 and len(ib) == 1:
            d = apart(a_polys[ia[0]][3], b_polys[ib[0]][3])
            if d <= near:
                pairs.append((ia[0], ib[0], d))
            continue
        ca = np.array([a_polys[i][3].mean(axis=0) for i in ia])
        cb = np.array([b_polys[i][3].mean(axis=0) for i in ib])
        tree = cKDTree(cb)
        k = min(4, len(ib))
        dist, idx = tree.query(ca, k=k)
        if k == 1:
            dist = dist[:, None]
            idx = idx[:, None]
        cand = []
        for r, i in enumerate(ia):
            for c in range(k):
                j = ib[idx[r, c]]
                d = apart(a_polys[i][3], b_polys[j][3])
                if d <= near:
                    cand.append((d, i, j))
        cand.sort()
        used_a, used_b = set(), set()
        for d, i, j in cand:
            if i in used_a or j in used_b:
                continue
            used_a.add(i)
            used_b.add(j)
            pairs.append((i, j, d))
    return pairs


class Stats:
    def __init__(self):
        self.polys = 0
        self.gaps = []          # per matched polygon at a seam: largest corner gap, px
        self.popped = 0         # appeared or vanished at a seam, on screen, bigger than a speck
        self.popped_area = []
        self.specks = 0         # the same for tiny ones (a drop, a flake, a spark)
        self.judder = []        # per tracked polygon at a seam: (speed change / speed) of its corners
        self.turn = []          # per tracked polygon at a seam: direction change, degrees
        self.jumpy = 0          # tracked polygons whose motion changed sharply at a seam
        self.tracked = 0
        self.breathe = []       # per polygon a tick: mid-tick size against its ends
        self.inner_pops = 0     # appeared or vanished between the scenes of one tick
        self.worst = []         # (score, kind, tick, owner, detail)

    def summary(self):
        g = np.array(self.gaps) if self.gaps else np.zeros(1)
        j = np.array(self.judder) if self.judder else np.zeros(1)
        b = np.array(self.breathe) if self.breathe else np.ones(1)
        t = np.array(self.turn) if self.turn else np.zeros(1)
        return {
            'polygons': self.polys,
            'seam gap px p99': round(float(np.percentile(g, 99)), 2),
            'seam gap px max': round(float(g.max()), 1),
            'jumps >1px': int((g > 1).sum()),
            'pops': self.popped,
            'pops tiny': self.specks,
            'tracked across seams': self.tracked,
            'speed change p50': round(float(np.percentile(j, 50)), 3),
            'speed change p95': round(float(np.percentile(j, 95)), 3),
            'turn deg p95': round(float(np.percentile(t, 95)), 1),
            'jerky at seams': self.jumpy,
            'breathe p1 (mid/ends)': round(float(np.percentile(b, 1)), 3),
            'breathing >3%': int((b < 0.97).sum()),
            'pops within a tick': self.inner_pops,
        }


def links(scenes, by_index):
    """nxt[s][i]: polygon i of scene s in scene s + 1 (-1: gone). In a kept scene the polygons are the same list
    placed again, so by place; drawn the whole way they are matched by where they are."""
    nxt = []
    for s in range(len(scenes) - 1):
        if by_index and len(scenes[s]) == len(scenes[s + 1]):
            nxt.append(list(range(len(scenes[s]))))
        else:
            m = [-1] * len(scenes[s])
            for i, j, _ in match(scenes[s], scenes[s + 1]):
                m[i] = j
            nxt.append(m)
    return nxt


def analyse(d, kind, names, top):
    files = sorted(glob.glob(os.path.join(d, f'{kind}-*.bin')), key=lambda p: int(re.findall(r'(\d+)\.bin', p)[0]))
    ticks = [int(re.findall(r'(\d+)\.bin', p)[0]) for p in files]
    by_index = kind == 'seamkept'
    stats = defaultdict(Stats)
    prev = None
    prev_tick = None
    for path, tick in zip(files, ticks):
        scenes = [parse(l) for l in read(path)]
        steps = len(scenes) - 1
        nxt = links(scenes, by_index)
        for p in scenes[0]:
            stats[group_of(owner(p[1], names))].polys += 1
        # each polygon of the first scene through the tick
        for i, p in enumerate(scenes[0]):
            chain = [i]
            for s in range(steps):
                j = nxt[s][chain[-1]]
                if j < 0:
                    break
                chain.append(j)
            own = owner(p[1], names)
            st = stats[group_of(own)]
            if len(chain) <= steps:
                q = scenes[len(chain) - 1][chain[-1]][3]
                if on_screen(q, pane=pane_of(p)) and area(q) > 30:
                    st.inner_pops += 1
                continue
            a0, am, a1 = p[3], scenes[steps // 2][chain[steps // 2]][3], scenes[steps][chain[steps]][3]
            if not (on_screen(a0, pane=pane_of(p)) and on_screen(a1, pane=pane_of(p))):
                continue
            s0, s1, sm = area(a0) ** 0.5, area(a1) ** 0.5, area(am) ** 0.5
            if min(s0, s1) < 6 or abs(np.log(s1 / s0)) > 0.05:
                continue  # too small to judge, or growing or shrinking by coming nearer or going away
            r = sm / ((s0 + s1) / 2)
            st.breathe.append(r)
            if r < 0.97:
                st.worst.append((1 - r, 'breathe', tick, own, f'{(1 - r) * 100:.0f}% smaller mid-tick, {s0:.0f} px across'))
        if prev is not None and prev_tick == tick - 1:
            pscenes, pnxt = prev
            back = [-1] * len(pscenes[-1])  # the last scene of the tick before, back one step
            for i, j in enumerate(pnxt[-1]):
                if j >= 0:
                    back[j] = i
            a = pscenes[-1]   # t = 1 of the tick before
            b = scenes[0]     # t = 0 of this one: the same moment
            # first what is where it was left; then, of what is left, what lies near something like it: moved, if
            # nothing of the same owner stayed put in its pane, else one shown in place of another (a box's faces
            # turning)
            pairs = match(a, b, near=1.0)
            ia = [i for i in range(len(a)) if i not in {p[0] for p in pairs}]
            ib = [j for j in range(len(b)) if j not in {p[1] for p in pairs}]
            stayed = {(a[i][1], pane_of(a[i])) for i, _, _ in pairs}
            moved = [(ia[x], ib[y], dd) for x, y, dd in match([a[i] for i in ia], [b[j] for j in ib])
                     if (a[ia[x]][1], pane_of(a[ia[x]])) not in stayed]
            pairs += moved
            got_a = {i for i, _, _ in pairs}
            got_b = {j for _, j, _ in pairs}
            for i, j, dist in pairs:
                own = owner(a[i][1], names)
                st = stats[group_of(own)]
                if not (on_screen(a[i][3], pane=pane_of(a[i])) or on_screen(b[j][3], pane=pane_of(b[j]))):
                    continue
                st.gaps.append(dist)
                if dist > 1.0:
                    st.worst.append((dist / 2, 'jump', tick, own, f'{dist:.1f} px from where the tick before left it'))
                    continue
                # how it moved just before the seam and just after
                if back[i] < 0 or nxt[0][j] < 0:
                    continue
                v0 = a[i][3] - pscenes[-2][back[i]][3]
                v1 = scenes[1][nxt[0][j]][3] - b[j][3]
                sp0 = np.hypot(v0[:, 0], v0[:, 1])
                sp1 = np.hypot(v1[:, 0], v1[:, 1])
                speed = (sp0 + sp1) / 2
                moving = speed > 0.5  # px a step: about 4 px a tick, 75 px a second
                if not moving.any():
                    continue
                change = np.hypot(*(v1 - v0).T)[moving] / speed[moving]
                cosang = np.clip((v0[moving] * v1[moving]).sum(axis=1)
                                 / np.maximum(sp0[moving] * sp1[moving], 1e-9), -1, 1)
                ang = np.degrees(np.arccos(cosang))
                st.tracked += 1
                c = float(np.median(change))
                st.judder.append(c)
                st.turn.append(float(np.median(ang)))
                if c > 0.3 and float(np.median(speed[moving])) > 1.0:
                    st.jumpy += 1
                    st.worst.append((c, 'judder', tick, own,
                                     f'speed changes {c * 100:.0f}% at the seam, turning {np.median(ang):.0f} deg, '
                                     f'{np.median(speed[moving]) * steps:.0f} px a tick'))
            for side, polys, got in (('vanish', a, got_a), ('appear', b, got_b)):
                for i, p in enumerate(polys):
                    if i in got or not on_screen(p[3], pane=pane_of(p)):
                        continue
                    st = stats[group_of(owner(p[1], names))]
                    ar = area(p[3])
                    if ar > 30:
                        st.popped += 1
                        st.popped_area.append(ar)
                        st.worst.append((min(ar / 400, 3), side, tick, owner(p[1], names),
                                         f'{ar:.0f} px2 {"gone" if side == "vanish" else "new"}'))
                    else:
                        st.specks += 1
        prev = (scenes, nxt)
        prev_tick = tick
    report = {}
    for name, st in sorted(stats.items()):
        s = st.summary()
        st.worst.sort(key=lambda w: -w[0])
        s['worst'] = [f'{w[1]} at tick {w[2]}: {w[3]} {w[4]}' for w in st.worst[:top]]
        report[name] = s
    return ticks, report


def self_test():
    """Two split-screen panes side by side, each showing the same polygon (one owner) moving evenly, each its own
    way. In the left pane it jumps 20 px at the seam; in the right one it moves on evenly, and is in the pane's
    own coordinates just where the left one's was before its jump. Matched only within its own pane, the jump is
    found, once, and nothing else: no pop, no judder, the right one followed across the seam. True if so."""
    import tempfile
    steps, tag, side = 8, 1234, 40

    def scene(tick, k):
        g = (tick - 100) * steps + k  # steps since the first scene; the seam at 8
        out = []
        for x, middle in ((0, 200 + 10 * g + (20 if tick > 100 else 0)), (640, 360 - 10 * g)):
            left = middle - side // 2
            out += [PANE, x, 0, 640, 720, TAG, tag, FILL, 4, left, left + side, left + side, left,
                    340, 340, 340 + side, 340 + side]
        return out

    with tempfile.TemporaryDirectory() as d:
        for kind in ('seam', 'seamkept'):
            for tick in (100, 101):
                with open(os.path.join(d, f'{kind}-{tick}.bin'), 'wb') as f:
                    for k in range(steps + 1):
                        data = scene(tick, k)
                        f.write(struct.pack('>i', len(data)) + struct.pack(f'>{len(data)}i', *data))
        ok = True
        for kind in ('seam', 'seamkept'):
            s = analyse(d, kind, {}, 4)[1]['stage model']
            good = (s['jumps >1px'] == 1 and s['seam gap px max'] == 20 and s['pops'] == 0
                    and s['tracked across seams'] == 1 and s['jerky at seams'] == 0 and s['pops within a tick'] == 0)
            print(f'self test, {kind}: {"ok" if good else "FAILED"} (' + ', '.join(
                f'{k} {s[k]}' for k in ('jumps >1px', 'seam gap px max', 'pops', 'tracked across seams',
                                        'jerky at seams', 'pops within a tick')) + ')')
            ok = ok and good
        return ok


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('dir', nargs='?')
    ap.add_argument('--kept-only', action='store_true')
    ap.add_argument('--top', type=int, default=8)
    ap.add_argument('--json')
    ap.add_argument('--self-test', action='store_true',
                    help='two split-screen panes with the same polygon moving each its own way')
    args = ap.parse_args()
    if args.self_test:
        sys.exit(0 if self_test() else 1)
    if not args.dir:
        ap.error('the recording\'s folder is needed')
    names = {}
    fp = os.path.join(args.dir, 'features.txt')
    if os.path.exists(fp):
        for line in open(fp):
            k, v = line.split()
            names[int(k)] = v
    fp = os.path.join(args.dir, 'cars.txt')
    if os.path.exists(fp):
        for line in open(fp):
            tag, car, poly, part = line.split()
            CARS[int(tag)] = (int(car), int(poly), part)
    out = {}
    for kind in (['seamkept'] if args.kept_only else ['seamkept', 'seam']):
        ticks, report = analyse(args.dir, kind, names, args.top)
        if not ticks:
            continue
        label = 'kept scene (the card)' if kind == 'seamkept' else 'drawn the whole way (software)'
        print(f'== {label}: ticks {ticks[0]}-{ticks[-1]}')
        for name, s in report.items():
            worst = s.pop('worst')
            print(f'  {name}: ' + ', '.join(f'{k} {v}' for k, v in s.items()))
            for w in worst:
                print(f'      {w}')
            s['worst'] = worst
        out[kind] = report
    if args.json:
        json.dump(out, open(args.json, 'w'), indent=1, default=str)


if __name__ == '__main__':
    main()

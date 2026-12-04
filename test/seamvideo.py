"""A video of a seam recording (-Dnfm.motiontest.seams), as the card places it.

Draws every scene of seamkept-*.bin in the game's order (back to front, as
the game has no depth buffer), with each polygon's colour and cover, into
frames at the SEAM_STEPS points of each tick, and joins them with ffmpeg.
The scenes come at steps x 19 a second, so the video plays the race slowed
down by that over 60 unless --fps says otherwise. --mark draws the outline of
what drew a polygon in red (an extra's name, 'car wheel', 'car shadow',
'ground', 'stage model'), so a fault test/seams.py names can be watched;
--crop x,y,w,h and --scale zoom in. In split screen each pane is drawn
where it is in the picture, clipped to it.

Usage: seamvideo.py <dir> <out.mp4> [--ticks 300-340] [--mark physx] [--crop 500,250,300,200 --scale 3]
"""
import argparse
import glob
import os
import re
import subprocess
import tempfile

from PIL import Image, ImageDraw

import seams


def draw_polygons(img, polygons, names, mark, ox, oy, scale):
    """{@code polygons} into {@code img} in the game's order, {@code (ox, oy)} of the picture at its top left."""
    d = ImageDraw.Draw(img, 'RGBA')
    marked = []
    for key, tag, fill, xy, cover, rgb in polygons:
        pts = [((x - ox) * scale, (y - oy) * scale) for x, y in xy]
        c = ((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, max(0, min(255, cover)))
        if fill:
            d.polygon(pts, fill=c)
        else:
            d.line(pts + pts[:1], fill=c, width=max(1, int(scale)))
        if mark and seams.group_of(seams.owner(tag, names)) in mark:
            marked.append(pts)
    for pts in marked:
        d.line(pts + pts[:1], fill=(255, 40, 40, 255), width=max(1, int(scale)))


def draw(scene, names, mark, size, crop, scale):
    img = Image.new('RGB', size, (0, 0, 0))
    ox, oy = (crop[0], crop[1]) if crop else (0, 0)
    # split screen: each pane drawn by itself, clipped to it, where it is in the picture
    panes = {}
    for p in scene:
        panes.setdefault(seams.pane_of(p), []).append(p)
    for pane, polygons in panes.items():
        if pane < 0:
            draw_polygons(img, polygons, names, mark, ox, oy, scale)
            continue
        x, y, w, h = seams.PANES[pane]
        part = Image.new('RGB', (max(1, round(w * scale)), max(1, round(h * scale))), (0, 0, 0))
        draw_polygons(part, polygons, names, mark, x, y, scale)
        img.paste(part, (round((x - ox) * scale), round((y - oy) * scale)))
    return img


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('dir')
    ap.add_argument('out')
    ap.add_argument('--ticks')
    ap.add_argument('--mark', default='')
    ap.add_argument('--crop')
    ap.add_argument('--scale', type=float, default=1.0)
    ap.add_argument('--fps', type=int, default=60)
    ap.add_argument('--kind', default='seamkept')
    args = ap.parse_args()
    names = {}
    fp = os.path.join(args.dir, 'features.txt')
    if os.path.exists(fp):
        names = {int(l.split()[0]): l.split()[1] for l in open(fp)}
    fp = os.path.join(args.dir, 'cars.txt')
    if os.path.exists(fp):
        for line in open(fp):
            tag, car, poly, part = line.split()
            seams.CARS[int(tag)] = (int(car), int(poly), part)
    files = sorted(glob.glob(os.path.join(args.dir, f'{args.kind}-*.bin')),
                   key=lambda p: int(re.findall(r'(\d+)\.bin', p)[0]))
    if args.ticks:
        lo, hi = (int(v) for v in args.ticks.split('-'))
        files = [f for f in files if lo <= int(re.findall(r'(\d+)\.bin', f)[0]) <= hi]
    crop = [int(v) for v in args.crop.split(',')] if args.crop else None
    if files:
        seams.parse(seams.read(files[0])[0])  # split screen: where the panes are (seams.PANES)
    width = max([x + w for x, y, w, h in seams.PANES.values()], default=seams.W)
    height = max([y + h for x, y, w, h in seams.PANES.values()], default=seams.H)
    size = (int(crop[2] * args.scale), int(crop[3] * args.scale)) if crop else (int(width * args.scale),
                                                                              int(height * args.scale))
    mark = set(m.strip() for m in args.mark.split(',') if m.strip())
    with tempfile.TemporaryDirectory() as tmp:
        n = 0
        for path in files:
            tick = int(re.findall(r'(\d+)\.bin', path)[0])
            scenes = [seams.parse(l) for l in seams.read(path)]
            # t = 0 of a tick is t = 1 of the one before: each moment once
            for k, scene in enumerate(scenes[1:] if n else scenes):
                img = draw(scene, names, mark, size, crop, args.scale)
                ImageDraw.Draw(img).text((4, 4), f'tick {tick} +{(k + (1 if n else 0)) / (len(scenes) - 1):.3f}',
                                         fill=(255, 255, 0))
                img.save(os.path.join(tmp, f'f{n:05d}.png'))
                n += 1
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-framerate', str(args.fps), '-i',
                        os.path.join(tmp, 'f%05d.png'), '-pix_fmt', 'yuv420p', '-vf',
                        'pad=ceil(iw/2)*2:ceil(ih/2)*2', args.out], check=True)
    print(f'{args.out}: {n} frames')


if __name__ == '__main__':
    main()

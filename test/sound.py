"""Listens to a race's sound for faults (-Dnfm.sound.render=<wav>).

What a person hears as wrong in game sound, measured on the rendered wave:

  clip      samples at full scale (distortion)
  click     a sample that jumps far off the wave around it: a sound started
            or cut off mid-wave, a buffer or loop seam, a gain jumped in one step
  dropout   the sound falls away for a moment and comes back
  zipper    the loudness moves in steps 19 times a second: a volume or pan
            set once a race tick and not eased between ticks (counted only
            when the steps keep time with the ticks, not an engine's own beat)
  jump      the loudness leaps by a lot within a fraction of a second
  balance   one side loud while the other is (nearly) silent

Each fault is given with its time in the wave, worst first. With --base, a
second render of the same race (say with the extras off) is measured the same
way, so what a change adds stands out. The render writes a cue sheet beside
the wave (<wav>.cues.txt: each clip started, with its time, car and gain);
each fault is named with the clips that started just before it.

Usage: sound.py <race.wav> [--base other.wav] [--top 10] [--json out.json]
"""
import argparse
import json
import os
import wave

import numpy as np
from scipy import signal

TICK_HZ = 19.0


def load(path):
    w = wave.open(path)
    n, ch, rate = w.getnframes(), w.getnchannels(), w.getframerate()
    raw = np.frombuffer(w.readframes(n), dtype='<i2').astype(np.float64) / 32768.0
    return raw.reshape(-1, ch), rate


def read_cues(path):
    """The render's cue sheet: (seconds, clip, car, gain) for each clip started, or [] if there is none."""
    cues = []
    if os.path.exists(path + '.cues.txt'):
        for line in open(path + '.cues.txt'):
            t, name, car, gain, _ = line.split()
            cues.append((float(t), name, int(car), float(gain)))
    return cues


def started(cues, t, before, after=0.02):
    """The clips started from `before` seconds ahead of t to just after it, as 'clip@car' (car -1: a place)."""
    out = []
    for c in cues:
        if t - before <= c[0] <= t + after:
            name = f'{c[1]}@{c[2]}' if c[2] >= 0 else c[1]
            if name not in out:
                out.append(name)
    return out


def k_weight(x, rate):
    """The loudness filter of ITU-R BS.1770 (a shelf and a high pass), for loudness in LUFS."""
    f0, g, q = 1681.974450955533, 3.999843853973347, 0.7071752369554196
    k = np.tan(np.pi * f0 / rate)
    vh = 10 ** (g / 20)
    vb = vh ** 0.4996667741545416
    a0 = 1 + k / q + k * k
    b1 = [(vh + vb * k / q + k * k) / a0, 2 * (k * k - vh) / a0, (vh - vb * k / q + k * k) / a0]
    a1 = [1, 2 * (k * k - 1) / a0, (1 - k / q + k * k) / a0]
    f0, q = 38.13547087602444, 0.5003270373238773
    k = np.tan(np.pi * f0 / rate)
    b2 = [1, -2, 1]
    a2 = [1, 2 * (k * k - 1) / (1 + k / q + k * k), (1 - k / q + k * k) / (1 + k / q + k * k)]
    return signal.lfilter(b2, a2, signal.lfilter(b1, a1, x, axis=0), axis=0)


def loudness(x, rate, window=0.4, hop=0.1):
    """Momentary loudness (LUFS) every hop seconds."""
    y = k_weight(x, rate)
    p = (y ** 2).sum(axis=1)
    w, h = int(window * rate), int(hop * rate)
    c = np.concatenate([[0], np.cumsum(p)])
    starts = np.arange(0, len(p) - w, h)
    ms = (c[starts + w] - c[starts]) / w
    return -0.691 + 10 * np.log10(np.maximum(ms, 1e-12)), starts / rate


def clicks(x, rate, top):
    """Samples whose second difference stands far out of the wave around them."""
    events = []
    for ch in range(x.shape[1]):
        v = x[:, ch]
        d2 = np.abs(np.diff(v, 2))
        # the wave's own roughness nearby: a running median of |d2| over 5 ms
        win = int(0.005 * rate) | 1
        hop = win // 2
        blocks = d2[:len(d2) // hop * hop].reshape(-1, hop)
        level = np.median(blocks, axis=1)
        level = np.maximum(np.repeat(np.maximum(level, np.roll(level, 1)), hop), 1e-6)
        level = np.concatenate([level, np.full(len(d2) - len(level), level[-1])])
        ratio = d2 / level
        hits = np.where((ratio > 30) & (d2 > 0.01))[0]
        last = -rate
        for i in hits:
            if i - last < int(0.01 * rate):
                if ratio[i] > events[-1][1] and events[-1][3] == ch:
                    events[-1] = (i / rate, float(ratio[i]), float(d2[i]), ch, kind_of(v, i, rate))
                last = i
                continue
            events.append((i / rate, float(ratio[i]), float(d2[i]), ch, kind_of(v, i, rate)))
            last = i
    # one event per moment across both sides
    events.sort()
    merged = []
    for e in events:
        if merged and e[0] - merged[-1][0] < 0.01:
            if e[1] > merged[-1][1]:
                merged[-1] = e
            continue
        merged.append(e)
    return merged


def kind_of(v, i, rate):
    """Whether a click starts a sound, ends one, or sits in the middle of one."""
    n = int(0.003 * rate)
    before = np.sqrt(np.mean(v[max(0, i - n):i] ** 2) + 1e-12)
    after = np.sqrt(np.mean(v[i + 2:i + 2 + n] ** 2) + 1e-12)
    r = 20 * np.log10(after / before)
    return 'start' if r > 12 else 'cut' if r < -12 else 'mid'


def dropouts(x, rate):
    """The sound falls 30 dB or more for under 0.2 s and comes back within 10 dB of where it was."""
    hop = int(0.002 * rate)
    p = (x[:len(x) // hop * hop] ** 2).sum(axis=1).reshape(-1, hop).mean(axis=1)
    db = 10 * np.log10(p + 1e-12)
    out = []
    i = 10
    while i < len(db) - 100:
        ref = np.median(db[i - 10:i])
        if ref > -50 and db[i] < ref - 30:
            j = i
            while j < len(db) and db[j] < ref - 30 and j - i < 100:
                j += 1
            if j - i < 100 and j < len(db) and db[min(j + 5, len(db) - 1)] > ref - 10:
                out.append((i * hop / rate, (j - i) * hop / rate, float(ref)))
                i = j
                continue
        i += 1
    return out


def zipper(x, rate):
    """For each second heard: how much the loudness changes in 19-a-second steps, against changes at
    other rates (dB), and where in the tick those changes fall (the phase of the 19 Hz part against the
    race's ticks, which start at the top of the render: steps set once a tick fall at the same phase
    every second; an engine's own beat drifts)."""
    hop = int(0.001 * rate)
    p = (x[:len(x) // hop * hop] ** 2).sum(axis=1).reshape(-1, hop).mean(axis=1)
    env = 10 * np.log10(p + 1e-9)
    d = np.diff(env)
    out = []
    per = 1000
    f = np.fft.rfftfreq(per, 0.001)
    win = np.hanning(per)
    for s in range(0, len(d) - per, per):
        seg = d[s:s + per]
        if env[s:s + per].mean() < -50:
            out.append(None)
            continue
        spec = np.abs(np.fft.rfft(seg * win))
        peak = sum(spec[np.argmin(np.abs(f - TICK_HZ * h))] for h in (1, 2, 3))
        around = np.median(spec[(f > 5) & (f < 80)]) * 3
        t = (s + 1 + np.arange(per)) * 0.001  # each step's time in the render: d[k] is env[k + 1] - env[k]
        phase = np.angle(np.sum(seg * win * np.exp(-2j * np.pi * TICK_HZ * t)))
        out.append((20 * np.log10(peak / around), phase))
    return out


def in_step(phases):
    """How closely the 19 Hz parts keep time with the ticks: 1 = always at the same phase, about
    1/sqrt(n) when they fall anywhere."""
    return float(np.abs(np.mean(np.exp(1j * np.array(phases))))) if len(phases) else 0.0


def balance(x, rate):
    if x.shape[1] < 2:
        return []
    hop = int(0.05 * rate)
    n = len(x) // hop * hop
    l = 10 * np.log10((x[:n, 0] ** 2).reshape(-1, hop).mean(axis=1) + 1e-12)
    r = 10 * np.log10((x[:n, 1] ** 2).reshape(-1, hop).mean(axis=1) + 1e-12)
    bad = np.where((np.maximum(l, r) > -40) & (np.abs(l - r) > 25))[0]
    return [(i * hop / rate, float(l[i]), float(r[i])) for i in bad]


def measure(path, top):
    x, rate = load(path)
    cues = read_cues(path)
    out = {'seconds': round(len(x) / rate, 1)}
    peak = np.abs(x).max()
    clipped = np.abs(x) >= 32767 / 32768
    out['peak dBFS'] = round(20 * np.log10(peak + 1e-12), 1)
    out['clipped samples'] = int(clipped.sum())
    if clipped.any():
        runs = np.where(np.diff(np.concatenate([[0], clipped.any(axis=1).astype(int)])) == 1)[0]
        out['clip times'] = [(round(i / rate, 2), *started(cues, i / rate, 0.3)) for i in runs[:top]]
    # the output limiter holds the mix under full scale: how often it has to
    hop = int(0.01 * rate)
    blocks = np.abs(x[:len(x) // hop * hop]).max(axis=1).reshape(-1, hop).max(axis=1)
    out['near full scale (% of 10 ms, within 1 / 3 dB)'] = (round(float((blocks >= 10 ** (-1 / 20)).mean() * 100), 1),
                                                           round(float((blocks >= 10 ** (-3 / 20)).mean() * 100), 1))
    lufs, at = loudness(x, rate)
    gated = lufs[lufs > -70]
    if gated.size:
        rel = 10 * np.log10(np.mean(10 ** (gated / 10))) - 10
        gated = gated[gated > rel]
        out['loudness LUFS'] = round(float(10 * np.log10(np.mean(10 ** (gated / 10)))), 1)
    out['loudest moment LUFS'] = round(float(lufs.max()), 1)
    rises = []
    for i in range(4, len(lufs)):
        r = lufs[i] - lufs[i - 4]
        # from a sound already heard: the first sound after silence (the race's start) is no leap
        if r > 15 and lufs[i] > -30 and lufs[i - 4] > -50:
            rises.append((round(float(at[i]), 2), round(float(r), 1), i))
    leaps = []
    for t, r, i in sorted(rises, key=lambda e: -e[1]):
        if all(abs(t - e[0]) > 0.5 for e in leaps):  # one leap a moment
            leaps.append((t, r, *started(cues, float(at[i]) + 0.4, 0.8)))
    out['loudness leaps (s, LU in 0.4 s, clips started)'] = leaps[:top]
    c = clicks(x, rate, top)
    out['clicks'] = len(c)
    out['clicks by kind'] = {k: sum(1 for e in c if e[4] == k) for k in ('start', 'mid', 'cut')}
    c.sort(key=lambda e: -e[2])
    out['worst clicks (s, x the wave around, jump, side, kind, clips started)'] = [
        (round(e[0], 3), round(e[1]), round(e[2], 3), 'LR'[e[3]], e[4], *started(cues, e[0], 0.03)) for e in c[:top]]
    d = dropouts(x, rate)
    out['dropouts'] = len(d)
    out['dropout times (s, length, level dB)'] = [(round(a, 3), round(b, 3), round(r)) for a, b, r in d[:top]]
    z = [v for v in zipper(x, rate) if v is not None]
    if z:
        db = np.array([v[0] for v in z])
        strong = [v[1] for v in z if v[0] > 6]
        out['zipper: seconds with 19 Hz steps > 6 dB'] = len(strong)
        out['zipper: of seconds heard'] = len(z)
        out['zipper: median dB'] = round(float(np.median(db)), 1)
        # steps set once a tick keep time with the ticks; by chance about 1/sqrt(n)
        out['zipper: in step with the ticks (1 = always)'] = round(in_step(strong), 2)
    b = balance(x, rate)
    out['one-sided moments (50 ms)'] = len(b)
    out['one-sided at (s)'] = [round(e[0], 2) for e in b[:top]]
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('wav')
    ap.add_argument('--base')
    ap.add_argument('--top', type=int, default=8)
    ap.add_argument('--json')
    args = ap.parse_args()
    res = {'wav': measure(args.wav, args.top)}
    if args.base:
        res['base'] = measure(args.base, args.top)
    for name, r in res.items():
        print(f'== {name}: {args.wav if name == "wav" else args.base}')
        for k, v in r.items():
            print(f'  {k}: {v}')
    if args.json:
        json.dump(res, open(args.json, 'w'), indent=1)


if __name__ == '__main__':
    main()

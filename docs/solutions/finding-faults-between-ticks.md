# Finding faults between ticks: look at the seams, listen to the render

*4 Dec 2026, from the owner's report that what moves tends to be broken (stuttering PhysX debris, a reversing fault) while every still picture checked out.*

## The lesson

A still picture cannot show a fault in motion, and a fault in motion hides inside a tick.

Between two ticks everything is moved in straight lines by construction, so a test that samples inside one tick sees smooth motion every time. The faults are at the **seams**: the last moment drawn for tick T and the first drawn for tick T+1 are the same moment of the race, and anything that jumps, swaps, changes speed or changes direction there is what a player sees as a stutter.

## How the seam probe works

`-Dnfm.motiontest.seams=<first>-<last>` (README, options) records, at every tick in the range, the kept scene at 8 points through the tick. Every polygon is tagged with what drew it: an extra's item, a car's plane (body or wheel) or shadow, the ground, a stage model. `test\seams.py` then follows each polygon:

- **Across the seam**: it should not move at all. Measured as a jump, or as a pop when it vanishes or appears.
- **Through the seam**: its speed and direction before and after. A judder is a change in speed, or a turn, at every tick.
- **Inside a tick**: its size. It should not grow and shrink.

## What it takes not to drown in false alarms

- **Match by owner, then by place.** Match exact first (1 px or less), and near (30 px or less) only when nothing of the same owner stayed. Faces of a tumbling piece swap at the seam, and greedy nearest matching turns a face swap into a long jump. Count a swap as a pop.
- **Measure from the middle.** Corners of a shape that changes (a shadow, a dent) move while the shape stays put. Compare middles, and allow corners 20% of the size.
- **Name what drew it before calling it a fault.** A wheel turning, a billboard flake or a rain streak placed anew each tick are by design. The groups (`car wheel`, `physx`, `weather`) say which is which.

## Listening to a render

`-Dnfm.sound.render` mixes a race in step with its ticks, so a fault has an exact time. `test\sound.py` measures what people hear as wrong, but three checks needed a second look before they meant anything:

- **Steps at 19 Hz.** In the base 3D sound, 10-14% of seconds had loudness changes at 19 Hz. Their phase against the ticks was random: an engine's own beat, not a volume set once a tick. The tool now reports how closely the steps keep time with the ticks (`in step`). 1 means set per tick; about 1/sqrt(n) means by chance.
- **Clicks.** A clip that starts with a hard attack (an exhaust pop, a crash) looks like a click. Each render now writes a cue sheet (`<wav>.cues.txt`), and each fault is named with the clips that started just before it. 11 "clicks" the extras added in a stage 1 race turned out to be the rebuilt engine's exhaust pops.
- **Leaps.** The race's first sound after silence is not a leap; only a leap from a sound already heard counts.

## What the first runs found (4 Dec 2026)

**Motion:**
- **PhysX debris.** Faces are chosen once a tick, so a tumbling piece swaps faces in one frame, and paths kink at every tick (turn p95 14-38°).
- **Wheels.** Wheels spin the short way round modulo 45°, so at speed they turn backwards between ticks.
- **Camera shake.** The camera and the player's car shake at 9.5 Hz when slow (stage 10).
- **Camera stops.** The camera stops for a tick in a turn (stage 1, tick 105).
- **Car shadows in snow.** They are drawn in the ground's colour under the snow.

**Sound:**
- **Snow pushes the mix to the limiter.** In the owner's race 1 the mix sits within 3 dB of full scale 16% of the time, against 1.7% with the extras off.
- **Landings are the loudest sound.** Damage and heat's thud and scrape for three cars landing together are the race's loudest moment.
- **Snow thumps never stop.** The thump plays about 5 times a second, because a car at racing speed counts as hitting a drift hard.

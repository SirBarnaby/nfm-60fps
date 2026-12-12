# Design

## What was wrong, measured

The race ticks 19 times a second and every frame between two ticks is placed from a scene kept once a tick (`RetainedScene`): a car's corners are kept in the car's own frame (`CAR` points) and placed by the car's pose at the frame's moment, so a car never jumps at a tick. An extra's polygon given with `Canvas.moving` is kept where it was after the last tick and slid on by a move a tick (`MOVING`). The seam probe (`-Dnfm.motiontest.seams`, `test/seams.py`) measures, for everything drawn, how far it is from where the last tick left it at the moment the next one takes over.

- **Lights and the rain on the cars.** NightLights, RainLight and Reflections worked out the fans, glow, glare, beams, halos, reflections and crowns in the world after each tick and drew them `moving` by the car's mean wheel speed. That speed is not the car's move between two drawn poses (the game clamps the car to the ground, collisions push it), and a turn is not a slide: the beams' far ends swung by the car's turn in one step at every tick (a fan 1,400 long turning 5 degrees a tick moves 120 units at its end). Probe on night stage 10 in the rain: glow 4.3 px, glare 3.7 px, beam haze 20.7 px at every tick, the car 0.0 px. A crown on the roof slid by the car's vertical speed sank into the roof within a tick and came back at the next.
- **Particles.** `Particles` moves a particle by its speed, then changes the speed (drag, gravity) and draws it from where it is by the new speed. Without run-ahead a frame is placed from a tick back, so the particle is drawn at `x - v_new` instead of where it was (`x - v_old`): a jump of the change of speed at every tick, up to 9.7 px for realism's smoke and dust. `Strewn`'s flying pieces the same (2.7 px). With run-ahead it is drawn on from where it is by its new speed, which is right until it bounces or the eddies move it.
- **Clods** turned by moving each corner in a straight line to the next tick's angle: a square turning 0.45 rad a tick shrinks 2.5% mid-tick.

## Lights in the car's frame

`RaceView.toCar` turns a point in the world into the car's own frame (the inverse of `toWorld`, the same roll, pitch and yaw as the game's). NightLights, RainLight and Reflections keep working out everything in the world after the tick (blockers, walls, the ground, the beams' fade), then give each corner to `Canvas.onCar` in the frame of the car as it was after that tick. The kept scene places those corners as the car's own (`CAR`), by the car's pose at every frame's moment, with run-ahead (the tick ahead) and without it, on the card and in software: at a whole tick they are exactly where they were worked out, between ticks they move and turn with the car, and the next tick's take over where they are. Nothing new is placed on the card: `CAR` points are the card's kind 1 already, so no shader changes.

A patch of light on the ground turns with the car's pitch and roll between ticks as well as its heading; the change between two ticks is small (a degree of pitch moves the far end of a fan 24 units) and each tick lays the patches on the ground again. The rain's lit drops stay where they fall in the world (they are rain, not part of the car); which are lit is still decided once a tick.

`CheckCanvas` turns polygons drawn on a car back into the world for a check that gives it the race (`CheckCanvas.race`), so the checks that measure the lights where they lie keep working.

## The crowns' order

A crown is queued per splash site with `DrawQueue.within(car, face, ...)`: drawn among the car's own polygons right after the face it lies on, by its distance from the eye, so the car's nearer parts cover it in the game's order (software without the depth test) as the depth test does on the card. Crowns are drawn half a unit off their face, inside the depth test's allowance, as the face's own marks are.

## Particles without seams

Each particle keeps where it was drawn a tick ago (`lastX/Y/Z`), its size and turn then. Without run-ahead (`DrawQueue.ahead()` false: the frames run from the tick before to the last tick) it is drawn from there to where it is: the move given is the move it made. With run-ahead (the frames run from the last tick to the tick ahead) it is drawn from where it is to where its next tick puts it: its speed, held above its floor (where the next tick bounces it), and the smoke the eddies carry from where it was to where it is, a tick late like PhysX's pieces (`PhysxFeature.behind`) and as smooth. A particle born this tick was where it is less its first move. A clod is drawn turning (`Canvas.turning`) about its middle, so it keeps its size between ticks. `Strewn`'s flying pieces keep their last place too and are drawn the same way.

## Shapes

- **Particles' clods and grit**: 3 corners (60%), 4 (25%) or 5 (15%), from the slot's hash, each corner at its own angle (spread ±0.35 of an even share) and distance (0.6 to 1.15 of the size), a shard, not a regular shape. A clod that stays is handed to `Strewn` with its corner count.
- **Strewn's flying chips** take the same irregular outline from their index; lying chips keep their regular outline of 3 to 6 corners (flat on the ground they read as chips), with 3 corners for the clods' triangles.
- **PhysX's pieces**: PhysX cooks three convex shapes once (`PxTopLevelFunctions.CreateConvexMesh`): a wedge (a triangular prism), a shard (an irregular pentahedron) and a plate (a thin triangular prism, for panels knocked off a car). Each piece is one of them scaled to its size (`PxMeshScale`), so it collides, rolls and lies on its own faces. Drawing uses the same corners and faces (each face's outward side from its corners), faces turned to the eye at either end of the tick, as the boxes were. Where cooking fails (no cooking in the library), pieces stay boxes. A piece at rest handed to `Strewn` lies as a block as before.

## Tyre grit

`SkidmarksFeature` throws from each wheel on the ground: spinning (the wheel's roll faster than the ground under it, `slipLong`) or sliding (`slipSide`), on loose ground grit and small stones in the ground's colour, darker and lighter, back from the tyre and up (a third of the wheel's speed back, 3 to 9 up), on tarmac rubber crumbs from a sliding tyre only. Grit is a small irregular particle that falls, bounces once and stays (`Particles.keep`, handed to `Strewn` where it lands). Its random numbers come from a dice of its own ("skidmarks grit"), so the litter and the clods fall as before. At most 6 a wheel a tick, fewer by the "throwing" level the extra already has.

## Lamps

`CarState` counts hard hits on each end. A hit at or above `HARD` (90) on an end (not across) cracks its lamps; the second such hit, or one at or above `HEAVY` (170), breaks them. A repair hoop clears both.

## 250+ fps, no stutter, the card draws it

Drawing on a car costs what drawing moving costs (one point a corner, placed by the card). Triangles have one corner fewer than the squares. Convex pieces cost PhysX a little more than boxes; there are at most 160. Grit is at most 6 particles a wheel a tick in pools that exist already. Speed is not measured this round (owner, 2026-12-04).

## Races stay the original

Everything here is a look: it reads the race's copy and draws (realism, night, weather, PhysX, skidmarks are look extras). `verify-races` 20 matched, rollback 50 and the looks run in the cloud and on the PC.

## The seam probe with run-ahead

`-Dnfm.motiontest.seams.ahead=true` plays the tick ahead before each probed tick, as the game does (with the controls of the tick just played: a verify run has no live keys), and probes the frames between the last tick and the tick ahead, the kept scene recorded as for a run-ahead frame. Where the recording's keys change at the next tick the tick ahead misses and the cars themselves jump: the lights are measured against the car under them.

# Design

## Context

The snow is drawn each tick through `Canvas` into the kept scene, which the card (two-pass depth test) and software (`SoftDepth`) place for every frame. The bed (`SnowField`) is a field of facets regenerated round the eye each tick: band 0 (150 x 75 units, corners jittered 0.15) out to 3800 units, then bands of bigger facets out to where the stage is drawn; each corner's height is `top(x, z, deep)` (ridges within the bed's depth, 14 to 24 units), packed to the bed's level on roads. `SnowRoads` lays the road's ruts at the bed's level and draws banks along the roads' free edges. `SnowPress` keeps pressed-snow tiles (6-unit cells) cut out of the bed where wheels and bodies pressed. `SnowBed` adds separate ridge drifts and spindrift streamers. Concept B (Blender mock-up, `/tmp/concepts/gen.py` in the round's notes) is the target.

## Goals / Non-Goals

Goals: the concept's look as closely as the game draws it (chunky irregular facets, sharp tall drifts, the road low between chunky windrows, a lee drift, a body mould, shards); the quality setting; no new per-frame garbage. Non-goals: anything that changes a race (cars drive on the ground as before), a new renderer path, Gouraud shading (the concept is flat-shaded).

## Decisions

1. **Grid.** Band 0's facets 90 along x 60 across (from 150 x 75), corners jittered 0.3 of a facet (from 0.15), the diagonal of each square picked at random as now: chunky and irregular like the concept's 25-60-unit triangles near the car. Band 0 reaches 3000 units (from 3800) so the facet count rises about 1.5 times, not 2.1.
2. **Heights.** `top()` in units of the bed's depth `d` (24 at the cap): a base of 0.8 d; ridges `DRIFT_GAP` = 11 facets (660 units, the concept's 11 m) apart, each rising as `(p/0.8)^1.6` over 80% of the gap and falling as `1-((p-0.8)/0.2)^0.7` (sharp crest, steep lee), 1.7 d high times the crest's own height along the ridge (0.15 to 1, smooth noise, so crests rise and die); broad swells of 0.25 d over 2700 units (2-D value noise from `Fall.hash`). At the cap: troughs about 13, crests about 60, the most 66.
3. **The road low.** A corner on a road is packed to `ROAD_SNOW` = 3 units over the ground (from the bed's level), so a facet across the road's edge slopes steeply up to the bed. `SnowRoads` lays its ruts at that height, and its banks become windrows: foot on the road's snow, a steep inner face, a lumpy crest 1.8 d times 0.75 to 1.25 over the road (32 to 54 at the cap) a quarter of the way out, a shoulder, and the outer foot on the bed. Breaking and regrowing stay as they are.
4. **The lee drift.** At the race's start a grid of 40-unit cells over the roads' extent (plus 700) is filled once: for each cell, how far upwind the nearest road is (marching upwind in 30-unit steps to 600). The bed adds `1.2 d` times a hump of that distance (highest 200 units past the road, gone by 520) on the downwind side, times lumps; the total is capped at 3.25 d (78 at the cap). Read per corner with no allocation (an array).
5. **Light.** The facets' slope shows `SHOWS` (3.8) times steeper as now, but with the steeper real slopes the lee faces reach the shade's blue: the sun keeps coming from across the drifts on their long side, as the concept's does.
6. **Old ridge drifts retired.** `SnowBed`'s separate ridge drifts (DRIFTS) are no longer placed or drawn: the bed's own drifts replace them. Heaps, the nose wave and the cars' snow stay.
7. **The body mould.** `SnowPress.plough` already presses the body's underside profile along its way (crisp: a cell inside is pressed, one outside not). It now also heaps the pressed-out snow beside the body (a raised cosine 1.6 cells to 40 units out, 0.5 of what the edge bin pressed out) and before its nose (0.35 of it, 30 units ahead), as the concept's berms and bow. Heaps keep filling in over `RUT_FILLS` as now.
8. **Shards.** The spindrift streamers become shards: at each streamer's place a handful of small triangles (3 to 9 units) start on the nearest drift's crest line (found from `top()`'s phase) and run downwind low over the bed, by the gusts as now (more in a gust), drawn with `Canvas.moving` (no jump at a tick). Falling flakes are drawn as triangles (3 corners, from 4).
9. **Quality.** New switch `snowdeform` (owner `weather`; Low, Medium, High, Ultra; default and hidden runs High; cookie `xtradeform`): `SnowPress` cells 12, 9, 6, 4 units and tiles drawn out to 900, 1200, 1600, 2200 (marks to 2500, 3500, 4500, 5500); `CELL`, `TILE` and the reaches become fields set when a race starts. The settings screen and the console list switches by themselves; README gets a row and the extras text.
10. **Garbage.** The new code keeps its arrays (lee grid at start, no per-frame `new`); the WeatherCheck allocation check covers the snow's per-frame draw.

## Speed and races

Races: the snow reads the race's copy only; `cloud/check.sh` races and looks (snow on) must still match 20 of 20. Speed tests are paused by the owner (2026-12-04), so 250+ fps is not measured; the facet count is kept near 1.5 times today's by the shorter band 0, the card draws the bed as before, and the snow's garbage stays under the new check's 40 MB.

## Risks

- Taller snow covers more of a car: the depth test hides what is behind, so a car in a mould sits below the walls, as in the concept. Checked with the depth extra check and pictures.
- Requirement checks in `WeatherCheck` encode the old 24-unit caps; they are updated to the modified requirements in the same commit.

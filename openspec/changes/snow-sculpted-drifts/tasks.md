## 1. Stutter

- [x] 1.1 `CellMap`: snow cell lookups without boxing; reused rut tiles; weather check (commit 7d6ccd6)
- [x] 1.2 Check "Snow runs as smoothly as rain": hidden snow and rain runs, the snow's allocation and young collections (JFR, `evidence/cloud-smooth-as-rain.log`)

## 2. Sculpted bed

- [x] 2.1 `SnowField`: 90 x 60 facets, jitter 0.3, band 0 to 3000; `top()` with the concept's ridge profile, crests along ridges, swells
- [x] 2.2 Lee drift grid at the race's start; bed raised downwind of roads, capped at 3.25 d
- [x] 2.3 Retire `SnowBed`'s separate ridge drifts
- [x] 2.4 WeatherCheck: drifts' shape and height, chunky facets, waves, deep from the start, bed at the cap

## 3. Road and windrows

- [x] 3.1 Road corners packed to 3 units; `SnowRoads` ruts at that height; `Snow` uses it on the road
- [x] 3.2 Banks as chunky windrows from the road's snow; check across a road (road low, crests, lee side higher)

## 4. Body mould

- [x] 4.1 `SnowPress.plough`: walls of a width (no steps across the cells), berms beside the body and snow before its nose
- [x] 4.2 Check: a car through a drift taller than its body

## 5. Wind and flakes

- [x] 5.1 Shards off the crests (replacing the streamers), gust-driven, moving smoothly
- [x] 5.2 Flakes as triangles; check shards and flakes

## 6. Quality setting

- [x] 6.1 `snowdeform` switch; `SnowPress` cells and reaches by it; README rows
- [x] 6.2 Check each quality

## 7. Finish

- [ ] 7.1 Cloud gates: check.sh (races, golden, extras), looks, rollback 50, `openspec validate --specs --strict`; hidden pictures beside concept B
- [ ] 7.2 Cleanup pass (/simplify); lessons in docs\solutions
- [ ] 7.3 PC: build.ps1, verify-races, spec-check, card pictures in snow; test\live.ps1 and test\perf.ps1 not run (speed tests paused by the owner, 2026-12-04)
- [ ] 7.4 Blind review `-Base 1ee8c5e` once (exit 3: by hand); the other AI looks at the final pictures once if the quota allows

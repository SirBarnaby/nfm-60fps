# Tasks

## 1. The trench made seamless

- [x] 1.1 The channel floor reaches the edge lines, under the walls' feet (`Snow.channelFloor`); check: `ExtrasCheck weather` passes and a render at the picture's size shows no line between floor and wall
- [x] 1.2 The head piece runs to the car's nose (`Snow.head`, the car's front from its shape); check: in a render behind a ploughing car the trench reaches past its front wheels
- [x] 1.3 A face across the trench at each open end of a run of cut pieces, from the floor up to the bed's top, turned to the eye or left out; check: renders of a trail's start and of the head show a blue face, no floor edge seen against the bed

## 2. Real holes in the snow

- [x] 2.1 `SnowField` cuts holes out of its triangles, crack-free (the prototype's tiling); each channel piece drawn as a cut and each wheel's cut into the bed makes a hole, widened under the walls; check: draw-order probe in software: the trench-over-bed pairs fall, no new group appears
- [x] 2.2 A backing under each holed piece, drawn just before the bed's facets; check: renders of 40 probed frames show no stage pixel inside a trench (diff against the frames before, crops looked at)
- [x] 2.3 Races and weather: `test/verify-races.ps1` (or the cloud's run of the recorded races) 20 matched, golden frames the same, `ExtrasCheck weather` passes

## 2b. Snow deep across the whole map

- [x] 2b.1 The bed drawn as far as the stage is (`SnowField.fogFrom` from `StageAir.END`, `FOG_ENDS`), in bands of bigger facets past `SEEN`, each corner one of band 0's; check: `ExtrasCheck weather` "the bed is deep across the whole map" passes
- [x] 2b.2 No gap where facets change size (a smaller facet's corner moved onto the bigger one's side); check: that check counts 0 sides with no facet along them, and fails with the move taken out
- [x] 2b.3 The far plain (random corner heights past `PLAIN_NEAR`) and softer far shading; check: renders at the picture's size show far facets in patches, no rows of stripes
- [x] 2b.4 The road checks measure the packing where facets are band 0's (`SnowField.FINE`); check: `ExtrasCheck weather` passes
- [x] 2b.5 A trench piece near a car keeps its walls when the cars' list is full (`Snow.byCars`); check: renders of trail starts show walls

## 3. The probe works out the card's picture

- [x] 3.1 `test/order.py` emulates the depth test by default (nearest of the polygons with depth, then the game's order keeping a polygon within the tolerance or with no depth), `--software` for the old reading; it lists per group the pixels the test hides; `--self-test` covers both; check: self test ok, the 80 probed scenes run
- [x] 3.2 From the card mode's hidden pixels, every mark meant to show that the test would hide is found: listed in the lesson with its group and pixels

## 4. Marks laid on a surface kept on top of it

- [x] 4.1 The far trail marks drawn over the bed's highest point; check: probe card mode, their hidden pixels gone (the road's ruts left out over the holes too: trench under the road 7,627 → 946 px)
- [x] 4.2 The car's shadow in snow laid on what is under it (the trench floor, the bed); check: probe card mode, the shadow's hidden pixels gone; races 20 matched (under the field 25,796 → 6,366 px, under the trench 3,928 → 70: what is left lies behind a nearer ridge of the field)
- [x] 4.3 Every other mark found in 3.2 lifted the same way; check: probe card mode lists no hidden pixels of a mark meant to show (the lens's drops fixed on screen with no depth: 599 → 0; the cars' shapes pressed in the bed cut out of it near the eye, a mark over it far off, `ExtrasCheck weather` "a car's shape pressed into the bed is a hole in it near the eye")

## 5. The depth test on the card

- [x] 5.1 `PROJECTED_VS` gives each corner its depth `cz / max(z, cz)`, 1 for a polygon with no depth, and a flag for a corner nearer than `cz`; `DEPTH_FS` writes the nearest depth pushed back by the tolerance (conservative), drops no-depth polygons, near triangles and dithered pixels as the colour pass does; check: the shaders compile on the PC (`build.ps1`) (at a684404: "Baked 9 shaders."; at 5c0780a Direct3D 11 refused `DEPTH_FS` until its position was read `noperspective centroid`, 372ccee, and the game drew without the test, saying so)
- [x] 5.2 `SceneGeometry` flags polygons with no depth (the probe's rule) in the vertex's role; check: a unit check in the cloud that the flags match `RetainedScene.writeDepths`' NaN corners on a probed scene (the probe writes the flags the card's vertices carry after the depths, `ProjectedScene#depthFlags`, and matches them on every probed scene: 526,236 polygons in 80 scenes, 0 differ; one rule on both sides, `ScenePoints.hasDepth`, which also gives a corner worked out on screen no depth; a car's shadow is a mark, role + 200, tested but writing none: car body hidden under the shadow 3,178 → 10 px, where something else in front hides it; a burning wreck's body, placed on screen, under the stage 2,608 → 580 px, cars behind a stage piece)
- [x] 5.3 `GpuDisplay` clears depth with the stencil and submits each kept scene twice (depth, then colour with GEQUAL), fans with the stencil in both; `-Dnfm.depthtest=false` turns it off; check: on the PC, `-Dnfm.projectiontest=40 -Dnfm.depthtest=false` well under 0.1%, and a hidden autotest race on the card with the test on draws every phase (a684404: projection tests at most 0.0216%, drawn without the test; stage 16 with the test on went through every phase; stage 14's run ended early, 15 s into the race, where its projection log turns from the car's points to a burning wreck's: the hidden steering goes by the clock, and the PC was busy; rerun at 8d12a70 without depth shots)
- [x] 5.4 Split screen on the card with the test (each pane its own pre-pass in its rectangle); check: on the PC, `-Dnfm.autotest.split=auto,3` with and without `-Dnfm.renderer=gpu` (a684404 on the card: split test done, 83 projection tests at most 0.0064%, 6 depth shots; 5c0780a in software: split test done)

## 6. Before/after pictures

- [ ] 6.1 The same race moments drawn by the card with and without the test (hidden autotest on the PC, `-Dnfm.renderer=gpu`, `-Dnfm.depthshots`: each frame drawn twice at the same moment, the test off and on), set side by side, with the probe's count for each; check: the pictures are in the project files and shown to the owner

## 7. Docs and cleanup

- [x] 7.1 `docs/features/weather.md` (holes, faces, the trench to the nose, the bed to the horizon), the README (the card's depth test, `-Dnfm.depthtest`, the software renderer keeps the game's order), `docs/solutions/snow-depth-and-the-draw-order-check.md` (what the holes and the test did, by group); check: read through
- [x] 7.2 Cleanup pass over the change (`/simplify`); check: races and weather checks as in 2.3 after it (cloud: races 20 matched, golden 95 same, rollback 50 the same, `ExtrasCheck` 245 passed, split autotest done, spec 187; the probe's report the same as before the pass; `order.py --self-test` now also checks the numbers it takes from the game against the sources)

## 8. Gates

- [ ] 8.1 The four gates in AGENTS.md (build, races 20 matched and golden frames the same, perf, spec check), in the cloud where they run and on the PC; check: their last lines as AGENTS.md gives them
- [ ] 8.2 `test\live.ps1` and `-Split` on the owner's PC: held by the owner's rule of 2026-12-05 ("Dont do live tests. Just do headless."); the hidden runs above stand in for it, and the report says so
- [ ] 8.3 `test\spec-check.ps1`: every requirement checked
- [ ] 8.4 `test\blind-review.ps1 -Base 51fc477` last (by hand if Codex cannot run); findings that show a requirement unmet or a bug fixed and reviewed once more; the report gives the verdict and the findings left

## Workflow follow-up

- Archive the change (`/openspec-archive-change snow-holes-depth-test`), merging the two spec edits into `openspec/specs`, and refresh the specs' copy in the project files.
- The play copy is updated only when the owner says "update the play copy".

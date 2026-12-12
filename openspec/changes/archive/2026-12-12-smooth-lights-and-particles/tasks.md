## 1. Probe

- [x] 1.1 `test/seams.py` reads the MARK command; `-Dnfm.motiontest.seams.ahead=true` probes run-ahead frames
- [x] 1.2 Baseline: probe night stage 10 in the rain, PhysX shown, both modes (numbers into the design)

## 2. Lights and the rain on the cars

- [x] 2.1 `CarFrame` (world to the car's frame and back); `Canvas.onBody` and `Canvas.onGround`; `CheckCanvas` turns polygons on a car into the world for checks given the race
- [x] 2.2 `NightLights`: fans and glow on the ground going with the car (`onGround`), glares on the body (`onBody`)
- [x] 2.3 `RainLight`: haze sheets, halos and crowns on the car; crowns queued within the car after their face, one item a site
- [x] 2.4 `Reflections`: the lamps' reflections on the ground going with the car
- [x] 2.5 Checks: `NightCheck`/`WeatherCheck` pass; new "on the car": every light and crown polygon is drawn on its car
- [x] 2.6 Probe after, both modes; pictures (night stage 10 rain, a turn; crowns from behind)

## 3. Particles and flying debris

- [x] 3.1 `Particles`: last place, speed, size and turn; move by the mode (ahead: the tick's own `step`); sparks' streaks per corner
- [x] 3.2 `Strewn` flying pieces the same; they flip about their own level axis, not the eye's
- [x] 3.3 Checks: a particle and a flying piece meet where the last tick left them, both modes (`SmoothCheck`)
- [x] 3.4 Probe after, both modes

## 4. Shapes

- [x] 4.1 `Particles` irregular shards, triangles most (`Shards`); `Strewn` flying chips; explosions' chips mostly triangles
- [x] 4.2 PhysX convex wedges, shards and plates (`PhysWorld`, `PieceShape`), drawn by their faces (`PhysxFeature`); `PhysxCheck` faces and rest on a face; at rest they lie as three-cornered blocks (`Strewn.PRISM`)
- [x] 4.3 Pictures: an explosion, PhysX shown (software)

## 5. Tyre grit

- [x] 5.1 `SkidmarksFeature`: grit and rubber crumbs from spinning and sliding tyres; own dice and pool
- [x] 5.2 Check: grit on dirt flies back and lands; crumbs on tarmac; none from a wheel in the air
- [x] 5.3 Picture: a car sliding on sand (software)

## 6. Lamps

- [x] 6.1 `DamageEffects`/`CarState`: lamps crack on a hard hit, break on the second or a heavy one; repair clears
- [x] 6.2 `RealismCheck` "lights work and break": whole after one hard hit, dark after the second or a heavy one

## 7. Finish

- [x] 7.1 README, docs/features pages, lesson in `docs/solutions`
- [x] 7.2 Cleanup pass (/simplify)
- [x] 7.3 Cloud gates: `cloud/build.sh`, `cloud/check.sh` (20 matched, golden same, extras 0 failed), rollback 50, looks, `openspec validate --specs --strict`
- [ ] 7.4 PC through Remote Control on the charger: `build.ps1`, `test\verify-races.ps1`, `test\spec-check.ps1`, extras, card runs (night rain, PhysX, split), projection test; play copy
- [x] 7.5 `test\live.ps1`, `test\perf.ps1`: held by the owner's rule of 2026-12-04 (speed not tested); not run, by that rule
- [ ] 7.6 Blind review `test\blind-review.ps1 -Base 1ee8c5e` (by hand if Codex is capped); real findings fixed
- [ ] 7.7 Archive, specs copy refreshed, memory note, report

# Tasks

## 1. The fog bug
- [x] 1.1 A weather pick on the stage select reads the stage again; check: `-Dnfm.autotest.weatherpick=down` fails before ("the stage's air is Rain's, not Rain and fog's"), passes after (883e89d)

## 2. Rain in the lights
- [x] 2.1 Haze along lit beams, halos at lit tail lights, finer uneven lit streaks, faint crowns at night; check: `ExtrasCheck weather` "at night the beams are a haze ..." and the night stage 10 pictures looked at

## 3. Smoke
- [x] 3.1 Swirling, rising, small puffs, many more; check: `ExtrasCheck powerups` "explosion smoke is many small swirling puffs" (2,461 puffs 5 s on, was 94; at most 83 across; the column 1,040 above the ground) and the smoke checks before it, pictures of a blast over twenty seconds looked at

## 4. Craters
- [x] 4.1 Chunky outline and terraced bowl, rubble on the lip, the wheels on the same formula; check: `ExtrasCheck powerups` crater checks, `cloud/crater-drive.sh`
- [x] 4.2 Craters compound; check: a second blast in a crater leaves it deeper and wider
- [x] 4.3 Water and snow collect in craters; check: `ExtrasCheck weather` crater checks, pictures

## 5. Deep snow
- [x] 5.1 Finish `snow-holes-depth-test` (docs 7.1, gates 8, archive); check: as its tasks say
- [x] 5.2 The bed at its cap about 24 units deep across the map; check: `ExtrasCheck weather`, pictures

## 6. Gates
- [x] 6.1 Cloud: `cloud/check.sh` (20 matched, golden frames same, extras 0 failed), rollback 50, looks, `openspec validate --specs --strict`
- [x] 6.2 PC: `build.ps1`, `test\verify-races.ps1`, `test\spec-check.ps1`, hidden autotest on the card (live and perf tests held by the owner's rules of 2026-12-04/05)
- [x] 6.3 Cleanup pass (/simplify), lessons in `docs\solutions`
- [x] 6.4 `test\blind-review.ps1 -Base 1525ab2` last (by hand if Codex cannot run)

Results: cloud gates at e68642e (20 matched, golden 95 same, rollback 50, looks in snow, rain, rain and fog and with powerups, extras 249 passed 0 failed 12 waiting, specs valid); PC check of a31296e on the card (evidence/a31296e, commit 43b538a): build Done (9 D3D11 shaders baked), races 20 matched, rollback 50, spec check every one checked, weather pick passed, projection at most 0.0084%, split auto,3 done on card and software, depth shots changed 0.14% to 1.29%. The laptop was on battery (93%), so the card runs count as inconclusive on frame holds (2 to 6 holds of 100 to 219 ms); a rerun on the charger is owed. Blind review by hand: docs/reviews/2026-12-10-1525ab2-e68642e.md (needs-attention: owner sign-offs).

## 1. Two headlights

- [x] 1.1 `NightLights`: a fan per lamp (origin, blocking, wall candidates, drawing), car faces lit by the brighter lamp; `NightCheck` "two beams" (two patches from the two lamps, a pole before one lamp shadows only its light); the night checks still pass
- [x] 1.2 Pictures: stage 1 at night, a car from behind and from ahead, split

## 2. Rain in the player's lights

- [x] 2.1 `Fall.lit`: budget per car (the eye's car 2,400; the others their own, at most 4,800 together); `WeatherCheck` "with and without the others' lights" (95%), "no car is favoured" still passes
- [x] 2.2 Picture: night rain, the player's beams

## 3. Debris that stays

- [x] 3.1 `RaceView` piece colour and surface (`FeatureBridge`)
- [x] 3.2 `Strewn`: store, grid, budgeted drawing from `Features`, kicks; `CarLooks.debris()` is it; realism's ring removed (its checks moved to it)
- [x] 3.3 `Explosions`: terrain under a blast, debris by terrain (stick 140, bomb 70), kept; PhysX chunks in the terrain's colours, handed to `Strewn` at rest
- [x] 3.4 Crater by terrain: rubble and scorch colours, slabs on a road's lip, torn turf, snow edges, rays
- [x] 3.5 Checks: `PowerupsCheck` "four grounds", "a race of blasts" (200 sticks, then 100,000 pieces, none taken away, kicked pieces moved, cost and budget), "a road and grass"; realism's debris checks pass on `Strewn`
- [ ] 3.6 Pictures: a stick on road, grass, dirt, snow; debris lying, kicked; split; night (road, snow and night stage 10 done; split had no blast: the test key C does not fire in split, so split is shown only by the checks)

## 4. Finish

- [x] 4.1 Docs (README, powerups.md, night.md, weather.md) and lessons in `docs/solutions`
- [x] 4.2 Cleanup pass (/simplify)
- [x] 4.3 Cloud gates: `cloud/build.sh`, `cloud/check.sh` (20 matched, golden same, extras 0 failed), rollback 50, looks (powerups, night, rain, snow), `openspec validate --specs --strict`, `cloud/crater-drive.sh`
- [x] 4.4 PC through Remote Control on the charger: `build.ps1`, `test\verify-races.ps1`, `-Rollback 50`, `test\spec-check.ps1`, `test\extras-check.ps1`, card runs (night two beams, debris on four grounds with the car held still, split), the play copy moved
- [ ] 4.5 `test\live.ps1`, `test\perf.ps1`: held by the owner's rule of 2026-12-04; not run
- [x] 4.6 Codex on the PC: `test\blind-review.ps1 -Base <first extras commit>` (the extras' design gaps) and `-Base 4b215fa`-era base for this change; real findings fixed (5a652f9: 2 on the plan, taken in; d6fbeef: flying pieces past the limit and an unrecorded cost, fixed in 7205b88; 7205b88: pieces looked at unbounded, fixed in 85c3b3d)
- [x] 4.7 Archive, specs copy refreshed, memory note, report

## 1. Weather in the stage select

- [ ] 1.1 `GameUi.stageselect`: the weather line under the stage's name, up and down step the Weather setting, arrows the mouse can click (`ctachm`), the tick sound, the help line
- [ ] 1.2 A check: up and down step the weather and wrap, left and right leave it, the race starts in it (`QolCheck` or `WeatherCheck`); README's stage select keys

## 2. Car lights

- [ ] 2.1 `RainLight`: the beam 2,700 long, smooth fall-off to its end and edges, three boxes a beam; by day the tail lights faint
- [ ] 2.2 `Fall`: the light's own drops shown by their share against the light, lit colour in step with the light (no floor), lit flakes grow less by day
- [ ] 2.3 `WeatherCheck`: a longer beam that fades out smoothly; faint by day; the checks of before still pass
- [ ] 2.4 Night shots of stage 10 and a braking car by day, beside the build before

## 3. Draw-order check

- [ ] 3.1 `RetainedScene`: each recorded corner's depth at the moment realized; `GameSparker`: `-Dnfm.motiontest.order` writes `order-<tick>.bin`
- [ ] 3.2 `test/order.py`: the game's order against the nearest at each pixel, pairs by tags, crossing or wholly in front, a picture of them; a self-test
- [ ] 3.3 Run it over the recorded races with the looks and the weather; fix the wrong orders it finds, one commit each; run it again

## 4. Snow with depth

- [ ] 4.1 `SnowField`: drifts from smooth noise along the wind, lit by slope in the picture's colours
- [ ] 4.2 `Snow`: berms in blocks that meet, tall inner walls in facets, white tops, V-shaped ruts; heights as in the picture
- [ ] 4.3 `Snow`: the channel near each car queued among its polygons, so the berms cover its lower body and wheels
- [ ] 4.4 `SnowRoads`: the road's snow in the bed's colours with no seam; its ruts as grooves
- [ ] 4.5 The game at the picture's moment beside the picture; `WeatherCheck` for the new looks (no gaps in a berm, the car in the snow)

## 5. Gates

- [ ] 5.1 Cloud: races 20 matched, golden frames (changed only where meant and looked at), rollback 50, 1720x720, split autotest, extras, spec check, the draw-order check over the recorded races
- [ ] 5.2 Specs copy in the project files; `docs/features/weather.md`; a lesson in `docs/solutions/`
- [ ] 5.3 On the PC, headless only (the owner, 2026-12-05: "Dont do live tests. Just do headless."): build, races, rollback, spec check, projection test, split autotest on the card; the play copy updated. No `test\live.ps1` and no `test\perf.ps1` this round (the owner's holds on live and speed tests).
- [ ] 5.4 `test\blind-review.ps1 -Base 4760661` (Codex; by hand only if Codex cannot run)

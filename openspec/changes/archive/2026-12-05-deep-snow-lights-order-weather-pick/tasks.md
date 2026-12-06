## 1. Weather in the stage select

- [x] 1.1 `GameUi.stageselect`: the weather line under the stage's name, up and down step the Weather setting, arrows the mouse can click (`ctachm`), the tick sound, the help line
- [x] 1.2 A check: up and down step the weather and wrap, left and right leave it, the race starts in it (done as the hidden autotest `-Dnfm.autotest.weatherpick`, by keys and by clicks, a screenshot after each press and the weather extra's log); README's stage select keys. After the blind review (2026-12-06): `test\weather-pick.ps1` presses up, down, left and right on the keyboard, on the test pad's d-pad (an SDL pad the game reads as any other, `-Dnfm.gamepad.test`) and with the mouse on the weather's arrows, checks that each stepped the weather or the stage alone (`weather pick: ok`), and starts the game again on a throwaway settings file (`-Dnfm.autotest.cookies`) to see the weather kept

## 2. Car lights

- [x] 2.1 `RainLight`: the beam 2,700 long, smooth fall-off to its end and edges, three boxes a beam; by day the tail lights faint. After blind review 2 (2026-12-06): the beam still stopped at its end and edges with a twelfth and a tenth of its light left; the light inside is kept and the end and edges move out to where it reaches the faintest glitter (3,060 long, 1.18 times as wide and tall). After blind review 3: the light spreads evener across the beam the farther out it is (`exp(-3.22 (u² + r² - u² r²))`), so it reaches the faintest glitter all round the edge and over the whole end; lit drops a little more solid (`Fall.LIT_COVERS` 3.8) so the lit ones still cover as much of their pixels. After blind review 4: a lit drop's tint, glow, extra cover and width start from none at the faintest glitter (`Fall.litLook`), and the light's own drops are not drawn there at all, so at the beam's end and edges the streaks dim to nothing instead of stepping from about a fifth of their pixels to none; near the lamps they are as solid as before (`LIT_COVERS` 7: the lit ones cover 0.679 of their pixels)
- [x] 2.2 `Fall`: the light's own drops shown by their share against the light, lit colour in step with the light (no floor), lit flakes grow less by day
- [x] 2.3 `WeatherCheck`: a longer beam that fades out smoothly; faint by day; the checks of before still pass. After blind review 2: a slice past the beam's end and a ring past its edge; the check as worded (no slice under half the one before it) failed at the last slice, so its wording waited for the owner. After blind review 3: with the light spreading as it fades (2.1) the check passes as worded, and that wait is gone; the owner's sign-offs (lights, beam, snow's depth) print as waiting for the owner
- [x] 2.4 Night shots of stage 10 and a braking car by day, beside the build before

## 3. Draw-order check

- [x] 3.1 `RetainedScene`: each recorded corner's depth at the moment realized; `GameSparker`: `-Dnfm.motiontest.order` writes `order-<tick>.bin`
- [x] 3.2 `test/order.py`: the game's order against the nearest at each pixel, pairs by tags, crossing or wholly in front, a picture of them; a self-test
- [x] 3.3 Run it over the recorded races with the looks and the weather; fix the wrong orders it finds, one commit each; run it again (fixed: snow puffs and spray among the cars' polygons, the snow over the stage's raised road; the pairs left, mostly the snow's cuts painted over its top, are the report's gap). Run again on 59e46eb after blind review 3: 20,107 pairs, 596,379 px (`evidence/59e46eb/cloud-draw-order.log`)

## 4. Snow with depth

- [x] 4.1 `SnowField`: drifts from smooth noise along the wind, lit by slope in the picture's colours
- [x] 4.2 `Snow`: berms in blocks that meet, tall inner walls in facets, white tops, V-shaped ruts; heights as in the picture. After blind review 3 (2026-12-06): the blocks as the picture's chunks: each about as long as a car is wide, its own length and height, highest at its back and falling to its front, so a step in the trench's blue faces back to the chase camera below each white top; berms about the picture's height beside the car (no longer up to its roof); the floor packed to 7 so the ruts are 6.7 deep; the no-gap check looks at where the blocks stand on the floor
- [x] 4.3 `Snow`: the channel near each car queued among its polygons, so the berms cover its lower body and wheels
- [x] 4.4 `SnowRoads`: the road's snow in the bed's colours with no seam; its ruts as grooves
- [x] 4.5 The game at the picture's moment beside the picture; `WeatherCheck` for the new looks (no gaps in a berm, the car in the snow). After blind review 2: at the picture's size, feature by feature, in `evidence/df36ae7/snow-beside-picture.log` (not 1:1: the berms' chunky tops, the drifts between few channels, the ruts' depth and the sky are not the picture's). After blind review 3: again with the blocks of 4.2, in `evidence/59e46eb/snow-beside-picture.log` (still not 1:1; what is left and why)

## 5. Gates

- [x] 5.1 Cloud: races 20 matched, golden frames (changed only where meant and looked at), rollback 50, 1720x720, split autotest, extras, spec check, the draw-order check over the recorded races (all run on 17ec43b: 20 matched, 95 golden frames same, rollback 50 the same, 1720x720 20 matched, the looks 20 matched, split autotest done, extras 240 passed, the spec check's rules; the draw-order check still lists 20,090 pairs, the report's gap; the projection test and the card's split run need the card, so on the PC)
- [x] 5.2 Specs copy in the project files; `docs/features/weather.md`; a lesson in `docs/solutions/`
- [x] 5.3 On the PC, headless only (the owner, 2026-12-05: "Dont do live tests. Just do headless."): build, races, rollback, spec check, projection test, split autotest on the card; the play copy updated. No `test\live.ps1` and no `test\perf.ps1` this round (the owner's holds on live and speed tests).
- [ ] 5.4 `test\blind-review.ps1 -Base 4760661` (Codex; by hand only if Codex cannot run)

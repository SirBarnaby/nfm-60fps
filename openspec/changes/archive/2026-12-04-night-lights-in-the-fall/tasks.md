## 1. Lights on

- [x] 1.1 `RaceView.lightsOn` from `Medium.lightson` at `FeatureBridge.stageLoaded`
- [x] 1.2 `RainLight`: headlights light only while the lamps are on, tail lights then or while the car brakes; for snow as for rain (`WeatherFeature`)

## 2. Plain in the light

- [x] 2.1 `RainLight`: beams 1,300 long opening 0.34 and 0.11, tail glow 170 (260 braking); each lit place a box round its lamps' light (`regions`), `reaches` and `glitter` by those boxes
- [x] 2.2 `Fall`: the light's own pattern (5,200 drops), placed once a tick and sorted into cells, looked at round each lit place in view, each drop shown once
- [x] 2.3 `Fall`: lit drops in the lamp's colour, solid, thicker, glowing; lit flakes bigger and whiter but as long as wide; the fall in the dark at 35% (rain) and 45% (snow) at night

## 3. Checks and docs

- [x] 3.1 `CheckCanvas` keeps each polygon's cover and whether it was drawn moving
- [x] 3.2 `WeatherCheck`: "at night the rain and snow are seen clearly in the car lights, by day only by a braking car's" (night rain from ahead and behind, red by the tail lights, lit against dark cover, lit flakes' size, wrecked cars, day, braking, day flakes)
- [x] 3.3 Night shots of stage 10 in rain and snow beside the build before (`nfm-lit/lights/night-lights-before-after.png` in the project files); a day shot of stage 1 in rain beside the build before
- [x] 3.4 `docs/features/weather.md`, `docs/solutions/rain-in-the-headlights.md`

## 4. Gates

- [x] 4.1 Races 20 matched, golden frames 95 same; rollback 50; looks against the build before: 21 of 95 frames changed, all rain and snow by the lamps or the night fall; extras 231 passed; the owner's race 1 matched; sound the same; spec check
- [ ] 4.2 On the PC: perf, live test (and `-Split`), blind review

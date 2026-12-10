## 1. Lighter weather

- [x] 1.1 Fall, lit drops, haze, halos, fog, drops on the screen lighter; `WeatherCheck` "light enough to race in"; lit-fall check's least cover 0.4
- [x] 1.2 Headlights on the road a fifth lighter; `NightCheck` "lighter, fading out band by band"

## 2. Screen streaks

- [x] 2.1 `Lens` fits (own stream), film and beads; `WeatherCheck` "in fits, a faint film"; streak and wiper checks pass

## 3. Deeper snow

- [x] 3.1 Depth constants, berms; `WeatherCheck` "deep from the start"; the deepening checks' ratios for a deeper start

## 4. Keeping up, berms crossed, debris

- [x] 4.1 Snow heads for bodies and wheels moving with the car (`Ahead.stretch`); berms crossed lie flat; `WeatherCheck` "goes on with it, lies flat"
- [x] 4.2 `MarkRing.drawLive`; `SkidmarkCheck` "keeps up with the tyre"
- [x] 4.3 `Strewn` turning; `StrewnCheck` "turning on between ticks"

## 5. Finish

- [x] 5.1 Cloud gates: check.sh (races, golden, extras), looks, rollback 50; pictures (rain day, rain night, snow)
- [x] 5.2 PC (26b9be4; perf inconclusive: charger came off): build.ps1, verify-races, spec-check, card pictures in snow and night rain, performance run (perf.ps1, owner asked)
- [x] 5.3 /simplify 605fdc6; SonarQube not installed on the PC or in the cloud; blind review 3571636 needs-attention (perf) `-Base 60e9ac5`

## 1. Sound

- [x] 1.1 Snow thump only when a car runs squarely into a drift or a bank faster than 150 a tick, once a second at most per car; WeatherCheck "a drift is heard only when it is hit hard"; owner race 1 in snow: 626 thumps to 106
- [ ] 1.2 Rain and snow beds and tyres quieter; renders of stage 1 and 10 in rain and owner race 1 in snow against the dry
- [ ] 1.3 Damage and heat's landing: several cars landing together no longer the loudest moment

## 2. Motion and picture

- [ ] 2.1 Wheels: no jump at the end of a tick
- [ ] 2.2 Car shadows in snow in the snow's colour (the owner looks before golden frames are renewed)
- [ ] 2.3 PhysX debris: faces and paths smooth through the ticks
- [ ] 2.4 Camera: no 9.5 Hz shake when slow, no stop in a turn (drawing only)

## 3. Gates

- [ ] 3.1 Cloud: races, looks against staging, extras, owner race 1, sound renders, rollback 50, spec check
- [ ] 3.2 On the owner's PC: build.ps1 -Quick, verify-races.ps1, perf.ps1, spec-check.ps1, live.ps1 (and -Split)
- [ ] 3.3 Last: test\blind-review.ps1 -Base 19c73ad
